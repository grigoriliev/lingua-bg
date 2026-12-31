package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import eu.ideya.lingua.bg.interchange.XmlContent.Text;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;

class XmlWriterTest {
	private static final XmlName A = new XmlName("a");
	private static final XmlElement E = new XmlElement(A, Map.of(), List.of(new Text("ѝ")));
	private final ByteArrayOutputStream out = new ByteArrayOutputStream() {
		@Override public void flush() { throw new AssertionError(); }
		@Override public void close() { throw new AssertionError(); }
	};

	private StreamingResourceWriter<XmlElement> writer(int bytes, int depth, XmlName wrapper) {
		return output -> new XmlWriter(
			new XmlFormatOptions(bytes, depth, List.of(), wrapper), output
		);
	}

	@Test
	void deterministic() throws Exception {
		var e = new XmlElement(
			new XmlName("urn:z", "а́"),
			Map.of(new XmlName("urn:a", "b"), "\"\r\t\n", A, "1"),
			List.of(new Text("<>&\r😀"))
		);
		writer(500, 1, null).write(List.of(e), out);
		assertEquals(
			"<n2:а́ xmlns:n1=\"urn:a\" xmlns:n2=\"urn:z\" a=\"1\" n1:b=\"&quot;&#xD;&#x9;&#xA;\">"
				+ "&lt;&gt;&amp;&#xD;😀</n2:а́>",
			out.toString(UTF_8)
		);
		var doc = DocumentBuilderFactory.newDefaultNSInstance().newDocumentBuilder()
			.parse(new ByteArrayInputStream(out.toByteArray()));
		assertEquals("<>&\r😀", doc.getDocumentElement().getTextContent());
	}

	@Test
	void rejectsBeforePublication() {
		for(var name : List.of("a:b", "́a", "1", "", "a b")) {
			reject(new XmlElement(new XmlName(name), Map.of(), List.of()), Reason.UNREPRESENTABLE);
		}
		reject(new XmlElement(A, Map.of(new XmlName("xmlns"), "x"), List.of()),
			Reason.UNREPRESENTABLE);
		reject(new XmlElement(A, Map.of(), List.of(new Text("\0"))), Reason.UNREPRESENTABLE);
		reject(new XmlElement(A, Map.of(), List.of(new Text("\ud800"))), Reason.ENCODING);
		var child = new XmlElement(A, Map.of(), List.of());
		reject(new XmlElement(A, Map.of(), Collections.nCopies(65536, child)), Reason.LIMIT);
		assertEquals(0, out.size());
	}

	private void reject(XmlElement value, Reason reason) {
		var ex = assertThrows(RecordFormatException.class, () ->
			writer(1 << 20, 2, null).write(List.of(value), out));
		assertEquals(reason, ex.reason());
	}

	@Test
	void document() throws IOException {
		var writer = writer(9, 1, null);
		for(var list : List.of(List.<XmlElement>of(), List.of(E, E))) {
			var ex = assertThrows(RecordFormatException.class, () -> writer.write(list, out));
			assertEquals(Math.max(1, list.size()), ex.recordNumber());
			assertEquals(Reason.UNREPRESENTABLE, ex.reason());
		}
		for(var limited : List.of(writer(8, 1, null), writer(9, 1, A))) {
			assertEquals(Reason.LIMIT, assertThrows(RecordFormatException.class, () ->
				limited.write(List.of(E), out)).reason());
		}
		try(var session = writer.open(out)) {
			session.accept(E);
			assertEquals(0, out.size());
			session.finish();
		}
		assertEquals("<a>ѝ</a>", out.toString(UTF_8));
	}

	@Test
	void wrapper() throws IOException {
		var writer = writer(9, 2, new XmlName("records"));
		writer.write(List.of(), out);
		assertEquals("<records></records>", out.toString(UTF_8));
		out.reset();
		try(var session = writer.open(out)) {
			session.accept(E);
			assertEquals("<records><a>ѝ</a>", out.toString(UTF_8));
		}
		assertEquals("<records><a>ѝ</a>", out.toString(UTF_8));
		out.reset();
		var empty = new XmlElement(new XmlName("e"), Map.of(), List.of());
		writer.write(List.of(empty, empty), out);
		assertEquals("<records><e></e><e></e></records>", out.toString(UTF_8));
		out.reset();
		writer.write(List.of(E, E), out);
		assertEquals("<records><a>ѝ</a><a>ѝ</a></records>", out.toString(UTF_8));
		var failure = new IOException();
		assertSame(failure, assertThrows(IOException.class, () ->
			writer.write(List.of(E), new OutputStream() {
				@Override public void write(int b) throws IOException { throw failure; }
			})));
	}
}
