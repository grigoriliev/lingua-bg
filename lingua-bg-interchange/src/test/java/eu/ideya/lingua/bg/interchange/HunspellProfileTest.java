package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class HunspellProfileTest extends ExtractionFixture {
	static final String FULL = """
		{"schemaVersion":1,"id":"demo","version":"1","resource":{"id":"demo"},
		"input":{"format":"hunspell-%s"},"fields":[{"target":"value","path":[]}]}""";

	private static String selected(String role) {
		return FULL.formatted(role).replace("\"input\"", """
			"container":{"members":["bg.%s"]},"input" """.formatted(role));
	}

	@Test
	void settings() throws IOException {
		String projection = """
			{"schemaVersion":1,"header":false,"fields":[{"target":"value","path":[]}]}""";
		for(String role : List.of("dic", "aff")) {
			String json = FULL.formatted(role);
			var profile = load(json);
			assertEquals(TextFormatOptions.DEFAULT, profile.text);
			assertFalse(profile.header);
			assertEquals(
				digest(projection.getBytes(UTF_8)), profile.declared.transformSettingsSha256()
			);
			String options = json.replace("\"format\"", "%s,\"format\"");
			for(String key : List.of(
				"companion", "charset", "flagMode", "header", "maxFields", "mode", "maxDepth"
			)) {
				assertThrows(ProfileException.class, () ->
					load(options.formatted("\"" + key + "\":1")));
			}
			for(String limit : List.of("0", "1.5", "8388609")) {
				assertThrows(ProfileException.class, () ->
					load(options.formatted("\"maxRecordBytes\":" + limit)));
			}
			for(String selector : List.of("\"line\":true", "\"index\":1", "\"path\":[-1]")) {
				assertThrows(ProfileException.class, () ->
					load(json.replace("\"path\":[]", selector)));
			}
			var limited = load(options.formatted("\"stripInitialBom\":true,\"maxRecordBytes\":1"));
			ResourceProfiles.run(limited, file("\ufeff0"), data, report);
			assertThrows(RecordFormatException.class, () ->
				ResourceProfiles.run(limited, file("12"), data, report));
		}
	}

	@Test
	void filterBeforePathLookup() throws IOException {
		for(String role : List.of("dic", "aff")) {
			String json = FULL.formatted(role).replace("[]", "[\"unknown\"]");
			var source = file(role.equals("dic") ? "0\n" : "# layout\n");
			var result = ResourceProfiles.run(load(json), source, data, report);
			assertEquals(1, result.filtered());
			assertEquals(0, result.accepted());
			assertEquals(0, data.size());
		}
	}

	@Test
	void entryOrderAndEscapes() throws IOException {
		var profile = load(FULL.formatted("dic"));
		ResourceProfiles.run(profile, file("1\n\nа\\/б/12\nа\\/б"), data, report);
		assertEquals("""
			{"value":{"raw":"а\\\\/б/12","word":"а/б","flags":"12","morphology":null}}
			{"value":{"raw":"а\\\\/б","word":"а/б","flags":null,"morphology":null}}
			""", data.text());
		String fields = """
			"form","path":["word"]},{"target":"flags","path":["flags"]},\
			{"target":"analysis","path":["morphology"]""";
		var narrow = load(FULL.formatted("dic").replace("\"value\",\"path\":[]", fields));
		data.reset();
		ResourceProfiles.run(narrow, file("2\nа\\/б/12\nx"), data, report);
		assertEquals("""
			{"form":"а/б","flags":"12","analysis":null}
			{"form":"x","flags":null,"analysis":null}
			""", data.text());
	}

	@Test
	void heterogeneousViews() throws IOException {
		var profile = load(FULL.formatted("aff"));
		var source = file("X  a #\nSFX A Y 1\n# private\nSFX A 0 и/B .");
		for(var mode : Mode.values()) {
			report.reset();
			data.reset();
			var result = ResourceProfiles.run(profile, source, data, report, mode, null);
			assertEquals("""
				{"value":{"raw":"X  a #","kind":"directive","directive":"X","arguments":"a #",\
				"flag":null,"crossProduct":null,"count":null,"strip":null,"add":null,\
				"condition":null,"morphology":null}}
				{"value":{"raw":"SFX A Y 1","kind":"class","directive":"SFX","arguments":"A Y 1",\
				"flag":"A","crossProduct":"Y","count":"1","strip":null,"add":null,\
				"condition":null,"morphology":null}}
				{"value":{"raw":"SFX A 0 и/B .","kind":"rule","directive":"SFX",\
				"arguments":"A 0 и/B .","flag":"A","crossProduct":null,"count":null,\
				"strip":"0","add":"и/B","condition":".","morphology":null}}
				""", data.text());
			assertEquals(4, result.decoded());
			assertEquals(1, result.filtered());
			assertEquals(3, result.accepted());
			assertFalse(report.text().contains("private"));
			assertFalse(report.text().contains("SFX"));
			if(mode == Mode.RECORDS) {
				assertTrue(events().get(5).get("firstOutput").isJsonNull());
				assertEquals(3, events().get(6).get("firstOutput").getAsInt());
			} else assertEquals(3, events().size());
		}
	}

	private static Item item(String name, String body) {
		return new Item(name, body.getBytes(UTF_8));
	}

	@Test
	void separateArchiveRoles() throws IOException {
		var dic = item("bg.dic", "0\nprivate/12");
		var aff = item("bg.aff", "FLAG long");
		var source = file(ArchiveTest.zip(dic, aff));
		var entries = load(selected("dic"));
		var rules = load(selected("aff"));
		var a = ResourceProfiles.run(entries, source, data, report);
		String words = data.text();
		var b = ResourceProfiles.run(rules, source, data, report);
		assertEquals(a.inputSha256(), b.inputSha256());
		assertEquals(entries.declared, rules.declared);
		assertNotEquals(a.runId(), b.runId());
		assertNotEquals(a.configSha256(), b.configSha256());
		assertFalse(report.text().contains("bg."));
		assertFalse(report.text().contains("private"));
		for(byte[] bytes : List.of(
			ArchiveTest.zip(dic), ArchiveTest.zip(dic, item("bg.aff", "SET invalid"))
		)) {
			data.reset();
			ResourceProfiles.run(entries, file(bytes), data, report);
			assertEquals(words, data.text());
		}
		var only = file(ArchiveTest.zip(aff));
		assertEquals(1, ResourceProfiles.run(rules, only, data, report).accepted());
		assertThrows(IOException.class, () -> ResourceProfiles.run(entries, only, data, report));
	}

	@Test
	void repeatedNestedMembers() throws IOException {
		var member = item("bg.dic", "0\n\nprivate\nprivate");
		var tar = ArchiveTest.tar(item("skip", "x"), member, member);
		var inner = new Item("inner", CompressionTest.compress("gzip", tar));
		var source = file(ArchiveTest.zip(inner));
		String json = selected("dic").replace("[\"bg.dic\"]", "[\"inner\",\"bg.dic\"]");
		var result = ResourceProfiles.run(load(json), source, data, report, Mode.RECORDS, null);
		assertEquals(8, result.decoded());
		assertEquals(8, result.completed());
		assertEquals(4, result.filtered());
		assertEquals(4, result.accepted());
		assertEquals(4, data.text().lines().count());
		var trace = events();
		for(int index : List.of(3, 4, 8, 9)) {
			assertTrue(trace.get(index).get("firstOutput").isJsonNull());
		}
		assertFalse(report.text().contains("private"));
		assertFalse(report.text().contains("inner"));
		var limited = load(json.replace("\"members\"", "\"maxEntries\":3,\"members\""));
		assertThrows(IOException.class, () -> ResourceProfiles.run(limited, source, data, report));

		var broken = file(ArchiveTest.tar(item("a", "SFX A Y 1"), item("a", "SFX A 0 x")));
		var profile = load(FULL.formatted("aff"));
		var error = assertThrows(RecordFormatException.class, () ->
			ResourceProfiles.run(profile, broken, data, report));
		assertEquals(2, error.recordNumber());
	}

	@Test
	void failureStages() throws IOException {
		for(var mode : Mode.values()) {
			for(String stage : List.of("READ", "TRANSFORM", "WRITE")) {
				report.reset();
				data.reset();
				String json = FULL.formatted("aff");
				String input = "SET UTF-8\nSFX A Y 1\n# private";
				String reason = "SYNTAX";
				if(stage.equals("TRANSFORM")) {
					json = json.replace("[]", "[\"missing\"]");
					reason = "IO";
				} else if(stage.equals("WRITE")) {
					input = "X " + "a".repeat(1 << 22);
					reason = "LIMIT";
				}
				var source = file(input);
				var profile = load(json);
				assertThrows(IOException.class, () ->
					ResourceProfiles.run(profile, source, data, report, mode, null));
				var failure = events().getLast();
				assertEquals(stage, failure.get("stage").getAsString());
				assertEquals(reason, failure.get("reason").getAsString());
				boolean truncated = stage.equals("READ");
				var totals = failure.getAsJsonObject("totals");
				assertEquals(truncated ? 3 : 1, totals.get("decoded").getAsInt());
				assertEquals(truncated ? 3 : 0, totals.get("completed").getAsInt());
				if(mode == Mode.RECORDS) {
					var position = failure.getAsJsonObject("position");
					assertEquals(truncated ? 4 : 1, position.get("input").getAsInt());
				}
			}
		}
	}
}
