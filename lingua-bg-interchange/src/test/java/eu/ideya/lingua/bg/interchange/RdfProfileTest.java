package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.RdfStatement.Iri;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RdfProfileTest extends ExtractionFixture {
	private static final String PROFILE = """
		{"schemaVersion":1,"id":"labels","version":"1","resource":{"id":"demo"},
		"input":{"format":"ttl"},"fields":[{"target":"row","path":[]}]}""";
	private static final String BASE = "https://example.org/bg/";
	private static final String LINE = "_:x <urn:private> _:x .\n";

	private static String settings(String input) {
		return PROFILE.replace("\"format\":\"ttl\"", "\"format\":" + input);
	}

	@Test
	void closedGrammar() throws IOException {
		for(var format : List.of("ttl", "nq", "nt")) {
			String name = "\"" + format + "\"";
			load(settings(name + ",\"maxRecordBytes\":1"));
			for(var extra : List.of(
				"\"header\":false", "\"mode\":\"DOCUMENT\"", "\"maxFields\":4",
				"\"maxRecordBytes\":8388609", "\"maxRecordBytes\":0", "\"maxDepth\":2",
				"\"baseIri\":\"relative\"", "\"baseIri\":5", "\"query\":\"private\"",
				"\"endpoint\":\"private\"", "\"charset\":\"UTF-8\"", "\"stripInitialBom\":true"
			)) {
				assertThrows(ProfileException.class, () -> load(settings(name + "," + extra)));
			}
			assertThrows(ProfileException.class,
				() -> load(settings(name).replace("\"path\":[]", "\"line\":true")));
			if(!format.equals("ttl")) {
				assertThrows(ProfileException.class,
					() -> load(settings(name + ",\"baseIri\":\"urn:private\"")));
			}
		}
	}

	@Test
	void fullViewAndGraph() throws IOException {
		var profile = load(settings("\"nq\""));
		var source = file("""
			_:x <urn:p> "език"@BG .
			_:x <urn:p> "001"^^<http://www.w3.org/2001/XMLSchema#integer> _:x .
			""");
		ResourceProfiles.run(profile, source, data, report);
		String blank = """
			{"kind":"blank","value":"b1_lx","language":null,"datatype":null}""";
		String prefix = "{\"row\":{\"subject\":" + blank + ",\"predicate\":" + """
			{"kind":"iri","value":"urn:p","language":null,"datatype":null},"object":""";
		assertEquals(prefix + """
			{"kind":"literal","value":"език","language":"bg",\
			"datatype":"http://www.w3.org/1999/02/22-rdf-syntax-ns#langString"},"graph":null}}
			""" + prefix + """
			{"kind":"literal","value":"001","language":null,\
			"datatype":"http://www.w3.org/2001/XMLSchema#integer"},"graph":""" + blank + "}}\n",
			data.text());
		assertFalse(report.text().contains("език"));
	}

	@Test
	void repeatedMembers() throws IOException {
		var profile = load(PROFILE.replace("\"input\"", """
			"container":{"members":["same"]},"input" """).replace("[]", "[\"subject\",\"value\"]"));
		var bytes = ArchiveTest.tar(
			new Item("same", "# empty\n".getBytes(UTF_8)),
			new Item("skip", LINE.getBytes(UTF_8)),
			new Item("same", LINE.repeat(3).getBytes(UTF_8)),
			new Item("same", LINE.getBytes(UTF_8))
		);
		for(var mode : Mode.values()) {
			data.reset();
			report.reset();
			var result = ResourceProfiles.run(profile, file(bytes), data, report, mode, null);
			assertEquals(3, result.payloads());
			assertEquals(4, result.decoded());
			assertEquals(4, result.completed());
			assertEquals(0, result.filtered());
			assertEquals(4, result.accepted());
			assertEquals(digest(bytes), result.inputSha256());
			assertEquals("{\"row\":\"b2_lx\"}\n".repeat(3) + "{\"row\":\"b3_lx\"}\n", data.text());
			assertFalse(report.text().contains("private"));
			assertFalse(report.text().contains("b2_lx"));
			var positions = events().stream().filter(e -> e.has("input"))
				.map(e -> e.get("input").getAsInt()).toList();
			assertEquals(mode == Mode.RECORDS ? List.of(1, 2, 3, 1) : List.of(), positions);
		}
	}

	private JsonObject run(String base, String text) throws IOException {
		data.reset();
		report.reset();
		var profile = load(settings("\"ttl\",\"baseIri\":\"" + base + "\""));
		var result = ResourceProfiles.run(profile, file(text), data, report);
		var settings = events().getFirst().getAsJsonObject("settings");
		assertEquals(digest(settings.toString().getBytes(UTF_8)), result.configSha256());
		assertEquals(digest(text.getBytes(UTF_8)), result.inputSha256());
		assertFalse(report.text().contains(base));
		assertFalse(report.text().contains("private"));
		assertEquals(digest(("\"" + base + "\"").getBytes(UTF_8)),
			settings.getAsJsonObject("reader").get("baseIriSha256").getAsString());
		return settings;
	}

	@Test
	void callerAndSourceBases() throws IOException {
		String text = "<word> <urn:private> \"език\"@bg .";
		var first = run(BASE, text);
		assertTrue(data.text().contains(BASE + "word"));
		var other = run(BASE + "other/", text);
		assertNotEquals(first, other);
		assertEquals(first.get("transform"), other.get("transform"));
		assertEquals(first, run(BASE, "@base <local/> . " + text));
		assertTrue(data.text().contains(BASE + "local/word"));
		var expected = data.text();
		data.reset();
		report.reset();
		var profile = load(settings("\"ttl\",\"baseIri\":\"" + BASE + "\""));
		var path = Files.writeString(dir.resolve("other.ttl"), "@base <local/> . " + text);
		ResourceProfiles.run(profile, new ResourceSource(path), data, report);
		assertEquals(expected, data.text());
	}

	private void checkFailure(String stage, String reason, int decoded, int done) {
		var event = events().getLast();
		assertEquals(stage, event.get("stage").getAsString());
		assertEquals(reason, event.get("reason").getAsString());
		assertEquals(decoded, event.getAsJsonObject("totals").get("decoded").getAsInt());
		assertEquals(done, event.getAsJsonObject("totals").get("completed").getAsInt());
		assertFalse(report.text().contains("private"));
	}

	@Test
	void lateReadAndMissingPath() throws IOException {
		for(var mode : Mode.values()) {
			data.reset();
			report.reset();
			var source = file(LINE.repeat(2) + "\n# comment\ninvalidPrivate");
			assertThrows(RecordFormatException.class,
				() -> ResourceProfiles.run(load(PROFILE), source, data, report, mode, null));
			checkFailure("READ", "SYNTAX", 2, 2);
			if(mode == Mode.RECORDS) {
				var position = events().getLast().getAsJsonObject("position");
				assertEquals(3, position.get("input").getAsInt());
			}
		}
		for(String path : List.of("[\"graph\",\"value\"]", "[\"unknown\"]")) {
			data.reset();
			report.reset();
			var profile = load(PROFILE.replace("[]", path));
			assertThrows(ProfileMappingException.class,
				() -> ResourceProfiles.run(profile, file(LINE), data, report));
			checkFailure("TRANSFORM", "IO", 1, 0);
			assertEquals(0, data.size());
		}
	}

	@Test
	void projectionCanExceedJsonLimit() throws IOException {
		var profile = load(PROFILE.replace("\"path\":[]", """
			"path":["object","value"]},{"target":"copy","path":["object","value"]"""));
		var source = file("<urn:s> <urn:private> \"" + "x".repeat(1 << 22) + "\" .");
		assertThrows(RecordFormatException.class,
			() -> ResourceProfiles.run(profile, source, data, report));
		checkFailure("WRITE", "LIMIT", 1, 0);
	}

	@Test
	void directTransfer() throws IOException {
		var source = file(LINE + LINE.replace(" .", " _:x .").repeat(2));
		var copy = records(source, RdfFormats.NQ, RdfFormats.NQ);
		var result = Extraction.run(copy, (row, out) -> out.accept(row), data, report);
		assertEquals(3, result.accepted());
		assertEquals(data.size(), result.outputBytes());
		assertEquals(digest(data.toByteArray()), result.outputSha256());
		assertEquals(3, data.text().lines().count());
		data.reset();
		report.reset();
		var request = records(source, RdfFormats.NQ, RdfFormats.NT);
		assertThrows(RecordFormatException.class, () -> Extraction.run(
			request, (row, out) -> out.accept(row), data, report
		));
		checkFailure("WRITE", "UNREPRESENTABLE", 2, 1);
		assertEquals(LINE.replace("_:x", "_:b1_lx"), data.text());
	}

	@Test
	void independentXmlAndRdfOptions() throws IOException {
		var node = new XmlName("x");
		var wrapper = new XmlName("root");
		var xml = new XmlFormatOptions(16, 2, List.of(wrapper, node), wrapper);
		var tinyXml = new XmlFormatOptions(1, 1, List.of(), null);
		var rdf = new RdfFormatOptions(128, BASE);
		var tinyRdf = new RdfFormatOptions(1, null);
		var xmlInput = "<root><x/><x/></root>";
		var toRdf = records(file(xmlInput), XmlFormats.XML, RdfFormats.NT);
		var iri = new Iri("urn:x");
		var statement = new RdfStatement(iri, iri, iri);
		Extraction.run(toRdf, (row, out) -> out.accept(statement), data, report,
			new ExtractionOptions(xml, tinyXml, tinyRdf, rdf));
		assertEquals("<urn:x> <urn:x> <urn:x> .\n".repeat(2), data.text());
		data.reset();
		report.reset();
		var toXml = records(file("<word> <urn:p> 1, 2 ."), RdfFormats.TTL, XmlFormats.XML);
		Extraction.run(toXml, (row, out) -> {
			assertEquals(new Iri(BASE + "word"), row.subject());
			out.accept(new XmlElement(node, Map.of(), List.of()));
		}, data, report, new ExtractionOptions(tinyXml, xml, rdf, tinyRdf));
		assertEquals("<root><x></x><x></x></root>", data.text());
	}
}
