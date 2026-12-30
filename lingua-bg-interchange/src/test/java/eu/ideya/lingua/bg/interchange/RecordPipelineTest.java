package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.RecordSessionTest.Trailer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecordPipelineTest {
	private final ByteArrayOutputStream output = new ByteArrayOutputStream() {
		@Override
		public void flush() {
			fail("Flushed output");
		}

		@Override
		public void close() {
			fail("Closed output");
		}
	};
	private final List<Trailer> sessions = new ArrayList<>();
	private final StreamingResourceWriter<String> writer = out -> {
		var session = new Trailer(out);
		sessions.add(session);
		return session;
	};

	@Test
	void oneSessionPerOperationIncludingEmptyProduction() throws IOException {
		var input = new ByteArrayInputStream("и\nѝ\n".getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("Closed input");
			}
		};
		var reader = TextFormats.registry().reader(TextFormats.TEXT).orElseThrow();
		RecordPipeline.run(emit -> {
			reader.read(input, emit);
			assertEquals("иѝ", output.toString(UTF_8));
		}, writer, output);
		RecordPipeline.run(emit -> {}, writer, output);
		var registry = ResourceRegistry.builder().registerWriter(TextFormats.TEXT, writer).build();
		var words = List.of("а", "б", "б").stream();
		registry.writer(TextFormats.TEXT).orElseThrow().write(words::iterator, output);
		assertEquals(3, sessions.size());
		for(var session : sessions) {
			assertEquals(1, session.finishes);
			assertEquals(1, session.releases);
		}
		input.reset();
		assertEquals(0xD0, input.read());
		output.write('.');
		assertEquals("иѝ!!абб!.", output.toString(UTF_8));
	}

	@Test
	void iteratorFailureAbandonsSession() {
		var failure = new IllegalStateException();
		var words = List.of("а", "б").stream().peek(word -> {
			if(word.equals("б")) throw failure;
		});
		var thrown = assertThrows(
			IllegalStateException.class, () -> writer.write(words::iterator, output)
		);
		assertSame(failure, thrown);
		assertEquals("а", output.toString(UTF_8));
		assertEquals(1, sessions.size());
		assertEquals(0, sessions.getFirst().finishes);
		assertEquals(1, sessions.getFirst().releases);
	}

	@Test
	void openingFailureLeavesSourceUntouched() {
		var failure = new IOException();
		StreamingResourceWriter<String> broken = out -> { throw failure; };
		var thrown = assertThrows(IOException.class, () ->
			RecordPipeline.run(emit -> fail("Invoked source"), broken, output)
		);
		assertSame(failure, thrown);
	}

	@Test
	void sourceFailurePreservesSuppressionOrder() {
		var session = new Trailer(output);
		var failure = new IllegalArgumentException();
		var inputCleanup = new IOException();
		session.releaseFailure = new IOException();
		RecordProducer<String> source = emit -> {
			emit.accept("а");
			failure.addSuppressed(inputCleanup);
			throw failure;
		};
		var thrown = assertThrows(IllegalArgumentException.class, () ->
			RecordPipeline.run(source, out -> session, output)
		);
		assertSame(failure, thrown);
		assertEquals(
			List.of(inputCleanup, session.releaseFailure), List.of(thrown.getSuppressed())
		);
		assertEquals("а", output.toString(UTF_8));
		assertEquals(0, session.finishes);
		assertEquals(1, session.releases);
	}

	@Test
	void writeFailureStopsSource() {
		var session = new Trailer(output);
		session.writeFailure = new IOException();
		session.releaseFailure = new IOException();
		RecordProducer<String> source = emit -> {
			emit.accept("а");
			fail("Continued after failed acceptance");
		};
		var thrown = assertThrows(IOException.class, () ->
			RecordPipeline.run(source, out -> session, output)
		);
		assertSame(session.writeFailure, thrown);
		assertEquals(List.of(session.releaseFailure), List.of(thrown.getSuppressed()));
		assertEquals(0, session.finishes);
		assertEquals(1, session.releases);
	}

	@Test
	void finishFailurePrecedesCleanupFailure() {
		var session = new Trailer(output);
		session.finishFailure = new IOException();
		session.releaseFailure = new IOException();
		var thrown = assertThrows(IOException.class, () ->
			RecordPipeline.run(emit -> {}, out -> session, output)
		);
		assertSame(session.finishFailure, thrown);
		assertEquals(List.of(session.releaseFailure), List.of(thrown.getSuppressed()));
		assertEquals(1, session.finishes);
		assertEquals(1, session.releases);
		assertEquals(0, output.size());
	}

	@Test
	void cleanupFailureAfterFinishPropagates() {
		var session = new Trailer(output);
		session.releaseFailure = new IOException();
		var thrown = assertThrows(IOException.class, () ->
			RecordPipeline.run(emit -> {}, out -> session, output)
		);
		assertSame(session.releaseFailure, thrown);
		assertEquals("!", output.toString(UTF_8));
		assertEquals(1, session.releases);
	}

	@Test
	void filterAndExpandWithoutNormalizing() throws IOException {
		RecordProducer<DelimitedRow> rows = emit -> {
			emit.accept(new DelimitedRow(List.of("и", "ѝ")));
			emit.accept(new DelimitedRow(List.of("")));
			emit.accept(new DelimitedRow(List.of("кни́га", "кни́га")));
		};
		RecordTransform<DelimitedRow, String> fields = (row, emit) -> {
			for(String field : row.fields()) emit.accept(field);
		};
		RecordTransform<String, String> nonempty = (field, emit) -> {
			if(!field.isEmpty()) emit.accept(field);
		};
		RecordTransform<String, String> wrap = (field, emit) -> emit.accept("[" + field + "]");
		RecordPipeline.run(rows, fields.andThen(nonempty).andThen(wrap), writer, output);
		assertEquals("[и][ѝ][кни́га][кни́га]!", output.toString(UTF_8));
	}

	@Test
	void secondEmissionFailureStopsExpansionAndInput() {
		var session = new Trailer(output);
		var failure = new IOException();
		RecordProducer<Integer> source = emit -> {
			emit.accept(1);
			fail("Requested another input");
		};
		RecordTransform<Integer, String> expand = (number, emit) -> {
			emit.accept("а");
			assertEquals("а", output.toString(UTF_8));
			session.writeFailure = failure;
			emit.accept("б");
			fail("Reached third emission");
		};
		RecordTransform<String, String> pass = (value, emit) -> emit.accept(value);
		var thrown = assertThrows(IOException.class, () ->
			RecordPipeline.run(source, expand.andThen(pass), out -> session, output)
		);
		assertSame(failure, thrown);
		assertEquals(0, session.finishes);
		assertEquals(1, session.releases);
	}

	@Test
	void transformFailureAbandonsSession() {
		var session = new Trailer(output);
		session.releaseFailure = new IOException();
		var failure = new IOException();
		RecordTransform<Integer, String> broken = (value, emit) -> { throw failure; };
		var thrown = assertThrows(IOException.class, () ->
			RecordPipeline.run(emit -> emit.accept(1), broken, out -> session, output)
		);
		assertSame(failure, thrown);
		assertEquals(List.of(session.releaseFailure), List.of(thrown.getSuppressed()));
		assertEquals(0, session.finishes);
		assertEquals(1, session.releases);
	}

	@Test
	void readerWaitsForDeliveryOnCallingThread() throws IOException {
		var caller = Thread.currentThread();
		ResourceReader<String> reader = (input, emit) -> {
			assertSame(caller, Thread.currentThread());
			emit.accept("ѝ");
			assertEquals("ѝ", output.toString(UTF_8));
			emit.accept("ѝ");
		};
		StreamingResourceWriter<String> checked = out -> new Trailer(out) {
			@Override
			protected void writeRecord(String record) throws IOException {
				assertSame(caller, Thread.currentThread());
				super.writeRecord(record);
			}
		};
		var input = new ByteArrayInputStream(new byte[0]);
		RecordPipeline.run(emit -> reader.read(input, emit), checked, output);
		assertEquals("ѝѝ!", output.toString(UTF_8));
	}
}
