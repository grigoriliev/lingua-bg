package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextCodecTest {
	static final ResourceRegistry DEFAULT = TextFormats.registry();
	static final ResourceRegistry STRIP = TextFormats.registry(new TextFormatOptions(true, 64, 4));
	static final List<String> WORDS = List.of("и", "ѝ", "и\u0300", "кни́га", "кни́га", " 001 ");

	static <T> List<T> read(
		ResourceRegistry registry, ResourceFormat<T> key, String input
	) throws IOException {
		var rows = new ArrayList<T>();
		var bytes = new ByteArrayInputStream(input.getBytes(UTF_8)) {
			@Override
			public int read(byte[] b, int off, int len) {
				return super.read(b, off, Math.min(len, 1));
			}

			@Override
			public void close() {
				fail("Closed input");
			}
		};
		registry.reader(key).orElseThrow().read(bytes, rows::add);
		return rows;
	}

	static <T> String write(
		ResourceRegistry registry, ResourceFormat<T> key, Iterable<T> rows
	) throws IOException {
		var bytes = new ByteArrayOutputStream() {
			@Override
			public void flush() {
				fail("Flushed output");
			}

			@Override
			public void close() {
				fail("Closed output");
			}
		};
		registry.writer(key).orElseThrow().write(rows, bytes);
		return bytes.toString(UTF_8);
	}

	@Test
	void strictUtf8() throws Exception {
		assertEquals(WORDS, read(DEFAULT, TEXT, write(DEFAULT, TEXT, WORDS)));
		var large = "a".repeat(8191) + "📚";
		assertEquals(large + "\n", write(DEFAULT, TEXT, List.of(large)));
		for(byte[] bad : List.of(new byte[] {-1}, new byte[] {-17}, new byte[] {-17, -69})) {
			var reader = STRIP.reader(TEXT).orElseThrow();
			var input = new ByteArrayInputStream(bad);
			var error = assertThrows(
				RecordFormatException.class, () -> reader.read(input, value -> fail())
			);
			assertEquals(Reason.ENCODING, error.reason());
		}
		for(String bad : List.of("\ud800", "\udfff")) {
			var error = assertThrows(
				RecordFormatException.class,
				() -> write(DEFAULT, TEXT, List.of("ok", "secret" + bad))
			);
			assertEquals("text record 2: ENCODING", error.getMessage());
		}
	}

	@Test
	void markerOnlyAtStartOfPayload() throws Exception {
		String marker = "\uFEFF";
		String input = marker + marker + "а";
		assertEquals(List.of(input), read(DEFAULT, TEXT, input));
		assertEquals(List.of(marker + "а"), read(STRIP, TEXT, input));
		assertEquals(List.of(), read(STRIP, TEXT, marker));
		assertEquals(List.of("a", marker), read(STRIP, TEXT, "a\n" + marker));
		assertEquals(List.of("\uFEFE"), read(STRIP, TEXT, "\uFEFE"));
		assertEquals(input + "\n", write(STRIP, TEXT, List.of(input)));
	}

	@Test
	void literalLinesAndEndings() throws Exception {
		assertEquals(List.of(), read(DEFAULT, TEXT, ""));
		assertEquals(List.of(""), read(DEFAULT, TEXT, "\n"));
		assertEquals(List.of("", ""), read(DEFAULT, TEXT, "\r\n\r\n"));
		var literal = read(DEFAULT, TEXT, "# бележка\n\t\"дума\", \n");
		assertEquals(List.of("# бележка", "\t\"дума\", "), literal);
		var lines = read(DEFAULT, TEXT, "а\r\nб\rв\nг");
		assertEquals(List.of("а", "б", "в", "г"), lines);
		var once = lines.stream();
		assertEquals("а\nб\nв\nг\n", write(DEFAULT, TEXT, once::iterator));
		for(String bad : List.of("a\nb", "a\rb")) {
			var error = assertThrows(
				RecordFormatException.class, () -> write(DEFAULT, TEXT, List.of(bad))
			);
			assertEquals(Reason.UNREPRESENTABLE, error.reason());
		}
	}

	@Test
	void deliveryPrecedesMoreInputAndReadFailure() {
		var values = new ArrayList<String>();
		var failure = new IOException();
		var input = new InputStream() {
			private int index;

			@Override
			public int read() throws IOException {
				if(index == 1) assertEquals(List.of(""), values);
				if(index == 3) throw failure;
				return "\nb\r".charAt(index++);
			}

			@Override
			public void close() {
				fail("Closed input");
			}
		};
		var reader = STRIP.reader(TEXT).orElseThrow();
		assertSame(failure, assertThrows(IOException.class, () -> reader.read(input, values::add)));
		assertEquals(List.of("", "b"), values);
	}

	@Test
	void callbackFailureStopsDelivery() {
		var failure = new IOException();
		var received = new ArrayList<String>();
		var input = new ByteArrayInputStream("a\nb\n".getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("Closed input");
			}
		};
		var reader = DEFAULT.reader(TEXT).orElseThrow();
		RecordConsumer<String> sink = value -> {
			received.add(value);
			throw failure;
		};
		assertSame(failure, assertThrows(IOException.class, () -> reader.read(input, sink)));
		assertEquals(List.of("a"), received);
	}
}
