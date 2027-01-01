package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.SourceVerification.check;
import static eu.ideya.lingua.bg.audit.SourceVerification.verify;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerificationTest {
	@TempDir Path work;
	CollectionFixture fixture;
	Path root;
	Path run;
	static final byte[] SECRET = "private lexical text offset:789".getBytes(UTF_8);

	@BeforeEach
	void setup() throws Exception {
		root = work.resolve("tree");
		run = work.resolve("run");
		fixture = new CollectionFixture(root);
	}

	private static byte[] zip(byte[] data, String... names) throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var out = new ZipArchiveOutputStream(bytes)) {
			for (String name : names) {
				var entry = new ZipArchiveEntry(name);
				entry.setTime(1_000_000_000_000L);
				out.putArchiveEntry(entry);
				out.write(data);
				out.closeArchiveEntry();
			}
		}
		// Rename both ZIP headers after writing so duplicate names keep distinct offsets.
		var latin = java.nio.charset.StandardCharsets.ISO_8859_1;
		return bytes.toString(latin).replace("alias", "outer").getBytes(latin);
	}

	private void container(JsonObject entry, String options) throws Exception {
		var profile = fixture.metadata(entry, "profile");
		profile.add("container", CollectionFixture.json(options));
		fixture.pin(entry, "profile", profile);
	}

	private void failure(String code, Path destination) throws Exception {
		var error = assertThrows(VerificationException.class, () ->
			verify(fixture.load(), root, destination)
		);
		assertEquals(code, error.code());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
		assertFalse(Files.exists(destination.resolve("complete.json")));
		assertThrows(VerificationException.class, () -> check(destination));
		var log = Files.readString(destination.resolve("report.jsonl"));
		assertTrue(log.contains(error.attemptId().toString()));
		assertTrue(log.endsWith("\"code\":\"" + code + "\"}\n"));
		privacy(destination);
	}

	private void privacy(Path destination) throws Exception {
		try (var list = Files.list(destination)) {
			var paths = list.toList();
			assertEquals(2, paths.size());
			for (var path : paths) {
				var text = Files.readString(path);
				for (String denied : List.of(
					"private", "offset", "Synthetic example", "demo-review", work.toString()
				)) assertFalse(text.contains(denied));
			}
		}
	}

	@Test
	void hashAllBeforeVisiting() throws Exception {
		var entry = fixture.add("first", SECRET);
		container(entry, "{\"outer\":\"ZIP\"}");
		fixture.add("last", SECRET);
		Files.write(root.resolve("last.private"), new byte[SECRET.length]);
		failure("DIGEST_MISMATCH", run);
		assertEquals(0, Files.size(run.resolve("inventory.jsonl")));
	}

	@Test
	void repeatedNestedAndRelocated() throws Exception {
		fixture.add("empty", new byte[0]);
		var gzip = new ByteArrayOutputStream();
		try (var stream = new GZIPOutputStream(gzip)) {
			stream.write(SECRET);
		}
		var nested = zip(gzip.toByteArray(), "private");
		for (String id : List.of("one", "two")) {
			String second = id.equals("one") ? "alias" : "other";
			var entry = fixture.add(id, zip(nested, "outer", second));
			container(entry, "{\"members\":[\"outer\",\"private\"]}");
		}
		var side = fixture.load();
		var copy = work.resolve("copy");
		Files.createDirectory(copy);
		try (var paths = Files.list(root)) {
			for (var path : paths.toList()) Files.copy(path, copy.resolve(path.getFileName()));
		}
		Files.writeString(copy.resolve("ignored"), "changed");
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var other = work.resolve("other");
			var future = pool.submit(() -> verify(side, copy, other));
			var result = verify(side, root, run);
			assertEquals(result, check(run));
			assertEquals(4, result.payloads());
			assertNotEquals(result.attemptId(), future.get().attemptId());
			var inventory = run.resolve("inventory.jsonl");
			assertEquals(-1, Files.mismatch(inventory, other.resolve("inventory.jsonl")));
		}
		var rows = Files.readAllLines(run.resolve("inventory.jsonl"));
		assertTrue(rows.getFirst().endsWith("\"layers\":[]}"));
		for (int i = 1; i < 4; i++) {
			assertTrue(rows.get(i).contains(i == 3 ? "\"input\":\"two\"" : "\"input\":\"one\""));
			assertTrue(rows.get(i).endsWith("\"layers\":[{\"kind\":\"ZIP\",\"position\":" +
				(i == 2 ? 2 : 1) +
				"},{\"kind\":\"ZIP\",\"position\":1},{\"kind\":\"GZIP\",\"position\":0}]}"));
		}
		assertTrue(Files.readString(run.resolve("report.jsonl")).contains("\"bytes\":0,"));
		Files.write(root.resolve("two.private"), zip(nested, "outer", "drift"));
		failure("DIGEST_MISMATCH", work.resolve("changed"));
	}

	@Test
	void selectionFailures() throws Exception {
		fixture.add("first", SECRET);
		var entry = fixture.add("last", zip(SECRET, "private", "other"));
		container(entry, "{\"members\":[\"missing\"]}");
		failure("SELECTION_FAILED", run);
		container(entry, "{\"members\":[\"private\"],\"maxEntries\":1}");
		failure("SELECTION_FAILED", work.resolve("limit"));
		Files.delete(root.resolve("last.private"));
		fixture.collection.getAsJsonArray("inputs").remove(1);
		fixture.add("empty", zip(SECRET));
		failure("SELECTION_FAILED", work.resolve("empty"));
		var bytes = new ByteArrayOutputStream();
		try (var gzip = new GZIPOutputStream(bytes)) {
			gzip.write(SECRET);
		}
		byte[] bad = bytes.toByteArray();
		bad[bad.length - 8] ^= 1;
		fixture.collection.getAsJsonArray("inputs").remove(1);
		fixture.add("corrupt", bad);
		failure("SELECTION_FAILED", work.resolve("crc"));
		Files.delete(root.resolve("corrupt.private"));
	}

	@Test
	void changedDuringRun() throws Exception {
		fixture.add("first", SECRET);
		var error = assertThrows(VerificationException.class, () ->
			verify(fixture.load(), root, run, path -> {
				var output = EvidenceFile.CREATE.open(path);
				if (!path.endsWith("inventory.jsonl")) return output;
				return new FilterOutputStream(output) {
					@Override public void close() throws IOException {
						super.close();
						Files.write(root.resolve("first.private"), new byte[SECRET.length]);
					}
				};
			})
		);
		assertEquals("DIGEST_MISMATCH", error.code());
		privacy(run);
	}

	@Test
	void artifactsAndDestination() throws Exception {
		fixture.add("first", SECRET);
		var path = root.resolve("first.private");
		Files.delete(path);
		failure("INPUT_IO", run);
		Files.createDirectory(path);
		failure("INPUT_IO", work.resolve("directory"));
		Files.delete(path);
		Files.createSymbolicLink(path, root.resolve("firstprofile"));
		failure("INPUT_IO", work.resolve("link"));
		Files.delete(path);
		Files.createLink(path, root.resolve("firstprofile"));
		failure("INPUT_IO", work.resolve("collision"));
		for (Path bad : List.of(run, root.resolve("out"), work.resolve("missing/out"))) {
			var error = assertThrows(VerificationException.class, () ->
				verify(fixture.load(), root, bad)
			);
			assertEquals("OUTPUT_IO", error.code());
		}
		privacy(run);
	}

	@Test
	void receiptAndMapping() throws Exception {
		var entry = fixture.add("first", zip(SECRET, "one", "two"));
		container(entry, "{\"members\":[\"one\"]}");
		var result = verify(fixture.load(), root, run);
		var report = run.resolve("report.jsonl");
		var inventory = run.resolve("inventory.jsonl");
		assertEquals(result.reportBytes(), Files.size(report));
		assertEquals(result.inventoryBytes(), Files.size(inventory));
		assertEquals(result.reportSha256(), CollectionFixture.hash(Files.readAllBytes(report)));
		var dataHash = CollectionFixture.hash(Files.readAllBytes(inventory));
		assertEquals(result.inventorySha256(), dataHash);
		assertEquals(4, result.reportEvents());
		var other = work.resolve("other");
		container(entry, "{\"members\":[\"two\"]}");
		verify(fixture.load(), root, other);
		var first = CollectionFixture.json(Files.readAllLines(report).get(1));
		var otherLog = Files.readAllLines(other.resolve("report.jsonl"));
		var second = CollectionFixture.json(otherLog.get(1));
		assertEquals(first.get("expectedSha256"), second.get("expectedSha256"));
		for (String key : List.of("profileSha256", "configurationSha256")) {
			assertNotEquals(first.get(key), second.get(key));
		}
		for (var file : List.of(report, inventory, run.resolve("complete.json"))) {
			var original = Files.readString(file);
			Files.delete(file);
			assertThrows(VerificationException.class, () -> check(run));
			Files.writeString(file, original.strip());
			assertThrows(VerificationException.class, () -> check(run));
			Files.writeString(file, Files.readString(other.resolve(file.getFileName())));
			assertThrows(VerificationException.class, () -> check(run));
			Files.writeString(file, original);
		}
		assertEquals(result, check(run));
		// Even a matching byte fingerprint cannot substitute for a terminal success.
		Files.writeString(report, Files.readString(report).replace("success", "failure"));
		var receipt = run.resolve("complete.json");
		var digest = CollectionFixture.hash(Files.readAllBytes(report));
		var altered = Files.readString(receipt).replace(result.reportSha256(), digest);
		Files.writeString(receipt, altered);
		assertThrows(VerificationException.class, () -> check(run));
	}

	@Test
	void failedOutput() throws Exception {
		fixture.add("first", SECRET);
		for (String file : List.of("inventory.jsonl", "report.jsonl", "pending.json")) {
			for (String failure : List.of("write", "close", "readback")) {
				var destination = work.resolve(file + failure);
				var error = assertThrows(VerificationException.class, () ->
					verify(fixture.load(), root, destination, path -> {
						OutputStream out = EvidenceFile.CREATE.open(path);
						if (!path.endsWith(file)) return out;
						return new FilterOutputStream(out) {
							@Override public void write(int b) throws IOException {
								if (failure.equals("write")) throw new IOException("private");
								super.write(b);
							}

							@Override public void close() throws IOException {
								super.close();
								if (failure.equals("close")) throw new IOException("private");
								if (failure.equals("readback")) Files.writeString(path, "bad");
							}
						};
					})
				);
				assertEquals("OUTPUT_IO", error.code());
				assertNull(error.getCause());
				assertEquals(0, error.getSuppressed().length);
				assertThrows(VerificationException.class, () -> check(destination));
				privacy(destination);
				var log = Files.readString(destination.resolve("report.jsonl"));
				var last = CollectionFixture.json(log.lines().toList().getLast());
				assertEquals("failure", last.get("event").getAsString());
				assertEquals("OUTPUT_IO", last.get("code").getAsString());
				assertEquals(error.attemptId().toString(), last.get("attempt").getAsString());
				assertEquals(log.lines().count(), last.get("sequence").getAsLong());
				assertFalse(log.contains("success"));
			}
		}
	}
}
