package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextFormatsTest {
	@Test
	void rowOwnsNonemptyFields() {
		var fields = new ArrayList<>(List.of("", "и", "и"));
		var row = new DelimitedRow(fields);
		fields.clear();
		assertEquals(List.of("", "и", "и"), row.fields());
		assertThrows(UnsupportedOperationException.class, () -> row.fields().clear());
		assertThrows(IllegalArgumentException.class, () -> new DelimitedRow(List.of()));
		assertThrows(NullPointerException.class, () -> new DelimitedRow(null));
		assertThrows(NullPointerException.class, () -> new DelimitedRow(Arrays.asList("", null)));
	}

	@Test
	void defaultsAndLimits() {
		assertEquals(new TextFormatOptions(false, 8388608, 65536), TextFormatOptions.DEFAULT);
		for(int bad : List.of(0, -1)) {
			assertThrows(IllegalArgumentException.class, () -> new TextFormatOptions(true, bad, 1));
			assertThrows(IllegalArgumentException.class, () -> new TextFormatOptions(true, 1, bad));
		}
	}

	@Test
	void builtInsAreOptInAndTyped() {
		var empty = ResourceRegistry.builder().build();
		var builtIns = TextFormats.registry();
		var custom = ResourceRegistry.builder()
			.registerReader(TextFormats.TEXT, (input, sink) -> {})
			.build();
		assertTrue(empty.formats().isEmpty());
		assertEquals(1, custom.formats().size());
		assertTrue(custom.writer(TextFormats.TEXT).isEmpty());
		assertEquals(3, builtIns.formats().size());
		assertEquals(new ResourceFormat<>("text", String.class), TextFormats.TEXT);
		assertEquals(new ResourceFormat<>("tsv", DelimitedRow.class), TextFormats.TSV);
		assertEquals(new ResourceFormat<>("csv", DelimitedRow.class), TextFormats.CSV);
		for(var key : List.of(TextFormats.TEXT, TextFormats.CSV, TextFormats.TSV)) {
			assertTrue(builtIns.reader(key).isPresent());
			assertTrue(builtIns.writer(key).isPresent());
			var wrong = new ResourceFormat<>(key.id(), Object.class);
			assertTrue(builtIns.reader(wrong).isEmpty());
			assertTrue(builtIns.writer(wrong).isEmpty());
		}
		assertTrue(builtIns.reader(new ResourceFormat<>("tsv", String.class)).isEmpty());
		assertThrows(NullPointerException.class, () -> TextFormats.registry(null));
	}
}
