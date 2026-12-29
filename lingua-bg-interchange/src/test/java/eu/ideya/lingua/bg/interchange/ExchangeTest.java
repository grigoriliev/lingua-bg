package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExchangeTest {
	private record Word(String spelling) {}

	// Synthetic UTF-8 lines. Each test spelling excludes the newline delimiter.
	private static final ResourceReader<Word> READER = (input, sink) -> {
		var line = new ByteArrayOutputStream();
		for(int b; (b = input.read()) != -1;) {
			if(b == '\n') {
				sink.accept(new Word(line.toString(UTF_8)));
				line.reset();
			} else {
				line.write(b);
			}
		}
	};

	private static final ResourceWriter<Word> WRITER = (records, output) -> {
		for(Word word : records) {
			output.write(word.spelling().getBytes(UTF_8));
			output.write('\n');
		}
	};

	@Test
	void deliversFirstRecordBeforeReadingSecond() throws Exception {
		var received = new ArrayList<Word>();
		var input = new ByteArrayInputStream("и\nѝ\n".getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("Reader closed input");
			}

			@Override
			public int read() {
				if(pos == "и\n".getBytes(UTF_8).length) {
					assertEquals(List.of(new Word("и")), received);
				}
				return super.read();
			}
		};

		READER.read(input, received::add);
		input.reset();
		assertEquals(0xD0, input.read());
		assertEquals(List.of(new Word("и"), new Word("ѝ")), received);
	}

	@Test
	void roundTripsSingleUseSequenceWithoutNormalization() throws Exception {
		var words = List.of(new Word("и"), new Word("ѝ"), new Word("кни́га"), new Word("кни́га"));
		var output = new ByteArrayOutputStream() {
			@Override
			public void close() {
				fail("Writer closed output");
			}
		};
		var sequence = words.stream().peek(word -> {
			if(word.spelling().equals("ѝ")) {
				assertEquals("и\n", output.toString(UTF_8));
			}
		});
		WRITER.write(sequence::iterator, output);
		assertEquals("и\nѝ\nкни́га\nкни́га\n", output.toString(UTF_8));

		var received = new ArrayList<Word>();
		READER.read(new ByteArrayInputStream(output.toByteArray()), received::add);
		assertEquals(words, received);
		output.write(0);
	}

	@Test
	void stopsAtInputFailure() throws Exception {
		var failure = new IOException();
		var received = new ArrayList<Word>();
		var input = new FilterInputStream(new ByteArrayInputStream("a\nb\n".getBytes(UTF_8))) {
			private int reads;

			@Override
			public int read() throws IOException {
				if(++reads == 3) throw failure;
				return super.read();
			}

			@Override
			public void close() {
				fail("Reader closed input");
			}
		};

		var thrown = assertThrows(IOException.class, () -> READER.read(input, received::add));
		assertSame(failure, thrown);
		assertEquals(List.of(new Word("a")), received);
		assertEquals('b', input.read());
	}

	@Test
	void stopsAtCallbackFailure() throws Exception {
		var failure = new IOException();
		var received = new ArrayList<Word>();
		var input = new ByteArrayInputStream("a\nb\n".getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("Reader closed input");
			}
		};
		RecordConsumer<Word> sink = word -> {
			received.add(word);
			throw failure;
		};

		assertSame(failure, assertThrows(IOException.class, () -> READER.read(input, sink)));
		assertEquals(List.of(new Word("a")), received);
		assertEquals('b', input.read());
	}

	@Test
	void stopsRequestingRecordsAtOutputFailure() throws Exception {
		var failure = new IOException();
		var bytes = new ByteArrayOutputStream();
		var output = new FilterOutputStream(bytes) {
			@Override
			public void write(int b) throws IOException {
				if(b == 'b') throw failure;
				super.write(b);
			}

			@Override
			public void close() {
				fail("Writer closed output");
			}
		};
		var requested = new ArrayList<Word>();
		var words = List.of(new Word("a"), new Word("b"), new Word("c"));
		var sequence = words.stream().peek(requested::add);

		var thrown = assertThrows(
			IOException.class, () -> WRITER.write(sequence::iterator, output)
		);
		assertSame(failure, thrown);
		assertEquals(words.subList(0, 2), requested);
		assertEquals("a\n", bytes.toString(UTF_8));
		output.write('!');
		assertEquals("a\n!", bytes.toString(UTF_8));
	}
}
