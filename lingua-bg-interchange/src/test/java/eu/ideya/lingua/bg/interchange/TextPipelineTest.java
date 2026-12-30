package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.TextFormats.CSV;
import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static eu.ideya.lingua.bg.interchange.TextFormats.TSV;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextPipelineTest {
	private final ResourceRegistry formats = TextFormats.registry();
	private final ByteArrayOutputStream output = new ByteArrayOutputStream() {
		@Override
		public void close() {
			fail("Closed output");
		}

		@Override
		public void flush() {
			fail("Flushed output");
		}
	};

	private static DelimitedRow row(String... values) {
		return new DelimitedRow(List.of(values));
	}

	@Test
	void equivalentBytesAcrossBothFactories() throws IOException {
		var configured = TextFormats.registry(new TextFormatOptions(true, 64, 4));
		for(var registry : List.of(formats, configured)) {
			check(
				registry,
				TEXT,
				List.of("", "и", "ѝ", "кни́га", "кни́га"),
				"\nи\nѝ\nкни́га\nкни́га\n"
			);
			var words = row("и", "ѝ", "кни́га", "");
			check(
				registry, TSV, List.of(row(""), words, words), "\nи\tѝ\tкни́га\t\nи\tѝ\tкни́га\t\n"
			);
			check(
				registry,
				CSV,
				List.of(row(""), words, words, row("а,б", "в\r\n\"г\"")),
				"\nи,ѝ,кни́га,\nи,ѝ,кни́га,\n\"а,б\",\"в\r\n\"\"г\"\"\"\n"
			);
		}
	}

	private <T> void check(
		ResourceRegistry registry, ResourceFormat<T> key, List<T> values, String expected
	) throws IOException {
		var writer = registry.streamingWriter(key).orElseThrow();
		var iterable = registry.writer(key).orElseThrow();
		assertSame(writer, iterable);
		output.reset();
		try(var empty = writer.open(output)) {
			empty.finish();
		}
		assertEquals(0, output.size());
		try(var session = writer.open(output)) {
			for(T value : values) {
				session.accept(value);
				assertEquals('\n', output.toByteArray()[output.size() - 1]);
			}
			assertArrayEquals(expected.getBytes(UTF_8), output.toByteArray());
			session.finish();
		}
		assertArrayEquals(expected.getBytes(UTF_8), output.toByteArray());
		output.reset();
		iterable.write(values, output);
		assertArrayEquals(expected.getBytes(UTF_8), output.toByteArray());
	}

	@Test
	void directTransfer() throws IOException {
		var input = new ByteArrayInputStream("книга\tа,б\nкнига\t\n".getBytes(UTF_8));
		var reader = formats.reader(TSV).orElseThrow();
		var writer = formats.streamingWriter(CSV).orElseThrow();
		RecordPipeline.run(emit -> reader.read(input, row -> {
			emit.accept(row);
			if(row.fields().getLast().equals("а,б")) {
				assertEquals("книга,\"а,б\"\n", output.toString(UTF_8));
			}
		}), writer, output);
		assertEquals("книга,\"а,б\"\nкнига,\n", output.toString(UTF_8));
	}

	private void diagnostic(RecordFormatException error, String id, Reason reason, long number) {
		assertEquals(id, error.formatId());
		assertEquals(reason, error.reason());
		assertEquals(number, error.recordNumber());
	}

	@Test
	void attemptedOutputPositionAfterFilteringAndExpansion() {
		var reader = formats.reader(CSV).orElseThrow();
		var writer = formats.streamingWriter(TSV).orElseThrow();
		var input = new ByteArrayInputStream("\nи,ѝ,а\tб\n".getBytes(UTF_8));
		RecordTransform<DelimitedRow, DelimitedRow> expand = (value, emit) -> {
			for(String field : value.fields()) {
				if(!field.isEmpty()) emit.accept(row(field));
			}
		};
		var error = assertThrows(RecordFormatException.class, () ->
			RecordPipeline.run(emit -> reader.read(input, emit), expand, writer, output)
		);
		diagnostic(error, "tsv", Reason.UNREPRESENTABLE, 3);
		assertEquals("и\nѝ\n", output.toString(UTF_8));
	}

	@Test
	void configuredLimitsAndFreshSessionNumbers() {
		var registry = TextFormats.registry(new TextFormatOptions(false, 5, 2));
		var writer = registry.streamingWriter(CSV).orElseThrow();
		for(var invalid : List.of(row("а,б"), row("a", "", ""))) {
			output.reset();
			var error = assertThrows(RecordFormatException.class, () ->
				RecordPipeline.run(emit -> {
					emit.accept(row("а", "б"));
					emit.accept(invalid);
				}, writer, output)
			);
			diagnostic(error, "csv", Reason.LIMIT, 2);
			var fresh = assertThrows(RecordFormatException.class, () ->
				RecordPipeline.run(emit -> emit.accept(invalid), writer, output)
			);
			diagnostic(fresh, "csv", Reason.LIMIT, 1);
			assertEquals("а,б\n", output.toString(UTF_8));
		}
	}

	@Test
	void malformedInputKeepsReaderPosition() {
		var input = new ByteArrayInputStream(new byte[] {'a', '\n', -1});
		var reader = formats.reader(TSV).orElseThrow();
		var writer = formats.streamingWriter(CSV).orElseThrow();
		var error = assertThrows(RecordFormatException.class, () ->
			RecordPipeline.run(emit -> reader.read(input, emit), writer, output)
		);
		diagnostic(error, "tsv", Reason.ENCODING, 2);
		assertEquals("a\n", output.toString(UTF_8));
	}

	@Test
	void partialStreamFailure() {
		var failure = new IOException();
		var broken = new FilterOutputStream(output) {
			@Override
			public void write(int b) throws IOException {
				if(b == 'c') throw failure;
				super.write(b);
			}
		};
		var writer = formats.streamingWriter(CSV).orElseThrow();
		var error = assertThrows(IOException.class, () ->
			RecordPipeline.run(emit -> {
				emit.accept(row("abc"));
				fail("Requested another row");
			}, writer, broken)
		);
		assertSame(failure, error);
		assertEquals("ab", output.toString(UTF_8));
	}
}
