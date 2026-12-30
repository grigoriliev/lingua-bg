package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonCodecTest {
	private final JsonCodec codec = new JsonCodec("json", 1, JsonFormatOptions.DEFAULT);

	@Test
	void preservesValues() throws Exception {
		for(String json : List.of(
			"{\"form\":\"ѝ\",\"sense\":null,\"labels\":[\"а\",\"а\"],\"active\":false}",
			"[9007199254740993,1.2300,1e+07,-0,\"001\",\"и\",\"ѝ\",\"ѝ\",\"кни́га\"]",
			"{\"ѝ\":\"\ufeff\",\"ѝ\":0,\"A\":true,\"a\":[]}",
			"1".repeat(512), "\"" + "1".repeat(1025) + "\""
		)) {
			assertEquals(json, codec.encode(codec.decode(json.getBytes(UTF_8))).toString(UTF_8));
		}
		var escaped = codec.decode("\"\\n\\\"\\\\\\ud83d\\ude00\"".getBytes(UTF_8));
		assertEquals(new JsonValue.StringValue("\n\"\\😀"), escaped);
		assertEquals(escaped, codec.decode(codec.encode(escaped).toByteArray()));
	}

	@Test
	void invalidRecords() {
		for(String json : List.of(
			"{\"nested\":{\"a\":1,\"\\u0061\":2}}", "NaN", "01", "1.", "+1", "[1,]",
			"{key:1}", "/*comment*/true", "\"\\q\"", "\"\t\"", "TRUE", "1e", "Infinity"
		)) {
			reject(json.getBytes(UTF_8), Reason.SYNTAX);
		}
		for(String json : List.of("\ufeff0", "\"\\ud800\"", "{\"\\udfff\":0}")) {
			reject(json.getBytes(UTF_8), Reason.ENCODING);
		}
		reject(new byte[] {'"', (byte) 0xff, '"'}, Reason.ENCODING);
		reject("9".repeat(513).getBytes(UTF_8), Reason.LIMIT);
		reject("9".repeat(4096).getBytes(UTF_8), Reason.LIMIT);
	}

	private void reject(byte[] bytes, Reason reason) {
		var error = assertThrows(RecordFormatException.class, () -> codec.decode(bytes));
		assertEquals(reason, error.reason());
		assertNull(error.getCause());
	}
}
