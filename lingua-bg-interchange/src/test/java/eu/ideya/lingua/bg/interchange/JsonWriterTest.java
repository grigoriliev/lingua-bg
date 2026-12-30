package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.JsonFormatOptions.DEFAULT;
import static eu.ideya.lingua.bg.interchange.JsonFraming.ARRAY;
import static eu.ideya.lingua.bg.interchange.JsonFraming.DOCUMENT;
import static eu.ideya.lingua.bg.interchange.JsonFraming.LINES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NullValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonWriterTest {
	private final ByteArrayOutputStream output = new ByteArrayOutputStream() {
		@Override
		public void flush() {
			fail();
		}

		@Override
		public void close() {
			fail();
		}
	};

	@Test
	void documentCardinality() throws IOException {
		try(var session = new JsonRecordWriter(DOCUMENT, DEFAULT, output)) {
			var e = assertThrows(RecordFormatException.class, session::finish);
			assertEquals(Reason.UNREPRESENTABLE, e.reason());
			assertEquals(1, e.recordNumber());
		}
		try(var session = new JsonRecordWriter(DOCUMENT, DEFAULT, output)) {
			session.accept(NullValue.INSTANCE);
			var e = assertThrows(
				RecordFormatException.class, () -> session.accept(NullValue.INSTANCE)
			);
			assertEquals(Reason.UNREPRESENTABLE, e.reason());
			assertEquals(2, e.recordNumber());
			assertThrows(IllegalStateException.class, session::finish);
		}
		assertEquals(0, output.size());
	}

	@Test
	void successfulSessionsAndIterables() throws IOException {
		JsonValue word = new StringValue("ѝ\n");
		var list = List.of(word, NullValue.INSTANCE, word);
		String array = "[\"ѝ\\n\",null,\"ѝ\\n\"]";
		check(DOCUMENT, List.of(new ArrayValue(list)), "", array);
		check(ARRAY, list, array.substring(0, array.length() - 1), array);
		check(ARRAY, List.of(), "", "[]");
		String lines = "\"ѝ\\n\"\nnull\n\"ѝ\\n\"\n";
		check(LINES, list, lines, lines);
		check(LINES, List.of(), "", "");
	}

	private void check(
		JsonFraming mode, List<JsonValue> values, String prefix, String expected
	) throws IOException {
		StreamingResourceWriter<JsonValue> writer = out -> new JsonRecordWriter(mode, DEFAULT, out);
		output.reset();
		try(var session = writer.open(output)) {
			for(var value : values) session.accept(value);
			assertEquals(prefix, output.toString(UTF_8));
			session.finish();
		}
		assertArrayEquals(expected.getBytes(UTF_8), output.toByteArray());
		output.reset();
		writer.write(values, output);
		assertArrayEquals(expected.getBytes(UTF_8), output.toByteArray());
	}

	@Test
	void validationBeforeSeparatorAndAbandonment() throws IOException {
		var options = new JsonFormatOptions(DEFAULT.mode(), 4, 1);
		var nested = new ArrayValue(List.of(new ArrayValue(List.of())));
		for(var mode : JsonFraming.values()) {
			for(JsonValue bad : List.of(new StringValue("\n\n"), nested)) {
				output.reset();
				try(var session = new JsonRecordWriter(mode, options, output)) {
					if(mode != DOCUMENT) session.accept(new StringValue("и"));
					var e = assertThrows(RecordFormatException.class, () -> session.accept(bad));
					assertEquals(Reason.LIMIT, e.reason());
					assertEquals(mode.id, e.formatId());
					assertEquals(mode == DOCUMENT ? 1 : 2, e.recordNumber());
				}
				String expected = switch(mode) {
					case ARRAY -> "[\"и\"";
					case LINES -> "\"и\"\n";
					case DOCUMENT -> "";
				};
				assertEquals(expected, output.toString(UTF_8));
			}
		}
	}

	@Test
	void finishAndAcceptanceFailures() throws IOException {
		var failure = new IOException();
		var broken = new OutputStream() {
			@Override
			public void write(int b) throws IOException {
				if(b == ']' || b == '\n') throw failure;
				output.write(b);
			}

			@Override
			public void close() {
				fail();
			}
		};
		try(var array = new JsonRecordWriter(ARRAY, DEFAULT, broken)) {
			array.accept(NullValue.INSTANCE);
			assertSame(failure, assertThrows(IOException.class, array::finish));
		}
		assertEquals("[null", output.toString(UTF_8));
		try(var lines = new JsonRecordWriter(LINES, DEFAULT, broken)) {
			var e = assertThrows(IOException.class, () -> lines.accept(NullValue.INSTANCE));
			assertSame(failure, e);
		}
	}
}
