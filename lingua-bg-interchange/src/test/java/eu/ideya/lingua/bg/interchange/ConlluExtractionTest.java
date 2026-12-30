package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ConlluCodecTest.BLOCK;
import static eu.ideya.lingua.bg.interchange.ConlluFormats.CONLLU;
import static eu.ideya.lingua.bg.interchange.ProfileProjectionTest.member;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConlluExtractionTest extends ExtractionFixture {
	private <T> String baseline(ResourceFormat<T> key) throws IOException {
		report.reset();
		var request = new ExtractionRequest<>(file("1\n"), key, key, COPY);
		return Extraction.run(request, (v, out) -> out.accept(v), data, report).configSha256();
	}

	@Test
	void unchangedDefaultCopyConfigurations() throws IOException {
		assertEquals(
			"646607d728f0a6b0433c0549c1da5123d3c990a1ffa76c145624b28b2fa9f32c",
			baseline(TextFormats.CSV)
		);
		assertEquals(
			"1505eba7fff6a6422adac37f5a1ad048f91e5f0736c3e418352bc6e3a8badb7c",
			baseline(TextFormats.TEXT)
		);
		assertEquals(
			"25ebdf80059f67399783a93565897b500dee4de13d1a1401aa2f9c718379712c",
			baseline(TextFormats.TSV)
		);
		assertEquals(
			"ed686e390e4fbce78a25d7551ef567d0a172693712ed66a6a2b42bce8e0b7e6a",
			baseline(JsonFormats.JSON)
		);
		assertEquals(
			"95f9511672434d78c9e8760be984d25faedc71600505cad01ea58127c3f65107",
			baseline(JsonFormats.JSONL)
		);
	}

	private String config(boolean bom, int bytes, boolean vary) throws IOException {
		report.reset();
		var json = vary ? ARRAY.json() : JsonFormatOptions.DEFAULT;
		var input = new Codec<>(CONLLU, new TextFormatOptions(bom, bytes, vary ? 1 : 2), json);
		var output = new Codec<>(CONLLU, new TextFormatOptions(vary, 300, vary ? 2 : 3), json);
		var request = new ExtractionRequest<>(
			file(BLOCK), ContainerOptions.DEFAULT, input, output, COPY, Mode.SUMMARY
		);
		var result = Extraction.run(request, (v, out) -> out.accept(v), data, report);
		String expected = """
			{"container":{"outer":"AUTO","maxDepth":8,"maxEntries":100000,"maxBytes":8589934592,\
			"selectorSha256":"%s"},\
			"reader":{"format":"conllu","encoding":"UTF-8","maxRecordBytes":%d,\
			"stripInitialBom":%s},\
			"writer":{"format":"conllu","encoding":"UTF-8","maxRecordBytes":300},\
			"transform":{"id":"copy","revision":null,"settingsSha256":null}}""".formatted(
				digest("[]".getBytes(UTF_8)), bytes, bom
			);
		assertEquals(expected, events().getFirst().get("settings").toString());
		assertEquals(digest(expected.getBytes(UTF_8)), result.configSha256());
		return result.configSha256();
	}

	@Test
	void effectiveOptions() throws IOException {
		String reference = config(true, 200, false);
		assertEquals(reference, config(true, 200, true));
		assertNotEquals(reference, config(false, 200, false));
		assertNotEquals(reference, config(true, 201, false));
	}

	private ResourceSource archive(String tail) throws IOException {
		String first = BLOCK.replaceFirst("private", "sent_id = private-1");
		String second = BLOCK.replaceFirst("private", "sent_id = private-2");
		var tar = ArchiveTest.tar(member(""), member(first.repeat(3)), member(second + tail));
		return file(ArchiveTest.zip(new Item("private", CompressionTest.compress("gzip", tar))));
	}

	@Test
	void sentencePositionsAcrossVisits() throws IOException {
		for(var mode : Mode.values()) {
			for(String stage : List.of("SUCCESS", "READ", "WRITE")) {
				data.reset();
				report.reset();
				String tail = stage.equals("READ") ? "private" : BLOCK;
				var codec = new Codec<>(CONLLU);
				var request = new ExtractionRequest<>(
					archive(tail), ContainerOptions.DEFAULT, codec, codec, COPY, mode
				);
				int[] count = {0};
				RecordTransform<ConlluSentence, ConlluSentence> copy = (s, emit) -> {
					if(++count[0] == 5 && stage.equals("WRITE")) {
						emit.accept(new ConlluSentence(List.of("private"), s.rows()));
					} else emit.accept(s);
				};
				boolean success = stage.equals("SUCCESS");
				if(success) {
					Extraction.run(request, copy, data, report);
				} else {
					var error = assertThrows(RecordFormatException.class, () ->
						Extraction.run(request, copy, data, report));
					boolean read = stage.equals("READ");
					assertEquals(read ? 2 : 5, error.recordNumber());
					var end = events().getLast();
					assertEquals(stage, end.get("stage").getAsString());
					String reason = read ? "SYNTAX" : "UNREPRESENTABLE";
					assertEquals(reason, end.get("reason").getAsString());
					if(mode == Mode.RECORDS) {
						var position = end.getAsJsonObject("position");
						assertEquals(2, position.get("input").getAsInt());
					}
				}
				assertFalse(report.text().contains("private"));
				assertFalse(report.text().contains("ѝ"));
				if(mode == Mode.SUMMARY) assertEquals(3, events().size());
				int accepted = success ? 5 : 4;
				var normalized = data.text().replaceAll("sent_id = private-[12]", "private");
				assertEquals(BLOCK.repeat(accepted), normalized);
				var totals = events().getLast().getAsJsonObject("totals");
				assertEquals(3, totals.get("payloads").getAsInt());
				assertEquals(stage.equals("READ") ? 4 : 5, totals.get("decoded").getAsInt());
				assertEquals(accepted, totals.get("completed").getAsInt());
				assertEquals(accepted, totals.get("accepted").getAsInt());
				assertEquals(0, totals.get("filtered").getAsInt());
			}
		}
	}
}
