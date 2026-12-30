package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ConlluFormats.CONLLU;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class ConlluCodecTest extends ExtractionFixture {
	static final String WORD = "1\tѝ\tѝ\tX\t_\tB=x|A=y\t0\troot\t0:b\t_";
	static final String BLOCK = "#\tprivate\n#\tprivate\n" + WORD + "\n\n";
	private final ResourceReader<ConlluSentence> reader =
		ConlluFormats.registry().reader(CONLLU).orElseThrow();
	private final StreamingResourceWriter<ConlluSentence> writer =
		ConlluFormats.registry().streamingWriter(CONLLU).orElseThrow();

	private ByteArrayInputStream input(String value) {
		return new ByteArrayInputStream(value.getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("Unexpected close");
			}
		};
	}

	private List<ConlluSentence> read(String value) throws IOException {
		var result = new ArrayList<ConlluSentence>();
		reader.read(input(value), result::add);
		return result;
	}

	@Test
	void deliversAtSeparatorAndEof() throws Exception {
		var result = new ArrayList<ConlluSentence>();
		String first = "\n" + BLOCK.replace("\n", "\r\n");
		byte[] bytes = (first + "\n" + BLOCK.stripTrailing()).getBytes(UTF_8);
		var source = new ByteArrayInputStream(bytes) {
			@Override
			public int read() {
				if(pos == first.getBytes(UTF_8).length) assertEquals(1, result.size());
				return super.read();
			}
		};
		reader.read(source, result::add);
		assertEquals(2, result.size());
		assertEquals(result.getFirst(), result.getLast());
		assertEquals(List.of("#\tprivate", "#\tprivate"), result.getFirst().comments());
		assertEquals(result, read(BLOCK.repeat(2) + "\n"));
		assertTrue(read("").isEmpty());
		assertTrue(read("\r\n\n").isEmpty());
	}

	@Test
	void rejectsMalformedSentencesWithoutDelivery() throws Exception {
		for(String bad : List.of(
			"# private", "   ", WORD + "\n#", WORD + "\r", WORD + "\rx", WORD + "\t_",
			WORD.replace("\tX", ""), WORD.replace("X", ""), WORD.replace("X", "X Y"),
			"#global.columns\t= ID\n" + WORD, WORD.replace("0\t", "2\t"), "01" + WORD
		)) {
			var seen = new ArrayList<ConlluSentence>();
			var error = assertThrows(RecordFormatException.class, () ->
				reader.read(input(BLOCK + bad), seen::add));
			assertEquals("conllu record 2: SYNTAX", error.getMessage());
			assertEquals(read(BLOCK), seen);
		}
		for(String prefix : List.of("#", "1\t")) {
			byte[] bytes = (prefix + "x").getBytes(UTF_8);
			bytes[bytes.length - 1] = (byte)0xff;
			var error = assertThrows(RecordFormatException.class, () ->
				reader.read(new ByteArrayInputStream(bytes), v -> fail()));
			assertEquals(Reason.ENCODING, error.reason());
		}
		assertEquals(Reason.SYNTAX, assertThrows(RecordFormatException.class, () ->
			read("\ufeff" + WORD)).reason());
	}

	private ResourceRegistry limited(int bytes) {
		return ConlluFormats.registry(new TextFormatOptions(true, bytes, 1));
	}

	@Test
	void chargesInternalCrLfAndStopsBeforeEnd() throws Exception {
		String value = "# x\r\n" + WORD;
		int size = value.getBytes(UTF_8).length;
		var bounded = limited(size).reader(CONLLU).orElseThrow();
		var seen = new ArrayList<ConlluSentence>();
		bounded.read(input("\ufeff" + (value + "\r\n\r\n").repeat(2)), seen::add);
		assertEquals(2, seen.size());
		assertEquals(Reason.SYNTAX, assertThrows(RecordFormatException.class, () ->
			bounded.read(input("\ufeff\ufeff" + WORD), seen::add)).reason());
		for(String bad : List.of(value + "x", "#".repeat(10000))) {
			var stream = input(bad);
			assertEquals(Reason.LIMIT, assertThrows(RecordFormatException.class, () ->
				bounded.read(stream, v -> fail())).reason());
			assertEquals(bad.getBytes(UTF_8).length - size - 1, stream.available());
		}
	}

	@Test
	void lineCeilingIncludesComments() throws Exception {
		String exact = "#\n".repeat(65535) + WORD;
		var sentence = read(exact).getFirst();
		writer.write(List.of(sentence), data);
		assertEquals(exact + "\n\n", data.text());
		assertEquals(Reason.LIMIT, assertThrows(RecordFormatException.class, () ->
			read("#\n" + exact)).reason());
		reject(new ConlluSentence(Collections.nCopies(65536, "#"), sentence.rows()), Reason.LIMIT);
	}

	@Test
	void identicalStreamingAndSinglePassOutput() throws Exception {
		var sentences = read((BLOCK + BLOCK.stripTrailing()).replace("\n", "\r\n"));
		int limit = BLOCK.getBytes(UTF_8).length - 2;
		var exact = limited(limit).streamingWriter(CONLLU).orElseThrow();
		try(var session = exact.open(data)) {
			session.accept(sentences.getFirst());
			assertEquals(BLOCK, data.text());
			session.accept(sentences.getLast());
			session.finish();
		}
		var used = new AtomicBoolean();
		writer.write(List.of(), report);
		assertEquals(0, report.size());
		writer.write(() -> {
			if(used.getAndSet(true)) fail();
			return sentences.iterator();
		}, report);
		assertArrayEquals(data.toByteArray(), report.toByteArray());
		assertEquals(sentences, read(data.text()));
		assertEquals(Reason.LIMIT, assertThrows(RecordFormatException.class, () ->
			limited(limit - 1).writer(CONLLU).orElseThrow().write(sentences, report)).reason());
		assertEquals(data.size(), report.size());
	}

	private void reject(ConlluSentence bad, Reason reason) throws Exception {
		report.reset();
		try(var session = writer.open(report)) {
			session.accept(read(BLOCK).getFirst());
			var error = assertThrows(RecordFormatException.class, () -> session.accept(bad));
			assertEquals("conllu record 2: " + reason, error.getMessage());
			assertEquals(BLOCK, report.text());
			assertThrows(IllegalStateException.class, session::finish);
			assertThrows(IllegalStateException.class, () -> session.accept(bad));
		}
	}

	@Test
	void noPartialInvalidSentence() throws Exception {
		var rows = read(WORD).getFirst().rows();
		for(String bad : List.of("private", "#\r", "#\n", "# global.columns =")) {
			reject(new ConlluSentence(List.of(bad), rows), Reason.UNREPRESENTABLE);
		}
		for(String bad : List.of("", "x\t", "x\n", "x\r", "\ud800")) {
			var row = new ConlluRow("1", bad, "_", "_", "_", "_", "_", "_", "_", "_");
			var reason = bad.equals("\ud800") ? Reason.ENCODING : Reason.UNREPRESENTABLE;
			reject(new ConlluSentence(List.of(), List.of(row)), reason);
		}
		reject(new ConlluSentence(List.of(), List.of()), Reason.UNREPRESENTABLE);
	}

	@Test
	void propagatesFailuresAndReusesHandlers() throws Exception {
		var problem = new IOException();
		var source = input(BLOCK.repeat(2));
		assertSame(problem, assertThrows(IOException.class, () ->
			reader.read(source, v -> { throw problem; })));
		assertEquals(BLOCK.getBytes(UTF_8).length, source.available());
		var broken = new InputStream() {
			public int read() throws IOException { throw problem; }
			public void close() { fail(); }
		};
		assertSame(problem, assertThrows(IOException.class, () ->
			reader.read(broken, v -> fail())));
		var output = new OutputStream() {
			public void write(int b) throws IOException { throw problem; }
			public void flush() { fail(); }
			public void close() { fail(); }
		};
		assertSame(problem, assertThrows(IOException.class, () ->
			RecordPipeline.run(sink -> reader.read(source, sink), writer, output)));
		var failure = new IllegalStateException();
		assertSame(failure, assertThrows(IllegalStateException.class, () ->
			writer.write(() -> { throw failure; }, data)));
		writer.write(read(BLOCK), data);
		assertEquals(BLOCK, data.text());
	}
}
