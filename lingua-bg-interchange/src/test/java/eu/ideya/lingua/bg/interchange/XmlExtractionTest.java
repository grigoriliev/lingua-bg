package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.XmlFormatOptions.DEFAULT;
import static eu.ideya.lingua.bg.interchange.XmlFormats.XML;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class XmlExtractionTest extends ExtractionFixture {
	private static final XmlFormatOptions PATH = new XmlFormatOptions(
		100, 4, List.of(new XmlName("private"), new XmlName("e")), null
	);
	private static final XmlFormatOptions WRAP = new XmlFormatOptions(
		90, 3, List.of(), new XmlName("records")
	);
	private static final RecordTransform<XmlElement, XmlElement> IDENTITY =
		(value, sink) -> sink.accept(value);

	@Test
	void defaults() throws IOException {
		var request = new ExtractionRequest<>(file("<a/>"), XML, XML, COPY);
		var result = Extraction.run(request, IDENTITY, data, report);
		assertEquals("<a></a>", data.text());
		assertEquals(digest(data.toByteArray()), result.outputSha256());
		data.reset();
		report.reset();
		var explicit = Extraction.run(request, IDENTITY, data, report, DEFAULT, DEFAULT);
		assertEquals(result.configSha256(), explicit.configSha256());
		assertEquals(result.outputSha256(), explicit.outputSha256());
	}

	@Test
	void settingsAndRanges() throws IOException {
		var zip = ArchiveTest.zip(
			new Item("one", "<private><e/><e/></private>".getBytes(UTF_8)),
			new Item("two", "<private/>".getBytes(UTF_8)),
			new Item("three", "<private><e/></private>".getBytes(UTF_8))
		);
		var request = records(file(zip), XML, XML);
		var run = Extraction.run(request, IDENTITY, data, report, PATH, WRAP);
		assertEquals(3, run.payloads());
		assertEquals(3, run.completed());
		assertEquals(3, run.accepted());
		assertEquals(0, run.filtered());
		assertEquals("<records><e></e><e></e><e></e></records>", data.text());
		assertEquals(digest(data.toByteArray()), run.outputSha256());
		assertFalse(report.text().contains("private"));
		assertFalse(report.text().contains("records"));
		String settings = """
			{"container":{"outer":"AUTO","maxDepth":8,"maxEntries":100000,"maxBytes":8589934592,\
			"selectorSha256":"%s"},"reader":{"format":"xml","encoding":"UTF-8",\
			"maxRecordBytes":100,"maxDepth":4,"recordPathSha256":"%s"},\
			"writer":{"format":"xml","encoding":"UTF-8","maxRecordBytes":90,"maxDepth":3,\
			"wrapperSha256":"%s"},"transform":{"id":"copy","revision":null,"settingsSha256":null}}\
			""".formatted(
				digest("[]".getBytes(UTF_8)),
				digest("[\"private\",\"e\"]".getBytes(UTF_8)),
				digest("\"records\"".getBytes(UTF_8))
			);
		assertEquals(digest(settings.getBytes(UTF_8)), run.configSha256());
		assertEquals(3, events().get(7).get("payload").getAsInt());
		assertEquals(1, events().get(7).get("input").getAsInt());
		assertEquals(3, events().get(7).get("firstOutput").getAsInt());
		for(var input : List.of(
			new XmlFormatOptions(99, 4, PATH.recordPath(), null),
			new XmlFormatOptions(100, 4, List.of(new XmlName("missing")), null)
		)) {
			data.reset();
			report.reset();
			var result = Extraction.run(request, IDENTITY, data, report, input, WRAP);
			assertNotEquals(run.configSha256(), result.configSha256());
			if(result.accepted() == 0) {
				assertEquals("<records></records>", data.text());
				assertEquals(digest(data.toByteArray()), result.outputSha256());
			}
		}
	}

	@Test
	void failures() throws IOException {
		for(var mode : Mode.values()) {
			report.reset();
			var source = file("<private><e/><e/><x></private>");
			var request = mode == Mode.RECORDS ? records(source, XML, XML)
				: new ExtractionRequest<>(source, XML, XML, COPY);
			assertThrows(RecordFormatException.class, () ->
				Extraction.run(request, IDENTITY, data, report, PATH, WRAP));
			var last = events().getLast();
			assertEquals("READ", last.get("stage").getAsString());
			assertEquals("SYNTAX", last.get("reason").getAsString());
			assertEquals(2, last.getAsJsonObject("totals").get("completed").getAsInt());
			if(mode == Mode.RECORDS) {
				assertEquals(3, last.getAsJsonObject("position").get("input").getAsInt());
			}
		}
		report.reset();
		var request = records(file("<private/>"), XML, XML);
		assertThrows(RecordFormatException.class, () ->
			Extraction.run(request, IDENTITY, data, report, PATH, DEFAULT));
		assertEquals("FINISH", events().getLast().get("stage").getAsString());
		assertEquals("UNREPRESENTABLE", events().getLast().get("reason").getAsString());
		report.reset();
		var failure = new IOException();
		var broken = new OutputStream() {
			@Override public void write(int b) throws IOException { throw failure; }
		};
		assertSame(failure, assertThrows(IOException.class, () ->
			Extraction.run(request, IDENTITY, broken, report, DEFAULT, WRAP)));
		assertEquals("WRITE", events().getLast().get("stage").getAsString());
	}
}
