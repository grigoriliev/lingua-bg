package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.HunspellFormats.AFF;
import static eu.ideya.lingua.bg.interchange.HunspellFormats.DIC;
import static eu.ideya.lingua.bg.interchange.HunspellReaderTest.read;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.ExtractionFixture.Destination;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class HunspellWriterTest {
	private static final ResourceRegistry REGISTRY = HunspellFormats.registry();
	private static final HunspellDicRecord.Count ZERO = HunspellDicRecord.count("0");
	private static final HunspellAffRecord.ClassHeader HEADER =
		HunspellAffRecord.header("PFX A Y 1");

	private <T> void copy(ResourceFormat<T> key, String text) throws IOException {
		var records = read(key, text.replace("\n", "\r\n"));
		var out = new Destination();
		Iterable<T> once = records.stream()::iterator;
		REGISTRY.writer(key).orElseThrow().write(once, out);
		assertArrayEquals(text.getBytes(UTF_8), out.toByteArray());
		assertEquals(records, read(key, out.text()));
		out.reset();
		try(var session = REGISTRY.streamingWriter(key).orElseThrow().open(out)) {
			var lines = text.lines().iterator();
			String expected = "";
			for(T value : records) {
				session.accept(value);
				expected += lines.next() + "\n";
				assertEquals(expected, out.text());
			}
			session.finish();
		}
		assertEquals(text, out.text());
	}

	@Test
	void onePassAndImmediateOutput() throws IOException {
		copy(DIC, "0\n");
		copy(DIC, "0001\nа\\/б/A st:а/б\n \t\nа\\/б/A st:а/б\n123\n");
		copy(AFF, "");
		copy(AFF, "X   1\n\nPFX A Y 1\n # c\nPFX A 0 и/B . is:pl\n");
	}

	private <T> void reject(
		ResourceFormat<T> key, List<T> prior, T next, Reason reason, int limit
	) throws IOException {
		var registry = HunspellFormats.registry(new TextFormatOptions(true, limit, 1));
		var out = new Destination();
		try(var session = registry.streamingWriter(key).orElseThrow().open(out)) {
			for(var value : prior) session.accept(value);
			String prefix = out.text();
			var e = assertThrows(RecordFormatException.class, () -> {
				if(next == null) session.finish();
				else session.accept(next);
			});
			assertEquals(reason, e.reason());
			assertEquals(prior.size() + 1, e.recordNumber());
			assertEquals(key.id(), e.formatId());
			assertThrows(IllegalStateException.class, session::finish);
			session.close();
			assertEquals(prefix, out.text());
		}
	}

	@Test
	void validationBeforePublication() throws IOException {
		var invalid = Reason.UNREPRESENTABLE;
		reject(DIC, List.of(), null, invalid, 20);
		reject(DIC, List.of(), HunspellDicRecord.entry("1"), invalid, 20);
		reject(DIC, List.of(ZERO), ZERO, invalid, 20);
		reject(DIC, List.of(ZERO), new HunspellDicRecord.Blank("\n"), invalid, 20);
		reject(DIC, List.of(ZERO), new HunspellDicRecord.Entry("x", "y", null, null), invalid, 20);
		reject(AFF, List.of(HEADER), null, invalid, 20);
		reject(AFF, List.of(HEADER), HEADER, invalid, 20);
		reject(AFF, List.of(), HunspellAffRecord.line("\ufeffX"), invalid, 20);
		reject(AFF, List.of(), HunspellAffRecord.line("\ud800"), Reason.ENCODING, 20);
		reject(DIC, List.of(ZERO), HunspellDicRecord.entry("\udfff"), Reason.ENCODING, 20);
		reject(DIC, List.of(ZERO), HunspellDicRecord.entry("яx"), Reason.LIMIT, 2);
		reject(AFF, List.of(), HunspellAffRecord.line("#я"), Reason.LIMIT, 2);
		var out = new Destination();
		try(var session = REGISTRY.streamingWriter(AFF).orElseThrow().open(out)) {
			session.accept(HEADER);
		}
		assertEquals(HEADER.raw() + "\n", out.text());
	}

	@Test
	void stopAtFirstFailure() throws IOException {
		var out = new Destination();
		var error = new IllegalStateException();
		var writer = REGISTRY.writer(AFF).orElseThrow();
		var broken = Stream.concat(Stream.of(HEADER), Stream.<HunspellAffRecord>generate(() -> {
			throw error;
		}));
		assertSame(error, assertThrows(IllegalStateException.class, () ->
			writer.write(broken::iterator, out)));
		assertEquals(HEADER.raw() + "\n", out.text());

		var failure = new IOException();
		var destination = new OutputStream() {
			@Override
			public void write(int b) throws IOException {
				throw failure;
			}
		};
		var values = Stream.concat(Stream.of(HEADER), Stream.<HunspellAffRecord>generate(() ->
			fail("read after failure")));
		assertSame(failure, assertThrows(IOException.class, () ->
			writer.write(values::iterator, destination)));
	}
}
