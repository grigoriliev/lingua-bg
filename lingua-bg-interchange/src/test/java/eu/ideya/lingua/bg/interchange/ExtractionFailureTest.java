package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.JsonFormats.JSON;
import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExtractionFailureTest extends ExtractionFixture {
	private final IOException problem = new IOException("privateMessage");

	private JsonObject failure(String stage, String reason) {
		var terminal = events().getLast();
		assertEquals("failure", terminal.get("event").getAsString());
		assertEquals(stage, terminal.get("stage").getAsString());
		assertEquals(reason, terminal.get("reason").getAsString());
		return terminal;
	}

	@Test
	void malformedSecondPayloadAbandonsBufferedDocument() throws IOException {
		var source = file(ArchiveTest.tar(
			new Item("one",
			"и".getBytes(UTF_8)), new Item("two", new byte[] {-1}), new Item("three")
		));
		var request = records(source, TEXT, JSON);
		assertThrows(RecordFormatException.class, () -> Extraction.run(request, (v, out) ->
			out.accept(new JsonValue.StringValue(v)), data, report));
		assertEquals(0, data.size());
		var terminal = failure("READ", "ENCODING");
		var position = terminal.getAsJsonObject("position");
		assertEquals(2, position.get("payload").getAsInt());
		assertEquals(1, position.get("input").getAsInt());
		assertTrue(position.get("outputCount").isJsonNull());
		assertEquals(1, terminal.getAsJsonObject("totals").get("accepted").getAsInt());
		assertEquals(1, terminal.getAsJsonObject("totals").get("decoded").getAsInt());
	}

	@Test
	void rejectedExpansionKeepsPartialRange() throws IOException {
		var request = records(file("и\nѝ"), TEXT, TEXT);
		assertThrows(RecordFormatException.class, () -> Extraction.run(request, (v, out) -> {
			out.accept(v);
			out.accept("\n");
		}, data, report));
		var terminal = failure("WRITE", "UNREPRESENTABLE");
		var position = terminal.getAsJsonObject("position");
		assertEquals(2, position.get("attemptedOutput").getAsInt());
		assertEquals(1, position.get("outputCount").getAsInt());
		assertEquals(0, terminal.getAsJsonObject("totals").get("completed").getAsInt());
		assertEquals("и\n", data.text());
	}

	@Test
	void partialDataWrite() throws IOException {
		var request = records(file("abc"), TEXT, TEXT);
		var broken = new OutputStream() {
			@Override
			public void write(int value) throws IOException {
				data.write(value);
				throw problem;
			}
		};
		assertSame(problem, assertThrows(IOException.class, () ->
			Extraction.run(request, (v, out) -> out.accept(v), broken, report)
		));
		assertEquals("a", data.text());
		var terminal = failure("WRITE", "IO");
		assertEquals(0, terminal.getAsJsonObject("totals").get("accepted").getAsInt());
	}

	@Test
	void lateTraversalFailureHasNoActiveInput() throws IOException {
		var source = file(ArchiveTest.tar(
			new Item("words", "a".getBytes(UTF_8)), new Item("skip", new byte[1024])
		));
		var options = new ContainerOptions(
			ContainerOptions.Mode.AUTO, 2, 4, 1024, List.of("words")
		);
		var request = new ExtractionRequest<>(
			source, options, new Codec<>(TEXT), ARRAY, COPY, Mode.RECORDS
		);
		assertThrows(IOException.class, () -> Extraction.run(request, (v, out) ->
			out.accept(new JsonValue.StringValue(v)), data, report));
		assertEquals("[\"a\"", data.text());
		var position = failure("TRAVERSAL", "IO").getAsJsonObject("position");
		position.asMap().values().forEach(value -> assertTrue(value.isJsonNull()));
	}

	@Test
	void finishAndCleanupRespectPrimaryFailure() throws IOException {
		var request = records(file("a"), TEXT, TEXT);
		var reader = BuiltInFormats.registry().reader(TEXT).orElseThrow();
		for(boolean finishFails : List.of(true, false)) {
			report.reset();
			var cleanup = new IOException();
			StreamingResourceWriter<String> writer = output -> new RecordSession<>() {
				@Override
				protected void writeRecord(String v) {}

				@Override
				protected void finishEncoding() throws IOException {
					if(finishFails) throw problem;
				}

				@Override
				protected void release() throws IOException {
					throw cleanup;
				}
			};
			var run = new ExtractionRun<>(request, reader, () -> (v, out) -> out.accept(v), writer);
			var thrown = assertThrows(IOException.class, () ->
				run.execute(data, report, UUID.randomUUID(), Clock.systemUTC())
			);
			assertSame(finishFails ? problem : cleanup, thrown);
			if(finishFails) assertSame(cleanup, thrown.getSuppressed()[0]);
			var terminal = failure(finishFails ? "FINISH" : "CLEANUP", "IO");
			assertTrue(terminal.getAsJsonObject("position").get("input").isJsonNull());
		}
	}

	private class Broken extends OutputStream {
		private final int stop;
		private int lines;
		private int failures;

		Broken(int stop) {
			this.stop = stop;
		}

		@Override
		public void write(int value) throws IOException {
			if(lines == stop) {
				failures++;
				throw problem;
			}
			if(value == '\n') lines++;
		}
	}

	@Test
	void noReportRetryOrFurtherInput() throws IOException {
		var request = new ExtractionRequest<>(
			file("a\nb"), ContainerOptions.DEFAULT, new Codec<>(TEXT), ARRAY, COPY, Mode.RECORDS
		);
		for(int line : List.of(0, 3, 5)) {
			data.reset();
			var broken = new Broken(line);
			assertSame(problem, assertThrows(IOException.class, () ->
				Extraction.run(request, (v, out) ->
					out.accept(new JsonValue.StringValue(v)), data, broken)
			));
			assertEquals(1, broken.failures);
			assertEquals(switch(line) {
				case 0 -> "";
				case 3 -> "[\"a\"";
				default -> "[\"a\",\"b\"]";
			}, data.text());
		}
	}

	@Test
	void preserveOriginalWhenReportingFails() throws IOException {
		var request = records(file("a"), TEXT, TEXT);
		var original = new IllegalStateException();
		var broken = new Broken(3);
		assertSame(original, assertThrows(IllegalStateException.class, () ->
			Extraction.run(request, (v, out) -> { throw original; }, data, broken)
		));
		assertEquals(1, broken.failures);
		assertSame(problem, original.getSuppressed()[0]);
	}

	@Test
	void privateDataStaysOutOfBothModes() throws IOException {
		var names = List.of("privateArchive", "privateMember");
		var nested = ArchiveTest.tar(new Item(names.getLast(), "privateValue".getBytes(UTF_8)));
		var source = file(ArchiveTest.zip(new Item(names.getFirst(), nested)));
		var options = new ContainerOptions(ContainerOptions.Mode.AUTO, 3, 5, 65536, names);
		var codec = new Codec<>(TEXT);
		for(var mode : Mode.values()) {
			report.reset();
			var request = new ExtractionRequest<>(source, options, codec, codec, COPY, mode);
			assertSame(problem, assertThrows(IOException.class, () ->
				Extraction.run(request, (v, out) -> { throw problem; }, data, report)
			));
			failure("TRANSFORM", "IO");
			for(var sentinel : List.of(
				"privateRoot", "privateArchive", "privateMember", "privateValue", "privateMessage"
			)) {
				assertFalse(report.text().contains(sentinel));
				assertFalse(events().toString().contains(sentinel));
			}
			if(mode == Mode.SUMMARY) assertEquals(3, events().size());
			report.reset();
			var selector = new ContainerOptions(
				ContainerOptions.Mode.AUTO, 3, 5, 65536, List.of("privateSelector")
			);
			var unmatched = new ExtractionRequest<>(source, selector, codec, codec, COPY, mode);
			assertThrows(IOException.class, () ->
				Extraction.run(unmatched, (v, out) -> {}, data, report)
			);
			assertFalse(report.text().contains("privateSelector"));
			assertFalse(events().toString().contains("privateSelector"));
		}
	}

	@Test
	void publicTransformKeepsStateAcrossVisits() throws IOException {
		var item = new Item("same", "x".getBytes(UTF_8));
		var request = records(file(ArchiveTest.tar(item, item)), TEXT, TEXT);
		int[] count = {0};
		assertSame(problem, assertThrows(IOException.class, () ->
			Extraction.run(request, (v, out) -> {
				if(++count[0] == 2) throw problem;
				out.accept(v);
			}, data, report)
		));
		assertEquals("x\n", data.text());
		var position = failure("TRANSFORM", "IO").getAsJsonObject("position");
		assertEquals(2, position.get("payload").getAsInt());
		assertEquals(1, position.get("input").getAsInt());
	}
}
