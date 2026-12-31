package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class XmlProfileTest extends ExtractionFixture {
	static final String DOCUMENT = """
		{"schemaVersion":1,"id":"xml","version":"1","resource":{"id":"demo"},
		"input":{"format":"xml"},"fields":[{"target":"node","path":[]}]}""";

	@Test
	void closedGrammar() throws Exception {
		for(var option : List.of(
			"\"recordPath\":[]", "\"recordPath\":[1]", "\"recordPath\":\"a\"",
			"\"recordPath\":[\"a\",\"b\"],\"maxDepth\":1", "\"maxDepth\":65",
			"\"maxRecordBytes\":8388609", "\"maxRecordBytes\":0", "\"maxDepth\":1.5",
			"\"stripInitialBom\":true", "\"header\":false", "\"maxFields\":3",
			"\"wrapper\":\"x\"", "\"mode\":\"DOCUMENT\"", "\"encoding\":\"UTF-8\"",
			"\"supportDTD\":true", "\"externalEntities\":false"
		)) {
			assertThrows(ProfileException.class, () ->
				load(DOCUMENT.replace("\"format\":", option + ",\"format\":")));
		}
		for(String name : List.of("", "*", "x:y", "a[1]", "{}x", "{}", "{x", "1a", "a/b")) {
			String step = "[\"" + name + "\"]";
			assertThrows(ProfileException.class, () ->
				load(DOCUMENT.replace("\"path\":[]", "\"texts\":" + step)));
			assertThrows(ProfileException.class, () ->
				load(DOCUMENT.replace("\"format\":", "\"recordPath\":" + step + ",\"format\":")));
		}
		var texts = DOCUMENT.replace("\"path\"", "\"texts\"");
		assertThrows(ProfileException.class, () -> load(texts.replace("[]", "[],\"path\":[]")));
		assertThrows(ProfileException.class, () -> load(texts.replace("\"xml\"", "\"json\"")));
		assertNotEquals(load(texts).declared.transformSettingsSha256(),
			load(DOCUMENT).declared.transformSettingsSha256());
	}

	private ExtractionSummary run(String profile, String xml) throws IOException {
		data.reset();
		report.reset();
		return ResourceProfiles.run(load(profile), file(xml), data, report);
	}

	@Test
	void wholeAndMixed() throws Exception {
		run(DOCUMENT, "<w z='2' a='1'>а<b/>б</w>");
		assertEquals("""
			{"node":{"name":"w","attributes":{"a":"1","z":"2"},"content":["а",\
			{"name":"b","attributes":{},"content":[]},"б"]}}
			""", data.text());
		String fields = """
			{"target":"forms","texts":["form"]},{"target":"all","texts":[]},
			{"target":"none","texts":["missing"]},{"target":"nested","texts":["form","b"]}
			""";
		run(DOCUMENT.replace("{\"target\":\"node\",\"path\":[]}", fields),
			"<e> <form>к<b>ни</b>га</form><form/><form>книга</form> </e>");
		assertEquals("""
			{"forms":["книга","","книга"],"all":[" книгакнига "],"none":[],"nested":["ни"]}
			""", data.text());
	}

	@Test
	void separateIdentities() throws IOException {
		var profile = DOCUMENT.replace("\"format\":", "\"recordPath\":[\"{urn:p}e\"],\"format\":");
		var a = run(profile, "<x:e xmlns:x='urn:p'/>");
		var b = run(profile, "<y:e xmlns:y='urn:p'/>");
		assertEquals(a.configSha256(), b.configSha256());
		assertNotEquals(a.inputSha256(), b.inputSha256());
		assertFalse(report.text().contains("urn:p"));
		var changed = run(profile.replace("urn:p", "urn:q"), "<e/>");
		assertNotEquals(a.configSha256(), changed.configSha256());
		assertEquals(0, changed.decoded());
		assertEquals(0, data.size());
	}

	@Test
	void failureStages() {
		for(String path : List.of("[\"bad\"]", "[0]", "[\"content\",2]")) {
			assertThrows(ProfileMappingException.class, () ->
				run(DOCUMENT.replace("[]", path), "<r/>"));
			assertEquals("TRANSFORM", events().getLast().get("stage").getAsString());
			assertEquals("IO", events().getLast().get("reason").getAsString());
			assertEquals(0, data.size());
		}
		for(var xml : List.of(
			"<e>".repeat(64) + "</e>".repeat(64),
			"<e>" + "\"".repeat(1 << 22) + "</e>"
		)) {
			var ex = assertThrows(RecordFormatException.class, () -> run(DOCUMENT, xml));
			assertEquals("jsonl", ex.formatId());
			assertEquals(RecordFormatException.Reason.LIMIT, ex.reason());
			assertEquals("WRITE", events().getLast().get("stage").getAsString());
			assertEquals(0, data.size());
		}
	}

	@Test
	void overlappingTextSelections() {
		String profile = DOCUMENT.replace("{\"target\":\"node\",\"path\":[]}", """
			{"target":"all","texts":[]},{"target":"nested","texts":["b"]},
			{"target":"leaf","path":["content",0,"content",0]}
			""");
		var xml = "<a><b>" + "x".repeat(1 + (1 << 22)) + "</b></a>";
		var ex = assertThrows(RecordFormatException.class, () -> run(profile, xml));
		assertEquals("jsonl", ex.formatId());
		assertEquals(RecordFormatException.Reason.LIMIT, ex.reason());
		assertEquals("WRITE", events().getLast().get("stage").getAsString());
		assertEquals(0, data.size());
	}
}
