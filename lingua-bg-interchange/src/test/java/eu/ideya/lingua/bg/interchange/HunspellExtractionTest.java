package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.HunspellFormats.AFF;
import static eu.ideya.lingua.bg.interchange.HunspellFormats.DIC;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class HunspellExtractionTest extends ExtractionFixture {
	private <T> String copy(
		ResourceFormat<T> key, boolean strip, int bytes, boolean vary
	) throws IOException {
		report.reset();
		data.reset();
		var json = vary ? ARRAY.json() : JsonFormatOptions.DEFAULT;
		var reader = new Codec<>(key, new TextFormatOptions(strip, bytes, vary ? 1 : 2), json);
		var writer = new Codec<>(key, new TextFormatOptions(vary, 300, vary ? 1 : 2), json);
		var request = new ExtractionRequest<>(
			file("0\nprivate/12\n"), ContainerOptions.DEFAULT, reader, writer, COPY, Mode.SUMMARY
		);
		var result = Extraction.run(request, (v, emit) -> emit.accept(v), data, report);
		String expected = """
			{"container":{"outer":"AUTO","maxDepth":8,"maxEntries":100000,"maxBytes":8589934592,\
			"selectorSha256":"%s"},\
			"reader":{"format":"%s","encoding":"UTF-8","maxRecordBytes":%d,"stripInitialBom":%s},\
			"writer":{"format":"%s","encoding":"UTF-8","maxRecordBytes":300},\
			"transform":{"id":"copy","revision":null,"settingsSha256":null}}""".formatted(
				digest("[]".getBytes(UTF_8)), key.id(), bytes, strip, key.id()
			);
		assertEquals(expected, events().getFirst().get("settings").toString());
		assertEquals(digest(expected.getBytes(UTF_8)), result.configSha256());
		assertEquals(2, result.accepted());
		assertEquals(0, result.filtered());
		assertEquals("0\nprivate/12\n", data.text());
		assertFalse(report.text().contains("private"));
		return result.configSha256();
	}

	@Test
	void onlyEffectiveSettings() throws IOException {
		for(var key : List.of(DIC, AFF)) {
			var baseline = copy(key, false, 200, false);
			assertEquals(baseline, copy(key, false, 200, true));
			assertNotEquals(baseline, copy(key, true, 200, false));
			assertNotEquals(baseline, copy(key, false, 201, false));
		}
	}

	@Test
	void incompleteOutput() throws IOException {
		var request = records(file("SFX A Y 1\nSFX A 0 x"), AFF, AFF);
		var error = assertThrows(RecordFormatException.class, () ->
			Extraction.run(request, (v, emit) -> {
				if(v instanceof HunspellAffRecord.ClassHeader) emit.accept(v);
			}, data, report));
		assertEquals(RecordFormatException.Reason.UNREPRESENTABLE, error.reason());
		var end = events().getLast();
		assertEquals("FINISH", end.get("stage").getAsString());
		assertEquals("UNREPRESENTABLE", end.get("reason").getAsString());
		assertEquals(1, end.getAsJsonObject("totals").get("accepted").getAsInt());
	}
}
