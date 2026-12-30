package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResourceProfileTest {
	static final String LINES = """
		{"schemaVersion":1,"id":"lines","version":"1","resource":{"id":"demo"},\
		"input":{"format":"text"},"fields":[{"target":"form","line":true}]}""";

	static ResourceProfile load(String text) throws IOException {
		return ResourceProfile.load(new ByteArrayInputStream(text.getBytes(UTF_8)));
	}

	static String example() throws IOException {
		return Files.readString(Path.of("README.md")).split("## Resource profiles")[1]
			.split("```json")[1].split("```")[0];
	}

	private ProfileException reject(String text) {
		var error = assertThrows(ProfileException.class, () -> load(text), text);
		assertFalse(error.getMessage().contains("private"));
		return error;
	}

	@Test
	void document() throws IOException {
		var input = new ByteArrayInputStream(LINES.getBytes(UTF_8)) {
			@Override public void close() { fail(); }
		};
		var profile = ResourceProfile.load(input);
		assertThrows(UnsupportedOperationException.class, profile.fields::clear);
		var failure = new IOException();
		var broken = new InputStream() {
			@Override public int read() throws IOException { throw failure; }
		};
		assertSame(failure, assertThrows(IOException.class, () -> ResourceProfile.load(broken)));
		var invalid = new ByteArrayInputStream(new byte[] {(byte) 0xff});
		assertThrows(ProfileException.class, () -> ResourceProfile.load(invalid));
		reject("\ufeff" + LINES);
		reject(LINES + "{}");
		reject(LINES.replace("\"lines\"", "\"lines\",\"\\u0069d\":\"private\""));
		for(String version : List.of("2", "1.0", "1e0", "null", "\"1\"")) {
			reject(LINES.replace(":1,", ":" + version + ","));
		}
	}

	@Test
	void boundaries() throws IOException {
		String full = LINES + " ".repeat((1 << 20) - LINES.length());
		load(full);
		var input = new ByteArrayInputStream((full + "  ").getBytes(UTF_8));
		assertThrows(ProfileException.class, () -> ResourceProfile.load(input));
		assertEquals(1, input.available());
		// At depth 32 the JSON is valid but an array root fails schema validation.
		assertEquals("Invalid profile settings", reject("[".repeat(32) + "]".repeat(32))
			.getMessage());
		assertEquals("Invalid profile JSON: LIMIT", reject("[".repeat(33) + "]".repeat(33))
			.getMessage());
	}

	@Test
	void documentedDefaults() throws IOException {
		var profile = load(example());
		assertEquals("tsv", profile.format);
		assertEquals(true, profile.header);
		assertEquals(TextFormatOptions.DEFAULT, profile.text);
		assertEquals(JsonFormatOptions.DEFAULT, profile.json);
		assertEquals(new ContainerOptions(
			ContainerOptions.Mode.AUTO, 8, 100000, 8589934592L, List.of("data/words.tsv")
		), profile.container);
		assertEquals("demo-bg", profile.declared.transformId());
		assertEquals("v1", profile.declared.release());
		assertEquals(2, profile.fields.size());
	}

	@Test
	void closedSchema() throws IOException {
		for(var extra : List.of(
			"path", "url", "output", "report", "records", "script", "import", "plugin"
		)) reject("{\"" + extra + "\":\"private\"," + LINES.substring(1));
		for(var value : List.of("\"\"", "\"a/private\"", "\"." + "a".repeat(128) + "\"",
			"null", "3", "\"" + "a".repeat(129) + "\"")) {
			reject(LINES.replace("\"lines\"", value));
		}
		load(LINES.replace("lines", "a".repeat(128)));
		reject(LINES.replace("\"version\":\"1\",", ""));
		reject(LINES.replace("\"id\":\"demo\"", "\"x\":true"));
		reject(LINES.replace("\"demo\"", "\"demo\",\"rightsRef\":null"));
		reject(LINES.replace("text", "TEXT"));
		reject(LINES.replace("text", "csv"));
		reject(LINES.replace("true", "false"));
		reject(LINES.replace("\"line\":true", "\"line\":true,\"index\":1"));
		reject(LINES.replace("\"form\"", "\" \""));
		reject(example().replace("\"tag\"", "\"form\""));
		reject(example().replace("\"word\"", "\"\""));
		reject(example().replace("true", "false"));
		reject(example().replace("\"data/words.tsv\"", "\"\""));
		reject(example().replace("\"members\"", "\"plugin\""));
		for(var option : List.of(
			"\"header\":false", "\"maxFields\":2", "\"mode\":\"DOCUMENT\"",
			"\"stripInitialBom\":null", "\"maxDepth\":1", "\"maxRecordBytes\":8388609"
		)) reject(LINES.replace("\"text\"", "\"text\"," + option));
	}

	@Test
	void integerRangesAndModes() throws IOException {
		String csv = LINES.replace("\"text\"", "\"csv\",\"maxFields\":2")
			.replace("\"line\":true", "\"index\":2");
		assertEquals(2, load(csv).text.maxFields());
		for(String n : List.of("0", "-1", "3", "2.0", "1e0", "9".repeat(24))) {
			reject(csv.replace("\"index\":2", "\"index\":" + n));
		}
		var json = LINES.replace("text", "json").replace("\"line\":true", "\"path\":[0]");
		load(json.replace("[0]", "[\"\",2147483647]"));
		for(String n : List.of("-1", "2147483648", "true", "null", "1.0")) {
			reject(json.replace("[0]", "[" + n + "]"));
		}
		var mode = json.replace("\"json\"", "\"json\",\"mode\":\"ARRAY_ELEMENTS\"");
		assertEquals(JsonFormatOptions.Mode.ARRAY_ELEMENTS, load(mode).json.mode());
		reject(mode.replace("json", "jsonl"));
		reject(mode.replace("ARRAY_ELEMENTS", "private"));
		load(json.replace("json", "jsonl"));
		for(var option : List.of(
			"\"maxBytes\":8589934593", "\"maxDepth\":9", "\"maxEntries\":0", "\"outer\":\"zip\""
		)) reject("{\"container\":{" + option + "}," + LINES.substring(1));
	}
}
