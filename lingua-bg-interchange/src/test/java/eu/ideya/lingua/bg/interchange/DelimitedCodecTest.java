package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.TextCodecTest.DEFAULT;
import static eu.ideya.lingua.bg.interchange.TextCodecTest.STRIP;
import static eu.ideya.lingua.bg.interchange.TextCodecTest.read;
import static eu.ideya.lingua.bg.interchange.TextCodecTest.write;
import static eu.ideya.lingua.bg.interchange.TextFormats.CSV;
import static eu.ideya.lingua.bg.interchange.TextFormats.TSV;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.Test;

class DelimitedCodecTest {
	private static DelimitedRow row(String... values) {
		return new DelimitedRow(List.of(values));
	}

	@Test
	void literalTabs() throws Exception {
		String input = "\"а\"\t\tб,в\t\n\t\\t\t";
		var rows = List.of(row("\"а\"", "", "б,в", ""), row("", "\\t", ""));
		assertEquals(rows, read(DEFAULT, TSV, input));
		assertEquals(input + "\n", write(DEFAULT, TSV, rows));
		for(String bad : List.of("\t", "\r", "\n")) {
			var error = assertThrows(
				RecordFormatException.class, () -> write(DEFAULT, TSV, List.of(row("a", bad)))
			);
			assertEquals(Reason.UNREPRESENTABLE, error.reason());
		}
	}

	private static final ResourceRegistry SMALL = TextFormats.registry(
		new TextFormatOptions(true, 5, 2)
	);
	private static final String MULTILINE = "\"а,б\",\"той каза \"\"да\"\"\",\"ред\r\nдва\",\n";
	private static final DelimitedRow VALUES = row("а,б", "той каза \"да\"", "ред\r\nдва", "");

	@Test
	void quotedDataAndEof() throws Exception {
		assertEquals(List.of(VALUES), read(DEFAULT, CSV, MULTILINE));
		assertEquals(List.of(row(""), row("a", "")), read(DEFAULT, CSV, "\"\"\r\na,"));
		assertEquals(List.of(row("\"")), read(DEFAULT, CSV, "\"\"\"\""));
		assertEquals(List.of(row("a")), read(STRIP, CSV, "\uFEFF\"a\""));
		assertEquals(List.of(row("a", "б")), read(DEFAULT, CSV, "a,б"));
		for(String invalid : List.of("\"", "\"a\"\"", "a\"b", "\"a\" ", "\"\"x,", "\uFEFF\"a\"")) {
			var error = assertThrows(
				RecordFormatException.class, () -> read(DEFAULT, CSV, invalid)
			);
			assertEquals(Reason.SYNTAX, error.reason());
		}
	}

	@Test
	void inputBoundsApplyBeforeEof() throws Exception {
		assertEquals(List.of(row("а", "б")), read(SMALL, CSV, "\uFEFFа,б\r\n"));
		for(String invalid : List.of("а,бв\n", "a,,\n", "\"a\r\nb\"")) {
			var error = assertThrows(RecordFormatException.class, () -> read(SMALL, CSV, invalid));
			assertEquals(Reason.LIMIT, error.reason());
		}
		var endless = new InputStream() {
			private int count;

			@Override
			public int read() {
				if(++count > 6) fail("Read past first excess byte");
				return count == 1 ? '"' : '\n';
			}

			@Override
			public void close() {
				fail("Closed input");
			}
		};
		var reader = SMALL.reader(CSV).orElseThrow();
		var failure = assertThrows(
			RecordFormatException.class, () -> reader.read(endless, value -> fail())
		);
		assertEquals(Reason.LIMIT, failure.reason());
	}

	@Test
	void canonicalCsvAndEscapedBounds() throws Exception {
		assertEquals(MULTILINE, write(DEFAULT, CSV, List.of(VALUES)));
		var rows = read(DEFAULT, CSV, "\"дума\",\"\", x ");
		assertEquals("дума,, x \n", write(DEFAULT, CSV, rows));
		assertEquals("а,б\n", write(SMALL, CSV, List.of(row("а", "б"))));
		assertEquals("\"a\"\"\"\n", write(SMALL, CSV, List.of(row("a\""))));
		for(var bad : List.of(row("а", "бв"), row("a", "", ""), row("\"\""))) {
			var error = assertThrows(
				RecordFormatException.class, () -> write(SMALL, CSV, List.of(bad))
			);
			assertEquals(Reason.LIMIT, error.reason());
		}
	}
}
