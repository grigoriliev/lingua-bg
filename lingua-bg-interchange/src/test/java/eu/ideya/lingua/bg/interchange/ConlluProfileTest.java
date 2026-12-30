package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ConlluCodecTest.BLOCK;
import static eu.ideya.lingua.bg.interchange.ConlluCodecTest.WORD;
import static eu.ideya.lingua.bg.interchange.ProfileProjectionTest.member;
import static eu.ideya.lingua.bg.interchange.ResourceProfileTest.load;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ConlluProfileTest extends ExtractionFixture {
	static final String FULL = """
		{"schemaVersion":1,"id":"bg-sentences","version":"1","resource":{"id":"synthetic"},\
		"input":{"format":"conllu"},"fields":[{"target":"sentence","path":[]}]}""";
	static final String SELECT = FULL.replace("\"sentence\",\"path\":[]", """
		"first","path":["rows",0,"FORM"]},{"target":"notes","path":["comments"]""");

	@Test
	void readerAndProjectionIdentity() throws IOException {
		var plain = load(FULL);
		assertEquals(TextFormatOptions.DEFAULT, plain.text);
		String configured = FULL.replace("\"conllu\"", """
			"conllu","maxRecordBytes":128,"stripInitialBom":true""");
		var custom = load(configured);
		assertEquals(128, custom.text.maxRecordBytes());
		String mapping = """
			{"schemaVersion":1,"header":false,"fields":[{"target":"sentence","path":[]}]}""";
		assertEquals(digest(mapping.getBytes(UTF_8)), custom.declared.transformSettingsSha256());
		assertEquals(plain.declared, custom.declared);
		var one = ResourceProfiles.run(plain, file(BLOCK), data, report);
		report.reset();
		var two = ResourceProfiles.run(custom, file("\ufeff" + BLOCK), data, report);
		assertNotEquals(one.configSha256(), two.configSha256());
		assertThrows(RecordFormatException.class, () ->
			ResourceProfiles.run(custom, file("#".repeat(129)), data, report));
		for(String selector : List.of(
			"\"line\":true", "\"index\":1", "\"column\":\"private\"", "\"path\":null",
			"\"path\":[-1]", "\"path\":[true]", "\"path\":[1.5]", "\"path\":[2147483648]"
		)) {
			assertThrows(ProfileException.class, () -> load(FULL.replace("\"path\":[]", selector)));
		}
	}

	@Test
	void mixedRows() throws IOException {
		String input = """
			# x
			# x
			0.1	_	_	_	_	_	_	_	1:dep	_
			1-2	ab	_	_	_	_	_	_	_	_
			1	a	_	_	_	_	_	_	_	_
			2	b	_	_	_	_	_	_	_	_
			""";
		ResourceProfiles.run(load(FULL), file(input), data, report);
		String row = """
			{"ID":"%s","FORM":"%s","LEMMA":"_","UPOS":"_","XPOS":"_","FEATS":"_",\
			"HEAD":"_","DEPREL":"_","DEPS":"%s","MISC":"_"}""";
		String expected = """
			{"sentence":{"comments":["# x","# x"],"rows":[%s,%s,%s,%s]}}
			""".formatted(
				row.formatted("0.1", "_", "1:dep"),
				row.formatted("1-2", "ab", "_"),
				row.formatted("1", "a", "_"),
				row.formatted("2", "b", "_")
			);
		assertEquals(expected, data.text());
		data.reset();
		ResourceProfiles.run(load(SELECT.replace(",0,", ",1,")), file(input), data, report);
		assertEquals("{\"first\":\"ab\",\"notes\":[\"# x\",\"# x\"]}\n", data.text());
	}

	@Test
	void simultaneousArchiveRuns() throws Exception {
		var profile = load(SELECT);
		var source = file(ArchiveTest.tar(member(BLOCK.repeat(2)), member(WORD)));
		var other = new Destination();
		var trace = new Destination();
		try(var threads = Executors.newVirtualThreadPerTaskExecutor()) {
			var a = threads.submit(() ->
				ResourceProfiles.run(profile, source, data, report, Mode.RECORDS, null));
			var b = threads.submit(() -> ResourceProfiles.run(profile, source, other, trace));
			assertEquals(a.get().configSha256(), b.get().configSha256());
			assertEquals(2, a.get().payloads());
			assertEquals(3, a.get().accepted());
			assertEquals(0, b.get().filtered());
		}
		assertEquals(other.text(), data.text());
		assertEquals(8, events().size());
		assertFalse(report.text().contains("private"));
	}

	@Test
	void unresolvedOrExpanded() throws IOException {
		for(var mode : Mode.values()) {
			for(String path : List.of("\"missing\"", "\"rows\",1", "\"rows\",\"FORM\"", "")) {
				data.reset();
				report.reset();
				boolean expand = path.isEmpty();
				String fields = expand ? """
					"rows",0,"FORM"]},{"target":"again","path":["rows",0,"FORM"\
					""" : path;
				var profile = load(FULL.replace("[]", "[" + fields + "]"));
				var source = file(expand ? WORD.replace("ѝ", "a".repeat(1 << 22)) : BLOCK);
				assertThrows(IOException.class, () ->
					ResourceProfiles.run(profile, source, data, report, mode, null));
				var failure = events().getLast();
				assertEquals(expand ? "WRITE" : "TRANSFORM", failure.get("stage").getAsString());
				assertEquals(expand ? "LIMIT" : "IO", failure.get("reason").getAsString());
				var totals = failure.getAsJsonObject("totals");
				assertEquals(1, totals.get("decoded").getAsInt());
				assertEquals(0, totals.get("completed").getAsInt());
				assertEquals(0, totals.get("accepted").getAsInt());
				assertEquals(0, data.size());
			}
		}
	}
}
