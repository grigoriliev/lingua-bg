package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.LINES;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.example;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileProjectionTest extends ExtractionFixture {
	static final String ROWS = LINES.replace("text", "csv").replace(
		"\"line\":true", "\"index\":2},{\"target\":\"code\",\"index\":1"
	);
	static final String JSON = LINES.replace("text", "json")
		.replace("\"line\":true", "\"path\":[]");

	static Item member(String content) {
		return new Item("data/words.tsv", content.getBytes(UTF_8));
	}

	void check(String profile, String input, String expected) throws IOException {
		data.reset();
		report.reset();
		ResourceProfiles.run(load(profile), file(input), data, report);
		assertArrayEquals(expected.getBytes(UTF_8), data.toByteArray());
		assertEquals(3, events().size());
	}

	@Test
	void strings() throws IOException {
		check(LINES, " ѝ \n\n", "{\"form\":\" ѝ \"}\n{\"form\":\"\"}\n");
		check(LINES, "\ufeffкни́га", "{\"form\":\"\ufeffкни́га\"}\n");
		var strip = LINES.replace("\"text\"", "\"text\",\"stripInitialBom\":true");
		check(strip, "\ufeffкни́га", "{\"form\":\"кни́га\"}\n");
		check(ROWS, "001,\"\",unused", "{\"form\":\"\",\"code\":\"001\"}\n");
		check(ROWS, "0,\"x\r\ny\"", "{\"form\":\"x\\r\\ny\",\"code\":\"0\"}\n");
		check(ROWS.replace("csv", "tsv"), "x\t\"\"", "{\"form\":\"\\\"\\\"\",\"code\":\"x\"}\n");
		data.reset();
		assertThrows(ProfileMappingException.class, () ->
			ResourceProfiles.run(load(ROWS), file("x"), data, report)
		);
		assertEquals(0, data.size());
	}

	@Test
	void workedExample() throws IOException {
		var source = file(ArchiveTest.zip(member("pos\tword\nN\tезик\n")));
		var result = ResourceProfiles.run(load(example()), source, data, report);
		var expected = "{\"form\":\"език\",\"tag\":\"N\"}\n".getBytes(UTF_8);
		assertArrayEquals(expected, data.toByteArray());
		assertEquals(1, result.filtered());
		assertEquals(1, result.accepted());
	}

	@Test
	void headersPerVisit() throws IOException {
		var source = file(ArchiveTest.tar(member("pos\tword\nN\tа"), member("word\tpos\nб\tV")));
		var profile = load(example());
		for(var mode : Mode.values()) {
			data.reset();
			report.reset();
			var result = ResourceProfiles.run(profile, source, data, report, mode, "test");
			assertEquals(
				"{\"form\":\"а\",\"tag\":\"N\"}\n{\"form\":\"б\",\"tag\":\"V\"}\n", data.text()
			);
			assertEquals(2, result.payloads());
			assertEquals(4, result.decoded());
			assertEquals(4, result.completed());
			assertEquals(2, result.filtered());
			assertEquals(2, result.accepted());
			var events = events();
			assertEquals(mode == Mode.RECORDS ? 9 : 3, events.size());
			if(mode == Mode.RECORDS) {
				for(int i : List.of(3, 6)) {
					assertTrue(events.get(i).get("firstOutput").isJsonNull());
					assertEquals(i / 3, events.get(i + 1).get("firstOutput").getAsInt());
				}
			}
		}
	}

	@Test
	void requiredHeader() throws IOException {
		var profile = load(example());
		ResourceProfiles.run(profile, file(ArchiveTest.tar(member("word\tpos"))), data, report);
		assertEquals(0, data.size());
		for(String bad : List.of(
			"", "word\tpos\t", "word\tpos\tx\tx", "Word\tpos", "word \tpos", "word\tpos\nx"
		)) {
			report.reset();
			var source = file(ArchiveTest.tar(member(bad)));
			assertThrows(ProfileMappingException.class, () ->
				ResourceProfiles.run(profile, source, data, report, Mode.RECORDS, null)
			);
			var failure = events().getLast();
			assertEquals("TRANSFORM", failure.get("stage").getAsString());
			assertEquals("IO", failure.get("reason").getAsString());
			var position = failure.getAsJsonObject("position");
			assertEquals(1, position.get("payload").getAsInt());
			assertEquals(bad.isEmpty(), position.get("input").isJsonNull());
			var totals = failure.getAsJsonObject("totals");
			int completed = bad.contains("\n") ? 1 : 0;
			assertEquals(completed, totals.get("completed").getAsInt());
			assertEquals(completed, totals.get("filtered").getAsInt());
			assertEquals(bad.isEmpty() ? 0 : completed + 1, totals.get("decoded").getAsInt());
			assertEquals(0, data.size());
		}
	}

	@Test
	void documentsAndElements() throws IOException {
		var input = "[{\"n\":1.00},null]";
		check(JSON, input, "{\"form\":" + input + "}\n");
		var array = JSON.replace("\"json\"", "\"json\",\"mode\":\"ARRAY_ELEMENTS\"");
		check(array, input, "{\"form\":{\"n\":1.00}}\n{\"form\":null}\n");
		check(array, "[]", "");
		assertThrows(RecordFormatException.class, () -> check(array, "{}", ""));
	}

	@Test
	void typedPaths() throws IOException {
		var path = JSON.replace("json", "jsonl").replace("[]", "[\"forms\",0,\"0\"]");
		String first = "{\"forms\":[{\"0\":null}]}\r\n";
		for(String bad : List.of("{}", "{\"forms\":[]}", "{\"forms\":[[]]}", "null")) {
			assertThrows(ProfileMappingException.class, () -> check(path, first + bad, ""));
			assertEquals("{\"form\":null}\n", data.text());
			assertTrue(events().getLast().get("position").isJsonNull());
		}
	}
}
