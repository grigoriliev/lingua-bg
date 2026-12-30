package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ProfileProjectionTest.member;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.LINES;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.example;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ProfileRunTest extends ExtractionFixture {
	@Test
	void nestedSelectionAndSkippedLimits() throws IOException {
		var item = member("word\tpos\nprivate\tN");
		var tar = ArchiveTest.tar(item, item, new Item("skip"));
		byte[] zip = ArchiveTest.zip(new Item("data.tar", tar));
		var source = file(zip);
		var nested = example().replace("[\"data/", "[\"data.tar\",\"data/");
		var result = ResourceProfiles.run(load(nested), source, data, report);
		assertEquals(2, result.accepted());
		assertEquals(digest(zip), result.inputSha256());
		for(String invalid : List.of(
			nested.replace("words.tsv", "other"),
			nested.replace("\"members\"", "\"maxEntries\":3,\"members\"")
		)) {
			report.reset();
			data.reset();
			assertThrows(IOException.class, () ->
				ResourceProfiles.run(load(invalid), source, data, report)
			);
			assertEquals("TRAVERSAL", events().getLast().get("stage").getAsString());
			assertFalse(report.text().contains("private"));
		}
	}

	@Test
	void independentRuns() throws Exception {
		var profile = load(example());
		var one = file(ArchiveTest.zip(member("word\tpos\nx\tN")));
		var two = new ResourceSource(Files.write(
			dir.resolve("other"), ArchiveTest.zip(member("pos\tword\nV\ty"))
		));
		assertThrows(IllegalArgumentException.class, () ->
			ResourceProfiles.run(profile, new ResourceSource(dir), data, data)
		);
		assertEquals(0, data.size());
		var other = new Destination();
		var trace = new Destination();
		try(var threads = Executors.newVirtualThreadPerTaskExecutor()) {
			var a = threads.submit(() -> ResourceProfiles.run(profile, one, data, report));
			var b = threads.submit(() -> ResourceProfiles.run(profile, two, other, trace));
			assertNotEquals(a.get().runId(), b.get().runId());
			assertEquals(1, a.get().accepted());
			assertEquals(1, b.get().accepted());
		}
		assertEquals("{\"form\":\"x\",\"tag\":\"N\"}\n", data.text());
		assertEquals("{\"form\":\"y\",\"tag\":\"V\"}\n", other.text());
		assertEquals(3, ReportCheck.parse(trace.text()).size());
	}

	private String config(String profile, ResourceSource source) throws IOException {
		report.reset();
		return ResourceProfiles.run(load(profile), source, data, report).configSha256();
	}

	@Test
	void reproducibleProjection() throws IOException {
		var source = file(ArchiveTest.zip(member("pos\tword\nN\tprivate")));
		String literal = """
			{"schemaVersion":1,"header":true,"fields":[{"target":"form","column":"word"},\
			{"target":"tag","column":"pos"}]}""";
		var hash = digest(literal.getBytes(UTF_8));
		String original = example();
		var config = config(original, source);
		var start = events().getFirst();
		var declared = start.getAsJsonObject("declared");
		assertEquals(hash, declared.get("transformSettingsSha256").getAsString());
		assertEquals("demo-bg", declared.get("transformId").getAsString());
		assertEquals("1", declared.get("transformRevision").getAsString());
		assertTrue(declared.get("softwareRevision").isJsonNull());
		assertTrue(declared.get("rightsRef").isJsonNull());
		assertEquals("SUMMARY", start.get("mode").getAsString());
		for(String key : List.of("private", "data/words", "\"word\"", "\"form\"", "position")) {
			assertFalse(report.text().contains(key));
		}
		var equivalent = original.replace("\"target\": \"form\", \"column\": \"word\"",
			"\"column\":\"w\\u006frd\",\"target\":\"form\"")
			.replace("\"header\"", "\"maxFields\":65536,\"header\"");
		assertEquals(config, config(equivalent, source));
		assertEquals(config, config(original.replace("v1", "v2"), source));
		assertEquals("v2", events().getFirst().getAsJsonObject("declared").get("release")
			.getAsString());
		var limit = original.replace("\"header\"", "\"maxFields\":2,\"header\"");
		assertNotEquals(config, config(limit, source));
		assertEquals(hash, load(limit).declared.transformSettingsSha256());
		var reversed = original.replace("\"form\"", "\"tmp\"").replace("\"tag\"", "\"form\"")
			.replace("\"tmp\"", "\"tag\"").replace("\"pos\"", "\"tmp\"")
			.replace("\"word\"", "\"pos\"").replace("\"tmp\"", "\"word\"");
		for(var changed : List.of(
			reversed,
			original.replace("\"form\"", "\"lemma\""),
			original.replace("\"word\"", "\"pos\""),
			original.replace("true", "false").replace("\"column\": \"word\"", "\"index\":2")
				.replace("\"column\": \"pos\"", "\"index\":1")
		)) {
			assertNotEquals(hash, load(changed).declared.transformSettingsSha256());
			assertNotEquals(config, config(changed, source));
		}
	}

	@Test
	void failures() throws IOException {
		var profile = load(LINES);
		assertThrows(IOException.class, () ->
			ResourceProfiles.run(profile, new ResourceSource(dir.resolve("missing")), data, report)
		);
		assertEquals("SOURCE", events().getLast().get("stage").getAsString());
		report.reset();
		var small = load(LINES.replace("\"text\"", "\"text\",\"maxRecordBytes\":1"));
		assertThrows(RecordFormatException.class, () ->
			ResourceProfiles.run(small, file("x\nprivate"), data, report)
		);
		assertEquals("READ", events().getLast().get("stage").getAsString());
		assertFalse(report.text().contains("private"));
		assertEquals("{\"form\":\"x\"}\n", data.text());
		var problem = new IOException("private");
		var broken = new OutputStream() {
			@Override public void write(int b) throws IOException { throw problem; }
		};
		report.reset();
		assertSame(problem, assertThrows(IOException.class, () ->
			ResourceProfiles.run(profile, file("x"), broken, report)
		));
		assertEquals("WRITE", events().getLast().get("stage").getAsString());
		assertFalse(report.text().contains("private"));
		data.reset();
		assertSame(problem, assertThrows(IOException.class, () ->
			ResourceProfiles.run(profile, file("x"), data, broken)
		));
		assertEquals(0, data.size());
	}
}
