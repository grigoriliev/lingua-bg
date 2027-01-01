package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ComparisonInputsTest.allow;
import static eu.ideya.lingua.bg.audit.ComparisonInputsTest.side;
import static eu.ideya.lingua.bg.audit.ComparisonTest.roadmap;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.A;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.JSONL;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.TSV;
import static eu.ideya.lingua.bg.audit.StressComparison.compare;
import static eu.ideya.lingua.bg.audit.StressComparison.recheck;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Mapping;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

class ComparisonBundleTest {
	@TempDir Path work;
	Path run;
	Request request;

	@BeforeEach
	void setup() throws Exception {
		StressFixture.write(work);
		run = work.resolve("run");
		request = roadmap(work, A, new Findings(JSONL, run));
	}

	void failure(String code, Executable operation) {
		var e = assertThrows(ComparisonException.class, operation);
		assertEquals(code, e.code());
		assertEquals(code, e.getMessage());
		assertNull(e.getCause());
		assertEquals(0, e.getSuppressed().length);
		assertEquals(0, e.getStackTrace().length);
	}

	@Test
	void receipt() throws Exception {
		assertEquals(compare(roadmap(work, A, null)), compare(request));
		recheck(run);
		var report = Files.readString(run.resolve("report.json"));
		assertFalse(report.contains("планина") || report.contains("words.txt"));
		assertFalse(report.contains("links") || report.contains(work.toString()));
		var json = CollectionFixture.json(report);
		assertEquals(4, json.get("findingsRows").getAsInt());
		assertEquals(1, json.get("policyVersion").getAsInt());
		var input = json.getAsJsonArray("a").get(0).getAsJsonObject();
		assertEquals("line", input.get("profile").getAsString());
		assertEquals("1", input.get("profileVersion").getAsString());
		assertEquals(
			Fingerprint.read(work.resolve("A.zip")).sha256(), input.get("sha256").getAsString()
		);
		for (var name : List.of("complete.json", "report.json", "findings.jsonl")) {
			var file = run.resolve(name);
			var original = Files.readAllBytes(file);
			Files.writeString(file, "private");
			failure("OUTPUT_IO", () -> recheck(run));
			Files.delete(file);
			failure("OUTPUT_IO", () -> recheck(run));
			Files.write(file, original);
		}
		recheck(run);
	}

	@Test
	void independentPins() throws Exception {
		var a = new CollectionFixture(work.resolve("a"));
		var b = new CollectionFixture(work.resolve("b"));
		var left = a.form("same", StressFixture.A, false);
		allow(a, left);
		var right = b.add("same", StressFixture.A);
		var map = new Mapping("form", "lemma");
		var r = new Request(side(a), side(b), map, A, Limits.DEFAULT, new Findings(TSV, run));
		compare(r);
		recheck(run);
		var report = CollectionFixture.json(Files.readString(run.resolve("report.json")));
		assertEquals("form=lemma", report.get("mapping").getAsString());
		var x = report.getAsJsonArray("a").get(0).getAsJsonObject();
		var y = report.getAsJsonArray("b").get(0).getAsJsonObject();
		assertEquals(x.get("sha256"), y.get("sha256"));
		for (var key : List.of("manifest", "profile")) {
			assertNotEquals(x.get(key + "Sha256"), y.get(key + "Sha256"));
			assertEquals(left.getAsJsonObject(key).get("sha256"), x.get(key + "Sha256"));
			assertEquals(right.getAsJsonObject(key).get("sha256"), y.get(key + "Sha256"));
		}
		assertEquals(1, y.get("scopeVersion").getAsInt());
		var inside = new Findings(TSV, b.root.resolve("out"));
		failure("OUTPUT_IO", () -> compare(new Request(r.a(), r.b(), map, A, r.limits(), inside)));
	}

	@Test
	void selectionHash() throws Exception {
		var d = (Direct) request.a();
		var other = new Direct(d.input(), d.format(), List.of("skip"), "bg", "form");
		try (var zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(d.input()))) {
			for (var name : List.of("words.txt", "skip")) {
				zip.putNextEntry(new java.util.zip.ZipEntry(name));
				zip.write(StressFixture.A);
			}
		}
		compare(request);
		var out = new Findings(JSONL, work.resolve("other"));
		compare(new Request(other, request.b(), null, A, Limits.DEFAULT, out));
		assertNotEquals(configuration(run), configuration(out.runDirectory()));
	}

	String configuration(Path directory) throws Exception {
		var report = CollectionFixture.json(Files.readString(directory.resolve("report.json")));
		return report.getAsJsonArray("a").get(0).getAsJsonObject()
			.get("configurationSha256").getAsString();
	}

	@Test
	void lateFailures() throws Exception {
		var file = work.resolve("A.zip");
		var bad = "вода́\nprivate".getBytes(UTF_8);
		bad[bad.length - 1] = -1;
		Files.write(file, StressFixture.zip("words.txt", bad));
		failure("RECORD_FAILED", () -> compare(request));
		var bytes = StressFixture.zip("words.txt", StressFixture.A);
		bytes[bytes.length - 56] ^= 1;
		Files.write(file, bytes);
		failure("SELECTION_FAILED", () -> compare(request));
		assertFalse(Files.exists(run));
		StressFixture.write(work);
		var limits = new Limits(20, 20, 20, 1000, 100, 100, 30);
		var small = new Request(request.a(), request.b(), null, A, limits, request.findings());
		failure("LIMIT", () -> compare(small));
		assertFalse(Files.exists(run));
	}

	@Test
	void archivedLinkAndRowLimits() throws Exception {
		var trace = new Limits(20, 20, 20, 1000, 100, 2, 1000);
		var limited = new Request(request.a(), request.b(), null, A, trace, request.findings());
		failure("LIMIT", () -> compare(limited));
		var tsv = new Findings(TSV, run);
		var small = new Limits(20, 20, 20, 1000, 100, 1, 15);
		failure("LIMIT", () -> compare(new Request(request.a(), request.b(), null, A, small, tsv)));
		assertFalse(Files.exists(run));
		var exact = new Limits(20, 20, 20, 1000, 100, 1, 16);
		compare(new Request(request.a(), request.b(), null, A, exact, tsv));
		recheck(run);
		assertEquals("планина́\n", Files.readString(run.resolve("findings.tsv")));
	}

	@Test
	void competingRuns() throws Exception {
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var results = pool.invokeAll(java.util.Collections.nCopies(2, () -> {
				try {
					compare(request);
					return "OK";
				} catch (ComparisonException e) {
					return e.code();
				}
			}));
			assertTrue(List.of(results.getFirst().get(), results.getLast().get()).contains("OK"));
			assertNotEquals(results.getFirst().get(), results.getLast().get());
		}
		failure("OUTPUT_IO", () -> compare(request));
		recheck(run);
		var link = Files.createSymbolicLink(work.resolve("link"), run);
		failure("OUTPUT_IO", () -> recheck(link));
		failure("OUTPUT_IO", () -> compare(roadmap(work, A, new Findings(TSV, link))));
		recheck(run);
	}

	@Test
	void outputFaults() throws Exception {
		var c = new Comparison(request);
		for (String fault : List.of("write", "close", "readback", "receipt", "finish")) {
			EvidenceFile.Factory factory = path -> {
				boolean receipt = path.endsWith("complete.json");
				return new FilterOutputStream(EvidenceFile.CREATE.open(path)) {
					@Override
					public void write(int b) throws IOException {
						if (fault.equals("write")) throw new IOException("private");
						super.write(b);
					}

					@Override
					public void close() throws IOException {
						super.close();
						if (fault.equals("close") || receipt && fault.equals("receipt")) {
							throw new IOException("private");
						}
						if (fault.equals("readback")) Files.writeString(path, "private");
					}
				};
			};
			failure("OUTPUT_IO", () -> ComparisonBundle.publish(c, factory, output -> {
				long rows = new ComparisonWriter(c).write(output);
				if (fault.equals("finish")) throw new IOException("private");
				return rows;
			}));
			assertFalse(Files.exists(run));
			failure("OUTPUT_IO", () -> recheck(run));
			try (var files = Files.list(work)) {
				assertEquals(4, files.count());
			}
		}
	}
}
