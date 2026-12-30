package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.HunspellFormats.AFF;
import static eu.ideya.lingua.bg.interchange.HunspellFormats.DIC;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.HunspellAffRecord.Directive;
import eu.ideya.lingua.bg.interchange.HunspellDicRecord.Entry;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class HunspellReaderTest {
	private static final ResourceRegistry REGISTRY = HunspellFormats.registry();

	static ByteArrayInputStream input(String text) {
		return new ByteArrayInputStream(text.getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("borrowed input");
			}
		};
	}

	static <T> List<T> read(ResourceFormat<T> key, String text) throws IOException {
		var values = new ArrayList<T>();
		REGISTRY.reader(key).orElseThrow().read(input(text), values::add);
		return values;
	}

	private void invalid(ResourceFormat<?> key, String text, int number) {
		var seen = new ArrayList<>();
		var reader = REGISTRY.reader(key).orElseThrow();
		var error = assertThrows(RecordFormatException.class, () ->
			reader.read(input(text), seen::add));
		assertEquals(number - 1, seen.size());
		assertEquals(key.id() + " record " + number + ": SYNTAX", error.getMessage());
	}

	@Test
	void framingAndLimits() throws IOException {
		assertEquals(List.of(), read(AFF, ""));
		assertEquals(List.of(new HunspellAffRecord.Blank("")), read(AFF, "\r\n"));
		for(var key : List.of(AFF, DIC)) {
			String prefix = key == DIC ? "0\r\n" : "";
			int number = key == DIC ? 2 : 1;
			for(String suffix : List.of("", "\n", "\r\n")) {
				String text = prefix + "я" + suffix;
				invalid(key, "\ufeff" + text, 1);
				var small = HunspellFormats.registry(new TextFormatOptions(true, 2, 1));
				var reader = small.reader(key).orElseThrow();
				var seen = new ArrayList<>();
				reader.read(input("\ufeff" + text), seen::add);
				assertEquals(read(key, text), seen);
				assertEquals(number, seen.size());
				var doubled = assertThrows(RecordFormatException.class, () ->
					reader.read(input("\ufeff\ufeff" + text), v -> fail()));
				assertEquals(Reason.SYNTAX, doubled.reason());
				for(String over : List.of(prefix + "яx", key == DIC ? "000" : "#  ")) {
					var e = assertThrows(RecordFormatException.class, () ->
						reader.read(input(over + suffix), v -> {}));
					assertEquals(Reason.LIMIT, e.reason());
				}
			}
			invalid(key, prefix + "x\r", number);
			invalid(key, prefix + "x\ry", number);
			var reader = REGISTRY.reader(key).orElseThrow();
			var bad = input(prefix + "x").readAllBytes();
			bad[bad.length - 1] = (byte) 0xff;
			var error = assertThrows(RecordFormatException.class, () ->
				reader.read(new ByteArrayInputStream(bad), v -> {}));
			assertEquals(key.id(), error.formatId());
			assertEquals(number, error.recordNumber());
			assertEquals(Reason.ENCODING, error.reason());
		}
	}

	@Test
	void stopsAtFirstExcessByte() {
		var registry = HunspellFormats.registry(new TextFormatOptions(false, 5, 1));
		for(var key : List.of(AFF, DIC)) {
			var stream = input("123456789");
			var e = assertThrows(RecordFormatException.class, () ->
				registry.reader(key).orElseThrow().read(stream, v -> fail()));
			assertEquals(Reason.LIMIT, e.reason());
			assertEquals(3, stream.available());
		}
	}

	@Test
	void estimateOnly() throws IOException {
		for(String count : List.of("0", "0001", "99", Long.toString(Long.MAX_VALUE))) {
			var header = new HunspellDicRecord.Count(count, Long.parseLong(count));
			assertEquals(List.of(header), read(DIC, count));
			var word = new Entry("123", "123", null, null);
			assertEquals(List.of(header, word, word), read(DIC, count + "\n123\n123"));
		}
		for(String bad : List.of("", "\n", "+1", "-1", "١", "0 ", "x", "9223372036854775808")) {
			invalid(DIC, bad, 1);
		}
	}

	@Test
	void literalWordsAndTails() throws IOException {
		String raw = "кни́га/01,3  st:книга po:N po:N";
		var expected = List.of(
			HunspellDicRecord.count("1"),
			new HunspellDicRecord.Blank(" \t"),
			new Entry("а\\/б/AB", "а/б", "AB", null),
			new Entry("/foo/X", "/foo", "X", null),
			new Entry("/foo", "/foo", null, null),
			new Entry("#знак", "#знак", null, null),
			new Entry("бял дом", "бял дом", null, null),
			new Entry(raw, "кни́га", "01,3", "st:книга po:N po:N"),
			new Entry("a\\b/12 \t 3", "a\\b", "12", "3"),
			new Entry("word st:a/b", "word", null, "st:a/b")
		);
		var lines = expected.stream().map(HunspellDicRecord::raw).toList();
		assertEquals(expected, read(DIC, String.join("\n", lines)));
		for(String bad : List.of("\talias", " st:x", "a/", "a/X Y", "a\t ", "x/ st:a")) {
			invalid(DIC, "0\n" + bad, 2);
		}
	}

	@Test
	void directives() throws IOException {
		var values = read(AFF, " \t# c\nSET utf-8 # x\nFLAG long\nAF 1\nAF AaBb\nAM 2\n"
			+ " X\t a  b #  \n X\t a  b #  \nY");
		assertEquals(new HunspellAffRecord.Comment(" \t# c"), values.getFirst());
		assertEquals(new Directive(" X\t a  b #  ", "X", "a  b #  "), values.get(6));
		assertEquals(values.get(6), values.get(7));
		assertEquals(new Directive("Y", "Y", null), values.getLast());
		assertEquals(9, values.size());
		invalid(AFF, "SET", 1);
		invalid(AFF, "SET latin1", 1);
	}

	@Test
	void countedClasses() throws IOException {
		String header = "SFX A Y 02 # class";
		String rule = "SFX A 0 и/B [^а] is:pl  po:N";
		var values = read(AFF, "PFX B N 0\n" + header + "\n# c\n\n" + rule
			+ "\nSFX A Y 1\nPFX a N 1\nPFX a 0 б");
		assertEquals(HunspellAffRecord.header(header), values.get(1));
		assertEquals(
			new HunspellAffRecord.Rule(
				rule, "SFX", rule.substring(4), "A", "0", "и/B", "[^а]", "is:pl  po:N"
			),
			values.get(4)
		);
		assertEquals(HunspellAffRecord.rule("SFX A Y 1"), values.get(5));
		for(String bad : List.of("PFX A 0 x", "SFX a 0 x", "SET UTF-8", "SFX A 0")) {
			invalid(AFF, header + "\n# c\n" + bad, 3);
		}
		for(String bad : List.of("1 extra", "-1", "9223372036854775808", "١", "")) {
			invalid(AFF, "SFX A Y " + bad, 1);
		}
		invalid(AFF, "PFX B y 1", 1);
		invalid(AFF, "PFX B Y 9223372036854775807\n# c", 3);
		invalid(AFF, header + "\n" + rule + "\n\n", 4);
		invalid(AFF, rule, 1);
	}

	@Test
	void immediateIndependentReads() throws Exception {
		var reader = REGISTRY.reader(AFF).orElseThrow();
		var seen = new ArrayList<HunspellAffRecord>();
		var failure = new IOException();
		var stream = new InputStream() {
			final ByteArrayInputStream header = input("SFX A Y 1\n");

			@Override
			public int read() throws IOException {
				if(header.available() > 0) return header.read();
				assertEquals(1, seen.size());
				throw failure;
			}
		};
		try(var threads = Executors.newVirtualThreadPerTaskExecutor()) {
			assertSame(failure, assertThrows(IOException.class, () -> reader.read(stream, v -> {
				var other = CompletableFuture.supplyAsync(() -> {
					try {
						return read(AFF, "SET UTF-8");
					} catch(IOException e) {
						throw new AssertionError(e);
					}
				}, threads);
				assertEquals(1, other.join().size());
				seen.add(v);
			})));
		}
		var source = input("0\nnext\n");
		assertSame(failure, assertThrows(IOException.class, () ->
			REGISTRY.reader(DIC).orElseThrow().read(source, v -> { throw failure; })));
		assertEquals(5, source.available());
	}
}
