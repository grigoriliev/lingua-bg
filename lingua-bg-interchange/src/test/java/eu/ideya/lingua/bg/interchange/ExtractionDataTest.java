package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.JsonFormats.JSON;
import static eu.ideya.lingua.bg.interchange.JsonFormats.JSONL;
import static eu.ideya.lingua.bg.interchange.TextFormats.CSV;
import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static eu.ideya.lingua.bg.interchange.TextFormats.TSV;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExtractionDataTest extends ExtractionFixture {
	@Test
	void originalFileAndFinalFraming() throws IOException {
		byte[] plain = "ѝ\n".getBytes(UTF_8);
		var zip = ArchiveTest.zip(new Item("keep", plain), new Item("skip"));
		for(var bytes : List.of(plain, CompressionTest.compress("gzip", plain), zip)) {
			data.reset();
			report.reset();
			var options = new ContainerOptions(
				ContainerOptions.Mode.AUTO, 3, 10, 1024, bytes == zip ? List.of("keep") : List.of()
			);
			var request = new ExtractionRequest<>(
				file(bytes), options, new Codec<>(TEXT), ARRAY, COPY, Mode.RECORDS
			);
			var result = Extraction.run(request, (v, out) ->
				out.accept(new JsonValue.StringValue(v)), data, report);
			assertEquals(bytes.length, result.inputBytes());
			assertEquals(digest(bytes), result.inputSha256());
			assertEquals(result.inputSha256(), events().get(1).get("inputSha256").getAsString());
			checkOutput("[\"ѝ\"]", result);
		}
	}

	@Test
	void missingAndModifiedSource() throws IOException {
		var source = file("x");
		var request = records(source, TEXT, JSON);
		assertThrows(ExtractionBytes.SourceChanged.class, () ->
			Extraction.run(request, (v, out) -> {
				out.accept(new JsonValue.StringValue(v));
				Files.setLastModifiedTime(source.path(), FileTime.fromMillis(1000));
			}, data, report)
		);
		assertEquals("SOURCE_CHANGED", events().getLast().get("reason").getAsString());
		assertEquals(0, data.size());
		report.reset();
		Files.delete(source.path());
		assertThrows(IOException.class, () ->
			Extraction.run(request, (v, out) -> {}, data, report)
		);
		assertEquals(2, events().size());
		assertEquals("SOURCE", events().getLast().get("stage").getAsString());
	}

	private void checkOutput(String expected, ExtractionSummary result) {
		byte[] encoded = expected.getBytes(UTF_8);
		assertArrayEquals(encoded, data.toByteArray());
		assertEquals(encoded.length, result.outputBytes());
		assertEquals(digest(encoded), result.outputSha256());
		var success = events().getLast();
		assertEquals(encoded.length, success.get("outputBytes").getAsLong());
		assertEquals(result.outputSha256(), success.get("outputSha256").getAsString());
	}

	private <T> void copy(
		String input, ResourceFormat<T> from, Codec<T> to, String expected
	) throws IOException {
		var source = file(input);
		var reader = BuiltInFormats.registry().reader(from).orElseThrow();
		var writer = to.registry().streamingWriter(to.format()).orElseThrow();
		var reference = new Destination();
		RecordPipeline.run(emit -> source.visit(ContainerOptions.DEFAULT,
			(where, bytes) -> reader.read(bytes, emit)), writer, reference);
		for(var mode : Mode.values()) {
			data.reset();
			report.reset();
			var request = new ExtractionRequest<>(
				source, ContainerOptions.DEFAULT, new Codec<>(from), to, COPY, mode
			);
			var result = Extraction.run(request, (v, out) -> out.accept(v), data, report);
			assertArrayEquals(reference.toByteArray(), data.toByteArray());
			checkOutput(expected, result);
			if(from.equals(CSV)) assertEquals(1, result.decoded());
		}
	}

	@Test
	void identicalBytesAndLogicalBoundaries() throws IOException {
		copy("ѝ", TEXT, new Codec<>(TEXT), "ѝ\n");
		copy("а\tб", TSV, new Codec<>(TSV), "а\tб\n");
		copy("и́\t\tа,б\n".repeat(2), TSV, new Codec<>(CSV), "и́,,\"а,б\"\n".repeat(2));
		copy("\"а\nб\",", CSV, new Codec<>(CSV), "\"а\nб\",\n");
		copy(" [1] ", JSON, new Codec<>(JSON), "[1]");
		copy("1\n2", JSONL, new Codec<>(JSONL), "1\n2\n");
		copy("1\n2", JSONL, ARRAY, "[1,2]");
		copy("", JSONL, ARRAY, "[]");
		copy("", JSONL, new Codec<>(JSONL), "");
		copy("", TEXT, new Codec<>(TEXT), "");
		copy("", TSV, new Codec<>(TSV), "");
		copy("", TSV, new Codec<>(CSV), "");
	}

	@Test
	void selectedVisitsAndContiguousRanges() throws IOException {
		var source = file(ArchiveTest.tar(
			new Item("words", CompressionTest.compress("gzip", "x\nи".getBytes(UTF_8))),
			new Item("skip"),
			new Item("words", CompressionTest.compress("gzip", "ѝ".getBytes(UTF_8))),
			new Item("words", new byte[0])
		));
		var options = new ContainerOptions(
			ContainerOptions.Mode.AUTO, 3, 4, 1024, List.of("words")
		);
		var codec = new Codec<>(TEXT);
		var request = new ExtractionRequest<>(source, options, codec, codec, COPY, Mode.RECORDS);
		var result = Extraction.run(request, (v, out) -> {
			if(v.equals("x")) return;
			out.accept(v);
			if(v.equals("и")) out.accept(v);
		}, data, report);
		assertEquals(3, result.payloads());
		assertEquals(3, result.decoded());
		assertEquals(1, result.filtered());
		assertEquals(3, result.accepted());
		assertEquals("и\nи\nѝ\n", data.text());
		var lines = events();
		for(int index : List.of(2, 5)) {
			var steps = lines.get(index).getAsJsonArray("steps");
			assertEquals("tar", steps.get(0).getAsJsonObject().get("layer").getAsString());
			assertEquals(
				index == 2 ? 1 : 3, steps.get(0).getAsJsonObject().get("position").getAsInt()
			);
			assertEquals("gzip", steps.get(1).getAsJsonObject().get("layer").getAsString());
			assertTrue(steps.get(1).getAsJsonObject().get("position").isJsonNull());
		}
		assertEquals(0, lines.get(3).get("outputCount").getAsInt());
		assertEquals(2, lines.get(4).get("outputCount").getAsInt());
		assertEquals(3, lines.get(6).get("firstOutput").getAsInt());
		assertEquals(3, lines.get(7).get("payload").getAsInt());
	}

	@Test
	void elementsAreInputs() throws IOException {
		var request = new ExtractionRequest<>(
			file("[1,[2],3]"), ContainerOptions.DEFAULT, ARRAY, ARRAY, COPY, Mode.RECORDS
		);
		var result = Extraction.run(request, (v, out) -> out.accept(v), data, report);
		assertEquals(3, result.completed());
		checkOutput("[1,[2],3]", result);
	}
}
