package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.JsonFormats.JSON;
import static eu.ideya.lingua.bg.interchange.JsonFormats.JSONL;
import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExtractionReportTest extends ExtractionFixture {
	private static final String SETTINGS = """
		{"container":{"outer":"AUTO","maxDepth":8,"maxEntries":100000,"maxBytes":8589934592,\
		"selectorSha256":"4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945"},\
		"reader":{"format":"text","encoding":"UTF-8","maxRecordBytes":8388608,\
		"stripInitialBom":false},"writer":{"format":"text","encoding":"UTF-8",\
		"maxRecordBytes":8388608},"transform":{"id":"copy","revision":null,"settingsSha256":null}}\
		""";

	@Test
	void exactWireBytesAndConfiguration() throws IOException {
		var source = file("ѝ\n");
		var codec = new Codec<>(TEXT);
		var registry = BuiltInFormats.registry();
		var sha = digest("ѝ\n".getBytes(UTF_8));
		assertEquals("a3eab9c44999e0f4ba1975eab95a998359373b0fc4737e556170b9e6c0df92dc", sha);
		for(var mode : Mode.values()) {
			report.reset();
			data.reset();
			var id = new UUID(0, mode.ordinal());
			var time = Instant.ofEpochSecond(mode.ordinal());
			var request = new ExtractionRequest<>(
				source, ContainerOptions.DEFAULT, codec, codec, COPY, mode
			);
			var run = new ExtractionRun<>(
				request, registry.reader(TEXT).orElseThrow(), () -> (v, out) -> out.accept(v),
				registry.streamingWriter(TEXT).orElseThrow()
			);
			var result = run.execute(data, report, id, Clock.fixed(time, ZoneOffset.UTC));
			String config = digest(SETTINGS.getBytes(UTF_8));
			assertEquals(config, result.configSha256());
			String version = Extraction.class.getModule().isNamed()
				? "\"0.1.0-SNAPSHOT\"" : "null";
			String prefix = "{\"schemaVersion\":1,\"runId\":\"" + id + "\",\"seq\":";
			String expected = """
				%s1,"event":"start","startedAt":"%s","mode":"%s","declared":{"resourceId":"demo",\
				"release":null,"sourceRef":null,"rightsRef":null,"transformId":"copy",\
				"transformRevision":null,"transformSettingsSha256":null,"softwareRevision":null},\
				"runtime":{"javaVersion":"%s","interchangeVersion":%s},"settings":%s,\
				"configSha256":"%s"}
				%s2,"event":"source","inputBytes":3,"inputSha256":"%s"}
				""".formatted(
					prefix, time, mode, Runtime.version(), version, SETTINGS, config, prefix, sha
				);
			if(mode == Mode.RECORDS) expected += """
				%s3,"event":"payload","payload":1,"steps":[]}
				%s4,"event":"record","payload":1,"input":1,"firstOutput":1,"outputCount":1}
				""".formatted(prefix, prefix);
			expected += """
				%s%d,"event":"success","endedAt":"%s","totals":{"payloads":1,"decoded":1,\
				"completed":1,"filtered":0,"accepted":1},"outputBytes":3,"outputSha256":"%s"}
				""".formatted(prefix, mode == Mode.RECORDS ? 5 : 3, time, sha);
			assertArrayEquals(expected.getBytes(UTF_8), report.toByteArray());
			events();
		}
	}

	@Test
	void incompleteEvidence() throws IOException {
		var request = records(file("и"), TEXT, TEXT);
		Extraction.run(request, (v, out) -> out.accept(v), data, report);
		String valid = report.text();
		var lines = valid.lines().toList();
		for(String bad : List.of(
			valid.substring(0, valid.length() - 2),
			valid.replaceFirst(events().getFirst().get("runId").getAsString(),
				UUID.randomUUID().toString()),
			valid.replace("\"seq\":3", "\"seq\":7"),
			valid.replace("\"firstOutput\":1", "\"firstOutput\":2"),
			valid.replace("\"accepted\":1", "\"accepted\":0"),
			valid.replace(lines.getLast() + "\n", ""),
			valid + lines.getLast() + "\n"
		)) assertThrows(AssertionError.class, () -> ReportCheck.parse(bad));
		report.reset();
		assertThrows(IOException.class, () -> Extraction.run(request, (v, out) -> {
			throw new IOException();
		}, data, report));
		assertEquals("failure", events().getLast().get("event").getAsString());
	}

	@Test
	void emptySummary() throws IOException {
		var request = new ExtractionRequest<>(file(""), TEXT, JSONL, COPY);
		var result = Extraction.run(request, (v, out) -> {}, data, report);
		assertEquals(3, events().size());
		assertEquals(1, result.payloads());
		assertEquals(0, result.decoded());
		assertEquals(0, result.accepted());
	}

	private String config(
		ResourceSource source, List<String> names, Codec<JsonValue> input, String revision
	) throws IOException {
		report.reset();
		data.reset();
		var options = new ContainerOptions(ContainerOptions.Mode.AUTO, 3, 10, 1024, names);
		var labels = new ExtractionDeclaration(
			"demo", null, null, null, "copy", revision, null, null
		);
		var request = new ExtractionRequest<>(
			source, options, input, new Codec<>(JSON), labels, Mode.SUMMARY
		);
		return Extraction.run(request, (v, out) -> out.accept(v), data, report).configSha256();
	}

	@Test
	void effectiveOptionsAndPrivateSelection() throws IOException {
		var source = file(ArchiveTest.zip(new Item("a", new byte[] {91, 49, 93}),
			new Item("b", new byte[] {91, 49, 93})));
		var names = List.of("a");
		String base = config(source, names, ARRAY, null);
		assertEquals("1", data.text());
		var settings = events().getFirst().getAsJsonObject("settings");
		assertEquals(
			"ARRAY_ELEMENTS", settings.getAsJsonObject("reader").get("mode").getAsString()
		);
		assertEquals("DOCUMENT", settings.getAsJsonObject("writer").get("mode").getAsString());
		assertTrue(settings.getAsJsonObject("transform").get("revision").isJsonNull());
		assertEquals(base, config(source, names, ARRAY, null));
		assertNotEquals(base, config(source, List.of("b"), ARRAY, null));
		assertNotEquals(base, config(source, names, new Codec<>(JSON), null));
		assertNotEquals(base, config(source, names, ARRAY, "v2"));
	}
}
