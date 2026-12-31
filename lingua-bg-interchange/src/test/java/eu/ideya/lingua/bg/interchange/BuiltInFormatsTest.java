package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BuiltInFormatsTest {
	private List<String> ids(ResourceRegistry registry) {
		return registry.formats().stream().map(ResourceRegistry.Descriptor::id).toList();
	}

	@Test
	void scopeAndLookup() {
		var combined = BuiltInFormats.registry();
		var empty = ResourceRegistry.builder().build();
		var custom = ResourceRegistry.builder().registerReader(TextFormats.TEXT, (i, s) -> {})
			.build();
		assertTrue(empty.formats().isEmpty());
		assertEquals(List.of("text"), ids(custom));
		assertEquals(List.of("csv", "text", "tsv"), ids(TextFormats.registry()));
		assertEquals(List.of("json", "jsonl"), ids(JsonFormats.registry()));
		assertEquals(List.of("conllu"), ids(ConlluFormats.registry()));
		assertEquals(List.of("hunspell-aff", "hunspell-dic"), ids(HunspellFormats.registry()));
		assertEquals(List.of("xml"), ids(XmlFormats.registry()));
		assertEquals(List.of("nq", "nt", "ttl"), ids(RdfFormats.registry()));
		var all = List.of(
			"conllu", "csv", "hunspell-aff", "hunspell-dic", "json", "jsonl",
			"nq", "nt", "text", "tsv", "ttl", "xml"
		);
		for(var key : List.of(
			new ResourceFormat<>("hunspell-aff", HunspellDicRecord.class),
			new ResourceFormat<>("hunspell-dic", HunspellAffRecord.class)
		)) {
			assertTrue(combined.reader(key).isEmpty());
			assertTrue(combined.writer(key).isEmpty());
			assertTrue(combined.streamingWriter(key).isEmpty());
		}
		assertEquals(all, ids(combined));
		var wrong = new ResourceFormat<>("conllu", DelimitedRow.class);
		assertTrue(combined.reader(wrong).isEmpty());
		assertTrue(combined.writer(wrong).isEmpty());
		assertTrue(combined.streamingWriter(wrong).isEmpty());
		var keys = List.of(
			RdfFormats.NQ, RdfFormats.NT, RdfFormats.TTL,
			XmlFormats.XML, ConlluFormats.CONLLU, HunspellFormats.AFF, HunspellFormats.DIC,
			TextFormats.CSV, TextFormats.TEXT, TextFormats.TSV, JsonFormats.JSON, JsonFormats.JSONL
		);
		for(var key : keys) {
			assertTrue(combined.reader(key).isPresent());
			var writer = combined.writer(key).orElseThrow();
			assertSame(writer, combined.streamingWriter(key).orElseThrow());
		}
		for(String id : List.of("json", "tsv", "xml", "ttl", "nt", "nq")) {
			var key = new ResourceFormat<>(id, String.class);
			assertTrue(combined.reader(key).isEmpty());
			assertTrue(combined.writer(key).isEmpty());
			assertTrue(combined.streamingWriter(key).isEmpty());
		}
	}

	@Test
	void independentOptions() throws IOException {
		var json = new JsonFormatOptions(JsonFormatOptions.Mode.ARRAY_ELEMENTS, 5, 1);
		var registry = BuiltInFormats.registry(new TextFormatOptions(false, 1, 1), json);
		var text = registry.reader(TextFormats.TEXT).orElseThrow();
		var input = new ByteArrayInputStream("[0,1]".getBytes(UTF_8));
		assertThrows(RecordFormatException.class, () -> text.read(input, s -> {}));
		for(var key : List.of(JsonFormats.JSON, JsonFormats.JSONL)) {
			input.reset();
			var values = new ArrayList<JsonValue>();
			registry.reader(key).orElseThrow().read(input, values::add);
			assertEquals(key == JsonFormats.JSON ? 2 : 1, values.size());
		}
	}
}
