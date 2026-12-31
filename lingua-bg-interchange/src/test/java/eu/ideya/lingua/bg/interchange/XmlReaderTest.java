package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.ENCODING;
import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.LIMIT;
import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.SYNTAX;
import static eu.ideya.lingua.bg.interchange.XmlFormats.XML;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import javax.xml.stream.XMLInputFactory;
import org.junit.jupiter.api.Test;

class XmlReaderTest {
	private static final XmlName A = new XmlName("a");
	private static final XmlName E = new XmlName("u", "e");
	private final List<XmlElement> values = new ArrayList<>();
	private final ResourceReader<XmlElement> doc = XmlFormats.registry().reader(XML).orElseThrow();

	private ResourceReader<XmlElement> reader(int bytes, int depth, XmlName... path) {
		var options = new XmlFormatOptions(bytes, depth, List.of(path), null);
		return XmlFormats.registry(options).reader(XML).orElseThrow();
	}

	private void read(ResourceReader<XmlElement> reader, String xml) throws IOException {
		reader.read(new ByteArrayInputStream(xml.getBytes(UTF_8)), values::add);
	}

	private RecordFormatException error(ResourceReader<XmlElement> reader, String xml) {
		return assertThrows(RecordFormatException.class, () -> read(reader, xml));
	}

	@Test
	void syntax() throws Exception {
		var err = System.err;
		var messages = new ByteArrayOutputStream();
		try {
			System.setErr(new PrintStream(messages));
			for(String xml : List.of(
				"", "<a/><b/>", "<a/>!", "<a>\ufffe</a>",
				"<q:a/>", "<a>&secret;</a>", "\ufeff\ufeff<a/>",
				"<?xml version='1.1'?><a/>", "<?xml version='1.0' encoding='latin1'?><a/>",
				"<a xmlns:x='u' xmlns:y='u' x:a='1' y:a='2'/>"
			)) {
				assertEquals("xml record 1: SYNTAX", error(doc, xml).getMessage(), xml);
			}
			assertTrue(values.isEmpty());
			var bad = new ByteArrayInputStream(new byte[]{'<', 'a', '>', -1});
			assertEquals(ENCODING, assertThrows(RecordFormatException.class, () ->
				doc.read(bad, values::add)).reason());
			read(doc, "\ufeff<?xml version='1.0' encoding='utf-8'?><a/>");
			read(doc, "\ufeff<a/>");
			assertEquals(2, values.size());
		} finally {
			System.setErr(err);
		}
		assertEquals(0, messages.size());
	}

	@Test
	void noResolution() throws Exception {
		assertThrows(IOException.class, () ->
			XmlParser.configure(XMLInputFactory.newDefaultFactory()));
		var parser = new XmlParser();
		assertEquals(false, parser.getProperty(XMLInputFactory.SUPPORT_DTD));
		assertEquals(false, parser.getProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES));
		assertThrows(javax.xml.stream.XMLStreamException.class, () ->
			parser.getXMLResolver().resolveEntity(null, "file:///secret", null, null));
		parser.setXMLResolver((id, url, base, ns) -> {
			throw new AssertionError("Unexpected external access");
		});
		ResourceReader<XmlElement> guarded = (input, sink) ->
			new XmlReader(XmlFormatOptions.DEFAULT, input, sink).read(parser);
		var uri = "http://example.invalid/secret";
		for(String dtd : List.of(
			" SYSTEM '" + uri + "'", " SYSTEM 'file:///secret'",
			" [<!ENTITY x SYSTEM '" + uri + "'>]", " [<!ENTITY x 'secret'>]"
		)) {
			var ex = error(guarded, "<!DOCTYPE a" + dtd + "><a>&x;</a>");
			assertEquals(SYNTAX, ex.reason());
			assertFalse(ex.getMessage().contains("secret"));
		}
		read(guarded, "<?xml-stylesheet href='" + uri + "'?>"
			+ "<include xmlns='http://www.w3.org/2001/XInclude' href='" + uri
			+ "' xmlns:x='http://www.w3.org/2001/XMLSchema-instance' x:schemaLocation='"
			+ uri + "'/>");
		assertEquals(2, values.getFirst().attributes().size());
	}

	@Test
	void budgets() throws IOException {
		for(var str : List.of("<a>ѝ</a>", "<a>&#x45D;</a>")) {
			read(reader(9, 1), str);
			assertEquals(LIMIT, error(reader(8, 1), str).reason());
		}
		var skip = reader(9, 2, E);
		assertEquals(LIMIT, error(skip, "<a><a><a/></a></a>").reason());
		var attrs = new StringBuilder("<a xmlns:q='u'");
		for(int i = 1; i < 1024; i++) attrs.append(" a").append(i).append("='='");
		read(skip, attrs + "/>");
		assertEquals(LIMIT, error(skip, attrs + " b='1'/>").reason());
		for(String pair : List.of("<!--|-->", "<![CDATA[|]]>", "<?pi |?>", "<e x='|'/>")) {
			var parts = pair.split("\\|");
			var fill = "x".repeat(XmlEncoding.MARKUP - pair.length() + 1);
			read(skip, "<a>" + parts[0] + fill + parts[1] + "</a>");
			var bad = "<a>" + parts[0] + fill + "x" + parts[1] + "</a>";
			assertEquals(LIMIT, error(skip, bad).reason());
			var bytes = new ByteArrayInputStream(("<a>" + parts[0] + fill + fill).getBytes(UTF_8));
			assertEquals(LIMIT, assertThrows(RecordFormatException.class, () ->
				skip.read(bytes, values::add)).reason());
			assertTrue(bytes.available() > 10000);
		}
	}

	@Test
	void detached() throws Exception {
		var reader = reader(1000, 5, A, E);
		var child = "<p:e id='1' p:id='2'>а<![CDATA[б]]><!--n--><b/> г&amp;д&#13;</p:e>";
		String xml = "<a xmlns:p='u' xml:lang='bg'>" + child + "<e/><x>" + child
			+ "</x><e xmlns='u'/></a>";
		read(reader, xml);
		assertEquals(2, values.size());
		var first = values.getFirst();
		assertEquals(2, first.attributes().size());
		assertEquals(new XmlContent.Text("аб"), first.content().getFirst());
		assertEquals(new XmlContent.Text(" г&д\r"), first.content().getLast());
		var out = new ByteArrayOutputStream();
		XmlFormats.registry().writer(XML).orElseThrow().write(List.of(first), out);
		read(doc, out.toString(UTF_8));
		assertEquals(first, values.getLast());
		read(reader, xml.replace("p:", "q:").replace("xmlns:p", "xmlns:q"));
		assertEquals(first, values.get(3));
		read(reader, "<a/>");
		assertEquals(5, values.size());
		var late = error(reader, "<a xmlns:p='u'>" + child + child + "<x></a>");
		assertEquals(3, late.recordNumber());
		assertEquals(2, error(reader(10, 1, A), "<a/>!").recordNumber());
		try(var pool = Executors.newFixedThreadPool(2)) {
			var tasks = new ArrayList<java.util.concurrent.Future<?>>();
			for(int i = 0; i < 8; i++) tasks.add(pool.submit(() -> {
				var copy = new ArrayList<XmlElement>();
				reader.read(new ByteArrayInputStream(xml.getBytes(UTF_8)), copy::add);
				assertEquals(values.subList(0, 2), copy);
				return null;
			}));
			for(var task : tasks) task.get();
		}
	}

	@Test
	void synchronous() throws IOException {
		var failure = new IOException();
		for(String xml : List.of("<a/>", "<a><a/>")) {
			var reader = xml.length() == 4 ? reader(10, 2, A) : reader(10, 2, A, A);
			var source = new InputStream() {
				int i;
				@Override public int read() throws IOException {
					if(i == xml.length()) throw failure;
					return xml.charAt(i++);
				}
				@Override public int read(byte[] b, int start, int count) throws IOException {
					b[start] = (byte) read();
					return 1;
				}
				@Override public void close() { throw new AssertionError(); }
			};
			values.clear();
			assertSame(failure, assertThrows(IOException.class, () ->
				reader.read(source, values::add)));
			assertEquals(1, values.size());
		}
		assertSame(failure, assertThrows(IOException.class, () ->
			doc.read(new ByteArrayInputStream("<a/>".getBytes(UTF_8)), e -> { throw failure; })));
	}
}
