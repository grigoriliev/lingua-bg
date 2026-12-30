package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.JsonFormatOptions.DEFAULT;
import static eu.ideya.lingua.bg.interchange.JsonFraming.ARRAY;
import static eu.ideya.lingua.bg.interchange.JsonFraming.DOCUMENT;
import static eu.ideya.lingua.bg.interchange.JsonFraming.LINES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NullValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonReaderTest {
	private final List<JsonValue> values = new ArrayList<>();
	private JsonFormatOptions options = DEFAULT;

	private void read(JsonFraming mode, String input) throws IOException {
		values.clear();
		new JsonRecordReader(mode, options, values::add)
			.read(new ByteArrayInputStream(input.getBytes(UTF_8)));
	}

	private void reject(JsonFraming mode, String input, long number, Reason reason) {
		var e = assertThrows(RecordFormatException.class, () -> read(mode, input));
		assertEquals(mode.id, e.formatId());
		assertEquals(number, e.recordNumber());
		assertEquals(reason, e.reason());
		assertEquals(mode.id + " record " + number + ": " + reason, e.getMessage());
		assertEquals(number - 1, values.size());
	}

	@Test
	void document() throws IOException {
		read(DOCUMENT, " \r\n -0\t");
		assertEquals(List.of(new NumberValue("-0")), values);
		read(DOCUMENT, "[1,\n[2,3],null]");
		assertEquals(1, values.size());
		assertEquals(3, ((ArrayValue) values.getFirst()).elements().size());
		for(String bad : List.of("", " \r\n", "[] 2", "1 private", "[1", "{\"k\":")) {
			reject(DOCUMENT, bad, 1, Reason.SYNTAX);
		}
	}

	@Test
	void lines() throws IOException {
		read(LINES, "");
		assertEquals(List.of(), values);
		for(String end : List.of("", "\n", "\r\n")) {
			read(LINES, "\"\\n\"\r\nnull\n[]" + end);
			assertEquals(
				List.of(new StringValue("\n"), NullValue.INSTANCE, new ArrayValue(List.of())),
				values
			);
		}
		for(String bad : List.of("\n", " \t\n0", "0\r", "1\r2", "1 2")) {
			reject(LINES, "1\n" + bad, 2, Reason.SYNTAX);
		}
		reject(LINES, "1".repeat(512) + "\n" + "2".repeat(513), 2, Reason.LIMIT);
		assertEquals(new NumberValue("1".repeat(512)), values.getFirst());
	}

	@Test
	void noReadAhead() throws IOException {
		String first = "[{\"word\":\"и\"},";
		var guarded = new ByteArrayInputStream((first + "0]").getBytes(UTF_8)) {
			@Override
			public int read() {
				if(available() == 2 && values.isEmpty()) fail("Waiting for callback");
				return super.read();
			}

			@Override
			public void close() {
				fail("Borrowed stream");
			}
		};
		new JsonRecordReader(ARRAY, DEFAULT, values::add).read(guarded);
		assertEquals(2, values.size());

		var endless = new InputStream() {
			int count;

			@Override
			public int read() {
				if(++count > 5) fail("Read past first excess byte");
				return '0';
			}
		};
		var limits = new JsonFormatOptions(DEFAULT.mode(), 4, 1);
		var reader = new JsonRecordReader(LINES, limits, values::add);
		var error = assertThrows(RecordFormatException.class, () -> reader.read(endless));
		assertEquals(Reason.LIMIT, error.reason());
	}

	@Test
	void elements() throws IOException {
		read(ARRAY, " \t[ \n ] ");
		assertEquals(List.of(), values);
		read(ARRAY, "[1,[2,3],null]");
		assertEquals(3, values.size());
		assertEquals(NullValue.INSTANCE, values.getLast());
		read(ARRAY, "[\"],\\\"\\\\\",{\"a\":[1,2]}]");
		assertEquals(2, values.size());
		assertEquals(new StringValue("],\"\\"), values.getFirst());
		for(String bad : List.of("", "{}", "0", "[", "[,1]", "[ ]x", "[1", "[\"abc]")) {
			reject(ARRAY, bad, 1, Reason.SYNTAX);
		}
		for(String bad : List.of("[0,]", "[0,,2]", "[0, ", "[0] private", "[0, [1]")) {
			reject(ARRAY, bad, 2, Reason.SYNTAX);
		}
	}

	@Test
	void bounds() throws IOException {
		options = new JsonFormatOptions(DEFAULT.mode(), 4, 1);
		for(var mode : JsonFraming.values()) {
			for(String token : List.of("\"и\"", "[0]", " 0  ", "null", "\"ии\"", "[[]]", " 0   ")) {
				String input = switch(mode) {
					case DOCUMENT -> token;
					case LINES -> token + "\r\n";
					case ARRAY -> "\n   [" + token + "]    ";
				};
				if(token.getBytes(UTF_8).length > 4 || token.equals("[[]]")) {
					reject(mode, input, 1, Reason.LIMIT);
				} else {
					read(mode, input);
					assertEquals(1, values.size());
				}
			}
		}
		options = new JsonFormatOptions(DEFAULT.mode(), 1024, 256);
		String deep = "[".repeat(256) + "]".repeat(256);
		read(DOCUMENT, deep);
		var codec = new JsonCodec("json", 1, options);
		assertEquals(deep, codec.encode(values.getFirst()).toString(UTF_8));
		reject(DOCUMENT, "[" + deep + "]", 1, Reason.LIMIT);
	}

	@Test
	void originalFailures() {
		var failure = new IOException();
		var input = new InputStream() {
			@Override
			public int read() throws IOException {
				throw failure;
			}

			@Override
			public void close() {
				fail();
			}
		};
		for(var mode : JsonFraming.values()) {
			var reader = new JsonRecordReader(mode, DEFAULT, value -> { throw failure; });
			assertSame(failure, assertThrows(IOException.class, () -> reader.read(input)));
			var valid = new ByteArrayInputStream("[0]".getBytes(UTF_8));
			assertSame(failure, assertThrows(IOException.class, () -> reader.read(valid)));
		}
	}
}
