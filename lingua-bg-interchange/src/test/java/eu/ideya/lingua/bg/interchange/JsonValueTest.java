package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.JsonFormatOptions.Mode;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NullValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonValueTest {
	@Test
	void immutableSnapshots() {
		var text = new StringValue("а");
		var list = new ArrayList<JsonValue>(List.of(text, text));
		var map = new LinkedHashMap<String, JsonValue>();
		var array = new ArrayValue(list);
		map.put("sense", NullValue.INSTANCE);
		map.put("labels", array);
		var object = new ObjectValue(map);
		list.clear();
		map.clear();
		assertEquals(List.of("sense", "labels"), List.copyOf(object.members().keySet()));
		assertEquals(NullValue.INSTANCE, object.members().get("sense"));
		assertNull(object.members().get("lemma"));
		assertEquals(List.of(text, text), array.elements());
		assertThrows(UnsupportedOperationException.class, () -> object.members().clear());
		assertThrows(UnsupportedOperationException.class, () -> array.elements().clear());
		list.add(null);
		map.put("x", null);
		assertThrows(NullPointerException.class, () -> new ArrayValue(list));
		assertThrows(NullPointerException.class, () -> new ObjectValue(map));
		assertThrows(IllegalArgumentException.class, () -> new StringValue("\ud800"));
		assertThrows(IllegalArgumentException.class, () -> new ObjectValue(Map.of("\udfff", text)));
	}

	@Test
	void constraints() {
		for(String bad : List.of("", "-", "1.", "01", " 1", "1e", "NaN", "+2", "1".repeat(513))) {
			assertThrows(IllegalArgumentException.class, () -> new NumberValue(bad));
		}
		var mode = Mode.DOCUMENT;
		assertEquals(new JsonFormatOptions(mode, 8388608, 128), JsonFormatOptions.DEFAULT);
		assertThrows(IllegalArgumentException.class, () -> new JsonFormatOptions(mode, 0, 1));
		assertThrows(IllegalArgumentException.class, () -> new JsonFormatOptions(mode, 1, -1));
		assertThrows(IllegalArgumentException.class, () -> new JsonFormatOptions(mode, 1, 257));
		assertThrows(NullPointerException.class, () -> new JsonFormatOptions(null, 1, 1));
	}
}
