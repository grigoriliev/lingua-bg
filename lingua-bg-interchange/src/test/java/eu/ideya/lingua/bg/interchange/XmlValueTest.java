package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.XmlContent.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class XmlValueTest {
	@Test
	void immutable() {
		var n = new XmlName("a");
		var q = new XmlName("u", "a");
		assertNotEquals(n, q);
		var attrs = new HashMap<>(Map.of(n, "x", q, "y"));
		var child = new XmlElement(q, Map.of(), List.of());
		var items = new ArrayList<XmlContent>(List.of(
			new Text("a"), new Text(" б"), child, child, new Text("")
		));
		var e = new XmlElement(n, attrs, items);
		items.clear();
		attrs.clear();
		assertEquals(List.of(new Text("a б"), child, child), e.content());
		assertEquals(Map.of(q, "y", n, "x"), e.attributes());
		assertThrows(UnsupportedOperationException.class, e.content()::clear);
		assertThrows(UnsupportedOperationException.class, e.attributes()::clear);
	}

	@Test
	void limits() {
		var path = new ArrayList<>(List.of(new XmlName("a")));
		var options = new XmlFormatOptions(1, 128, path, null);
		path.clear();
		assertEquals(1, options.recordPath().size());
		for(int depth : List.of(0, 129)) {
			assertThrows(IllegalArgumentException.class, () ->
				new XmlFormatOptions(1, depth, path, null));
		}
		assertThrows(IllegalArgumentException.class, () -> new XmlFormatOptions(0, 1, path, null));
	}
}
