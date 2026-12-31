package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ProfileProjectionTest.member;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.example;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.internal.CommandRunner;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProfileCommandTest extends ExtractionFixture {
	private Path input, profile, output, events;

	@BeforeEach
	void files() throws IOException {
		input = file(ArchiveTest.zip(member("pos\tword\nN\tезик\n"))).path();
		profile = Files.writeString(dir.resolve("privateProfile"), example());
		output = dir.resolve("privateData");
		events = dir.resolve("privateReport");
	}

	private String command() {
		return "extract --report " + events + " --input " + input + " --profile " + profile
			+ " --output " + output;
	}

	private void invoke(int expected, String command) throws IOException {
		var out = new ByteArrayOutputStream();
		var err = new ByteArrayOutputStream();
		int status = CommandRunner.run(
			command.split(" "),
			BuiltInFormats.registry(),
			new PrintStream(out),
			new PrintStream(err)
		);
		assertEquals(expected, status);
		assertEquals(0, out.size());
		assertEquals(expected == 0, err.size() == 0);
		assertTrue(err.size() < 200);
		assertFalse(err.toString(UTF_8).contains("private"));
		try(var files = Files.list(dir)) {
			assertFalse(files.anyMatch(p -> p.getFileName().toString().startsWith(".extract-")));
		}
	}

	@Test
	void grammarAndProfileBeforeInput() throws IOException {
		var command = command();
		for(String invalid : List.of(
			"extract", command + " extra", command + " --records --records",
			command + " --report x", command + " --invalid", command + " --input x",
			command.replace("--input", "--in"), command.replace("--input " + input, ""),
			command.replace(input.toString() + " ", ""), command.replace(" " + output, "")
		)) invoke(2, invalid);
		Files.writeString(profile, "{\"private\":true}");
		Files.delete(input);
		invoke(2, command);
		assertTrue(Files.notExists(output));
		assertTrue(Files.notExists(events));
	}

	@Test
	void aliasesAndOccupiedDestinations() throws IOException {
		var link = Files.createSymbolicLink(dir.resolve("link"), dir);
		var alias = Files.createLink(dir.resolve("alias"), input);
		var symbolic = Files.createSymbolicLink(dir.resolve("symbolic"), profile);
		var linked = link.resolve("privateReport");
		for(Path path : List.of(input, profile, alias, symbolic, events, linked)) {
			invoke(2, command().replace(output.toString(), path.toString()));
		}
		invoke(2, command().replace(input.toString(), profile.toString()));
		assertTrue(Files.notExists(events));
		Files.createSymbolicLink(output, dir.resolve("missing"));
		invoke(1, command());
		assertTrue(Files.isSymbolicLink(output));
		Files.delete(output);
		Files.writeString(events, "keep");
		invoke(1, command());
		assertTrue(Files.notExists(output));
		assertEquals("keep", Files.readString(events));
		Files.writeString(output, "old");
		invoke(1, command());
		assertEquals("old", Files.readString(output));
	}

	@Test
	void lateFailure() throws IOException {
		Files.write(input, ArchiveTest.zip(member("word\tpos\nprivate\tN\nprivate")));
		invoke(1, command());
		assertTrue(Files.notExists(output));
		var trace = Files.readString(events);
		assertFalse(trace.contains("private"));
		var terminal = ReportCheck.parse(trace).getLast();
		assertEquals("failure", terminal.get("event").getAsString());
		assertEquals(1, terminal.getAsJsonObject("totals").get("accepted").getAsInt());
	}

	@Test
	void sameResultsAsJava() throws IOException {
		compareWithJava();
	}

	@Test
	void hunspellProfiles() throws IOException {
		String dictionary = "2\nкнига/A st:книга po:N\nкнига\n";
		String affix = "SET UTF-8\n# Synthetic example\nSFX A Y 1\nSFX A а и а is:pl\n";
		var archive = ArchiveTest.zip(
			new Item("bg.dic", dictionary.getBytes(UTF_8)),
			new Item("bg.aff", affix.getBytes(UTF_8))
		);
		for(String role : List.of("dic", "aff")) {
			output = dir.resolve(role + ".data");
			events = dir.resolve(role + ".report");
			String json = HunspellProfileTest.FULL.formatted(role);
			Files.writeString(profile, json.replace("\"format\"", "\"header\":false,\"format\""));
			Files.deleteIfExists(input);
			invoke(2, command());
			assertTrue(Files.notExists(output));
			assertTrue(Files.notExists(events));
			Files.writeString(profile, json);
			Files.writeString(input, role.equals("dic") ? "0\nx\nbad/" : affix + "PFX B Y 1");
			invoke(1, command());
			assertTrue(Files.notExists(output));
			var end = ReportCheck.parse(Files.readString(events)).getLast();
			assertEquals("READ", end.get("stage").getAsString());
			Files.delete(events);
			boolean dic = role.equals("dic");
			String fields = dic ? "\"entry\",\"path\":[]" : """
				"kind","path":["kind"]},{"target":"source","path":["raw"]""";
			String id = dic ? "bg-entries" : "bg-rules";
			json = json.replace("\"value\",\"path\":[]", fields)
				.replaceFirst("\"demo\"", "\"" + id + "\"")
				.replace("\"demo\"", "\"demo\",\"release\":\"v1\"");
			Files.writeString(input, dic ? dictionary : affix);
			Files.writeString(profile, json);
			compareWithJava();
			String plain = data.text();
			assertEquals(dic ? 2 : 3, plain.lines().count());
			Files.write(input, archive);
			String selector = "\"container\":{\"members\":[\"bg." + role + "\"]},";
			Files.writeString(profile, json.replace("\"input\"", selector + "\"input\""));
			compareWithJava();
			assertEquals(plain, data.text());
		}
	}

	private void compareWithJava() throws IOException {
		for(var mode : Mode.values()) {
			data.reset();
			report.reset();
			var run = Files.createTempDirectory(dir, mode.name());
			output = run.resolve("data");
			events = run.resolve("report");
			var source = new ResourceSource(input);
			var result = ResourceProfiles.run(
				load(Files.readString(profile)), source, data, report, mode, null
			);
			invoke(0, command() + (mode == Mode.RECORDS ? " --records" : ""));
			assertArrayEquals(data.toByteArray(), Files.readAllBytes(output));
			var cli = ReportCheck.parse(Files.readString(events));
			assertEquals(events().size(), cli.size());
			var start = cli.getFirst();
			assertNotEquals(result.runId().toString(), start.get("runId").getAsString());
			assertEquals(result.configSha256(), start.get("configSha256").getAsString());
			assertEquals(events().getLast().get("totals"), cli.getLast().get("totals"));
		}
	}

	@Test
	void sentenceOptionsBeforeMissingInput() throws IOException {
		Files.delete(input);
		for(String bad : List.of(
			"\"maxFields\":10", "\"header\":false", "\"maxDepth\":2", "\"mode\":\"DOCUMENT\"",
			"\"maxRecordBytes\":0", "\"maxRecordBytes\":8388609", "\"maxRecordBytes\":1.2",
			"\"private\":false", "\"stripInitialBom\":1"
		)) {
			String invalid = ConlluProfileTest.FULL.replace("\"conllu\"", "\"conllu\"," + bad);
			Files.writeString(profile, invalid);
			invoke(2, command());
			assertTrue(Files.notExists(output));
			assertTrue(Files.notExists(events));
		}
	}

	@Test
	void plainSentences() throws IOException {
		Files.writeString(profile, ConlluProfileTest.SELECT);
		Files.writeString(input, ConlluCodecTest.WORD.replace("ѝ", "език"));
		compareWithJava();
		assertEquals("{\"first\":\"език\",\"notes\":[]}\n", data.text());
	}

	@Test
	void archivedSentences() throws IOException {
		Files.writeString(profile, ConlluProfileTest.SELECT);
		var first = member(ConlluCodecTest.BLOCK);
		Files.write(input, ArchiveTest.tar(first, member(ConlluCodecTest.WORD)));
		compareWithJava();
		assertEquals(2, data.text().lines().count());
		Files.write(input, ArchiveTest.tar(first, member(ConlluCodecTest.BLOCK + "private")));
		for(var mode : Mode.values()) {
			output = dir.resolve("failed-" + mode);
			events = dir.resolve("trace-" + mode);
			invoke(1, command() + (mode == Mode.RECORDS ? " --records" : ""));
			assertTrue(Files.notExists(output));
			String trace = Files.readString(events);
			assertFalse(trace.contains("private"));
			var end = ReportCheck.parse(trace).getLast();
			assertEquals("READ", end.get("stage").getAsString());
			assertEquals("SYNTAX", end.get("reason").getAsString());
			assertEquals(2, end.getAsJsonObject("totals").get("accepted").getAsInt());
		}
	}

	@Test
	void xmlExamples() throws IOException {
		var docs = Files.readString(Path.of("README.md")).split("### XML profiles")[1];
		String xml = docs.split("```xml")[1].split("```")[0].strip();
		String settings = docs.split("```json")[1].split("```")[0];
		String expected = docs.split("```jsonl")[1].split("```")[0].stripLeading();
		var item = new Item("data/words.xml", xml.getBytes(UTF_8));
		Files.write(input, ArchiveTest.zip(item));
		Files.writeString(profile, settings);
		compareWithJava();
		assertEquals(expected, data.text());
		String plain = settings.replace("\"container\": {\"members\": [\"data/words.xml\"]},", "");
		Files.writeString(profile, plain);
		Files.writeString(input, xml);
		compareWithJava();
		assertEquals(expected, data.text());
		Files.writeString(input, "<lex/>");
		compareWithJava();
		assertEquals(0, data.size());
		Files.writeString(input, xml + "<bad/>");
		output = dir.resolve("late");
		events = dir.resolve("failure");
		invoke(1, command());
		assertTrue(Files.notExists(output));
		var end = ReportCheck.parse(Files.readString(events)).getLast();
		assertEquals("READ", end.get("stage").getAsString());
		assertEquals(2, end.getAsJsonObject("totals").get("completed").getAsInt());

		String one = "<lex xmlns='urn:bg'><entry xml:id='e2'><form>език</form></entry></lex>";
		Files.write(input, ArchiveTest.zip(item, new Item("other", one.getBytes(UTF_8))));
		compareWithJava();
		assertEquals(expected + expected.lines().toList().getLast() + "\n", data.text());
		Files.writeString(profile, XmlProfileTest.DOCUMENT);
		compareWithJava();
		assertEquals(2, data.text().lines().count());
		Files.writeString(input, one);
		compareWithJava();
		assertEquals(1, data.text().lines().count());
		Files.delete(input);
		Files.writeString(profile, plain.replace("\"texts\"", "\"header\""));
		invoke(2, command());
	}
}
