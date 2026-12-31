package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.RdfFormats.NQ;
import static eu.ideya.lingua.bg.interchange.RdfFormats.NT;
import static eu.ideya.lingua.bg.interchange.RdfFormats.TTL;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.interchange.ExtractionFixture.Destination;
import eu.ideya.lingua.bg.interchange.RdfStatement.Blank;
import eu.ideya.lingua.bg.interchange.RdfStatement.Iri;
import eu.ideya.lingua.bg.interchange.RdfStatement.Literal;
import eu.ideya.lingua.bg.interchange.RdfStatement.Scope;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class RdfCodecTest {
	private static final ResourceRegistry RDF = RdfFormats.registry();
	private static final List<ResourceFormat<RdfStatement>> ALL = List.of(TTL, NT, NQ);
	private static final Iri S = new Iri("urn:s");
	private static final Iri P = new Iri("urn:p");
	private static final String LINE = "<urn:s> <urn:p> \"ѝ\"@bg .";
	private static final RdfStatement FIRST =
		new RdfStatement(S, P, new Literal("ѝ", Literal.LANG_STRING, "BG"));

	private static ByteArrayInputStream input(String source) {
		return new ByteArrayInputStream(source.getBytes(UTF_8));
	}

	private static List<RdfStatement> read(
		ResourceRegistry registry, ResourceFormat<RdfStatement> format, String source
	) throws IOException {
		var result = new ArrayList<RdfStatement>();
		registry.reader(format).orElseThrow().read(input(source), result::add);
		return result;
	}

	private static void failure(
		ResourceFormat<?> format, Reason reason, int number, Executable code
	) {
		var error = assertThrows(RecordFormatException.class, code);
		assertEquals(reason, error.reason());
		assertEquals(format.id(), error.formatId());
		assertEquals(number, error.recordNumber());
		assertNull(error.getCause());
		assertEquals(format.id() + " record " + number + ": " + reason, error.getMessage());
	}

	@Test
	void termsAndOptions() {
		assertNull(FIRST.graph());
		assertNotEquals(S, new Literal(S.value()));
		assertEquals(Literal.STRING, new Literal("").datatype());
		assertEquals("bg", ((Literal) FIRST.object()).language());
		assertNotEquals(new Literal("001", P, null), new Literal("1", P, null));
		assertEquals(new RdfFormatOptions(8388608, null), RdfFormatOptions.DEFAULT);
		assertThrows(IllegalArgumentException.class, () -> new RdfFormatOptions(0, null));
		assertThrows(IllegalArgumentException.class, () -> new RdfFormatOptions(1, "relative"));
		assertThrows(IllegalArgumentException.class, () -> new Iri("urn:bad iri"));
		assertThrows(IllegalArgumentException.class, () -> new Literal("\ud800"));
		assertThrows(IllegalArgumentException.class, () -> new Blank(new Scope(), "x."));
		assertThrows(IllegalArgumentException.class, () -> new Literal("", P, "bg"));
		assertThrows(IllegalArgumentException.class,
			() -> new Literal("", Literal.LANG_STRING, null));
		assertThrows(IllegalArgumentException.class,
			() -> new Literal("", Literal.LANG_STRING, "a_"));
		assertThrows(NullPointerException.class, () -> new RdfStatement(null, P, S));
	}

	@Test
	void lexicalFormsAndBothWriterApis() throws IOException {
		var integer = new Iri("http://www.w3.org/2001/XMLSchema#integer");
		var records = List.of(
			FIRST, FIRST, new RdfStatement(S, P, new Literal("001", integer, null)),
			new RdfStatement(S, P, new Literal("A", S, null)),
			new RdfStatement(S, P, new Literal(" 😀<>#~\"\\\t\n\r\u001b "))
		);
		var expected = (LINE + "\n").repeat(2)
			+ "<urn:s> <urn:p> \"001\"^^<" + integer.value() + "> .\n"
			+ "<urn:s> <urn:p> \"A\"^^<urn:s> .\n"
			+ "<urn:s> <urn:p> \" 😀<>#~\\\"\\\\\\t\\n\\r\\u001B \" .\n";
		for(var format : ALL) {
			var writer = RDF.streamingWriter(format).orElseThrow();
			var output = new Destination();
			writer.write(List.of(), output);
			assertEquals(0, output.size());
			writer.write(records.stream()::iterator, output);
			assertEquals(expected, output.text());
			output.reset();
			try(var session = writer.open(output)) {
				for(var record : records) session.accept(record);
				assertEquals(expected, output.text());
				session.finish();
			}
			assertEquals(expected, output.text());
			assertEquals(records, read(RDF, format, expected.replace("@bg", "@BG")));
		}
	}

	@Test
	void basesAbbreviationsAndExpansion() throws IOException {
		var base = "https://example.org/bg/";
		var registry = RdfFormats.registry(new RdfFormatOptions(1024, base));
		var rows = read(registry, TTL, """
			@prefix ex: <vocab/> .
			<word> ex:label "език"@bg, "език"@bg ; ex:other 'е' .
			@base <v2/> .
			<word> ex:other 001 .
			""");
		assertEquals(4, rows.size());
		assertEquals(rows.get(0), rows.get(1));
		assertEquals(new Iri(base + "word"), rows.get(0).subject());
		assertEquals(new Iri(base + "vocab/other"), rows.get(2).predicate());
		assertEquals(new Iri(base + "v2/word"), rows.getLast().subject());
		assertEquals("001", ((Literal) rows.getLast().object()).value());
		assertEquals(rows, read(RDF, TTL, "@base <" + base + "> .\n"
			+ "@prefix ex: <vocab/> . <word> ex:label 'език'@bg, 'език'@bg ; ex:other 'е' ."
			+ " @base <v2/> . <word> ex:other 001 ."));
		assertEquals(6, read(RDF, TTL, "<urn:s> <urn:p> ([ <urn:p> 2 ] 3) .").size());
		failure(TTL, Reason.SYNTAX, 1, () -> read(registry, TTL, "<word> ex:label 1 ."));
		for(var format : ALL) {
			failure(format, Reason.SYNTAX, 1, () -> read(RDF, format, "<word> <urn:p> \"x\" ."));
		}
	}

	@Test
	void graphNamesAndLines() throws IOException {
		var triple = "<urn:s> <urn:p> \"ѝ\"@bg ";
		var graph = "urn:x-arq:DefaultGraphNode";
		var source = LINE + "\n" + triple + "<" + graph + "> .\n" + triple + "_:x .\n";
		var rows = read(RDF, NQ, source);
		assertEquals(List.of(FIRST, new RdfStatement(S, P, FIRST.object(), new Iri(graph))),
			rows.subList(0, 2));
		assertTrue(rows.getLast().graph() instanceof Blank);
		var output = new Destination();
		RDF.writer(NQ).orElseThrow().write(rows, output);
		assertEquals(source.replace("_:x", "_:b1_lx"), output.text());
		for(var format : List.of(TTL, NT)) {
			output.reset();
			failure(format, Reason.UNREPRESENTABLE, 2,
				() -> RDF.writer(format).orElseThrow().write(rows, output));
			assertEquals(LINE + "\n", output.text());
		}
		for(var format : List.of(TTL, NT)) {
			var seen = new ArrayList<RdfStatement>();
			failure(format, Reason.SYNTAX, 2,
				() -> RDF.reader(format).orElseThrow().read(input(source), seen::add));
			assertEquals(List.of(FIRST), seen);
		}
		failure(TTL, Reason.SYNTAX, 1, () -> read(RDF, TTL, "<urn:g> { " + LINE + " }"));
		for(var format : List.of(NT, NQ)) {
			assertEquals(List.of(FIRST, FIRST), read(RDF, format,
				"\n# test\r\n" + LINE + " # comment\n\n" + LINE));
			for(String bad : List.of(LINE + " " + LINE, LINE.replace("> <", ">\n<"),
				"<urn:s> <urn:p> 1, 2 .", triple)) {
				failure(format, Reason.SYNTAX, 1, () -> read(RDF, format, bad));
			}
		}
	}

	@Test
	void scopesAreLocalEvenOnSharedReaders() throws Exception {
		var reader = RDF.reader(NQ).orElseThrow();
		Callable<RdfStatement> task = () -> {
			var list = new ArrayList<RdfStatement>();
			reader.read(input("_:x <urn:p> _:x .\n_:x <urn:p> _:x _:x ."), list::add);
			var last = list.getLast();
			assertEquals(list.getFirst().subject(), last.graph());
			assertEquals(last.subject(), last.graph());
			assertEquals(last.object(), last.graph());
			return last;
		};
		try(var threads = Executors.newVirtualThreadPerTaskExecutor()) {
			var results = threads.invokeAll(List.of(task, task));
			var a = results.getFirst().get();
			var b = results.getLast().get();
			assertNotEquals(a, b);
			var output = new Destination();
			RDF.writer(NQ).orElseThrow().write(List.of(a, b, a), output);
			var line = "_:b1_lx <urn:p> _:b1_lx _:b1_lx .\n";
			assertEquals(line + line.replace("b1", "b2") + line, output.text());
			var reread = read(RDF, NQ, output.text());
			assertEquals(reread.getFirst(), reread.getLast());
			assertNotEquals(reread.getFirst(), reread.get(1));
		}
		var rows = read(RDF, TTL, "[] <urn:p> [], _:a1 .");
		var output = new Destination();
		RDF.writer(TTL).orElseThrow().write(rows, output);
		assertEquals("_:b1_a1 <urn:p> _:b1_a2 .\n_:b1_a1 <urn:p> _:b1_la1 .\n", output.text());
	}

	@Test
	void invalidExtensionsEncodingAndLateFailure() throws IOException {
		for(var format : ALL) {
			assertTrue(read(RDF, format, "").isEmpty());
			assertTrue(read(RDF, format, "# comment").isEmpty());
			for(String bad : List.of(
				"VERSION \"1.2\"\n", "<urn:s> <urn:p> <<( <urn:s> <urn:p> \"x\" )>> .",
				LINE.replace("@bg", "@bg--rtl"), LINE.replace("ѝ", "\\uD800"),
				LINE.replace("ѝ", "\\U00110000")
			)) {
				failure(format, Reason.SYNTAX, 1, () -> read(RDF, format, bad));
			}
			var prefix = (LINE + "\n").repeat(2);
			failure(format, Reason.SYNTAX, 3, () -> read(RDF, format, prefix + "#\nprivate"));
			var bytes = (prefix + "x").getBytes(UTF_8);
			bytes[bytes.length - 1] = -1;
			failure(format, Reason.ENCODING, 3, () -> RDF.reader(format).orElseThrow()
				.read(new ByteArrayInputStream(bytes), row -> {}));
		}
	}

	@Test
	void earlyDeliveryAndFailureIdentity() throws IOException {
		for(var format : ALL) {
			var reader = RDF.reader(format).orElseThrow();
			var failure = new IOException();
			var seen = new ArrayList<RdfStatement>();
			var gated = new InputStream() {
				@Override public int read() { throw new AssertionError(); }
				@Override public void close() { throw new AssertionError(); }
				private int count;

				@Override
				public int read(byte[] b, int off, int len) throws IOException {
					assertEquals(count, seen.size());
					if(count++ == 2) throw failure;
					return input(LINE + "\n").read(b, off, len);
				}
			};
			var error = assertThrows(IOException.class, () -> reader.read(gated, seen::add));
			assertSame(failure, error);
			assertEquals(List.of(FIRST, FIRST), seen);
			assertSame(failure, assertThrows(IOException.class,
				() -> reader.read(input(LINE), row -> { throw failure; })));
			var runtime = new IllegalArgumentException();
			var brokenInput = new InputStream() {
				@Override public int read() { throw runtime; }
			};
			assertSame(runtime, assertThrows(IllegalArgumentException.class,
				() -> reader.read(brokenInput, seen::add)));
			assertSame(runtime, assertThrows(IllegalArgumentException.class,
				() -> reader.read(input(LINE), row -> { throw runtime; })));
			var writer = RDF.writer(format).orElseThrow();
			assertSame(runtime, assertThrows(IllegalArgumentException.class,
				() -> writer.write(() -> { throw runtime; }, new Destination())));
			var broken = new OutputStream() {
				@Override public void write(int b) throws IOException { throw failure; }
				@Override public void close() { throw new AssertionError(); }
			};
			assertSame(failure, assertThrows(IOException.class,
				() -> writer.write(List.of(FIRST), broken)));
		}
	}

	private static ResourceRegistry limit(int bytes) {
		return RdfFormats.registry(new RdfFormatOptions(bytes, null));
	}

	@Test
	void expandedAndSourceBudgets() throws IOException {
		int size = LINE.getBytes(UTF_8).length;
		for(var format : ALL) {
			var output = new Destination();
			limit(size).writer(format).orElseThrow().write(List.of(FIRST), output);
			assertEquals(LINE + "\n", output.text());
			output.reset();
			failure(format, Reason.LIMIT, 1,
				() -> limit(size - 1).writer(format).orElseThrow().write(List.of(FIRST), output));
			assertEquals(0, output.size());
			assertEquals(10, read(limit(size), format, (LINE + "\n").repeat(10)).size());
			failure(format, Reason.LIMIT, 1, () -> read(limit(size - 1), format, LINE));
			assertTrue(read(limit(4), format, "#abc").isEmpty());
			failure(format, Reason.LIMIT, 1, () -> read(limit(4), format, "#abcд"));
		}
		failure(TTL, Reason.LIMIT, 1,
			() -> read(limit(20), TTL, "@prefix : <https://a/> . :s :p :o ."));
	}

	@Test
	void turtleStateLimits() throws IOException {
		String base = "https://example.org/";
		var exact = base + "x".repeat((8 << 20) - base.length() - 1) + "/";
		var registry = RdfFormats.registry(new RdfFormatOptions(128, exact));
		assertTrue(read(registry, TTL, "").isEmpty());
		failure(TTL, Reason.LIMIT, 1, () -> read(registry, TTL, "@base <y/> ."));
		var nested = "<urn:s> <urn:p> " + "(".repeat(64) + "0" + ")".repeat(64) + " .";
		assertEquals(129, read(RDF, TTL, nested).size());
		failure(TTL, Reason.LIMIT, 1, () -> read(RDF, TTL, nested.replace("0", "(0)")));
		var declaration = "@prefix p: <urn:x> .\n";
		assertTrue(read(RDF, TTL, declaration.repeat(4096)).isEmpty());
		failure(TTL, Reason.LIMIT, 1, () -> read(RDF, TTL, declaration.repeat(4097)));
		var large = declaration.replace("urn:x",
			"urn:" + "x".repeat(4091));
		assertTrue(read(RDF, TTL, large.repeat(2048)).isEmpty());
		failure(TTL, Reason.LIMIT, 1, () -> read(RDF, TTL, large.repeat(2048) + declaration));
	}

	@Test
	void writerScopeLimit() throws IOException {
		var writer = RDF.streamingWriter(NQ).orElseThrow();
		try(var session = writer.open(OutputStream.nullOutputStream())) {
			for(int i = 0; i < 100_000; i++) {
				session.accept(new RdfStatement(new Blank(new Scope(), "a"), P, S));
			}
			failure(NQ, Reason.LIMIT, 100_001,
				() -> session.accept(new RdfStatement(new Blank(new Scope(), "b"), P, S)));
		}
	}
}
