package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.TextCodecTest.DEFAULT;
import static eu.ideya.lingua.bg.interchange.TextCodecTest.WORDS;
import static eu.ideya.lingua.bg.interchange.TextCodecTest.read;
import static eu.ideya.lingua.bg.interchange.TextCodecTest.write;
import static eu.ideya.lingua.bg.interchange.TextFormats.CSV;
import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static eu.ideya.lingua.bg.interchange.TextFormats.TSV;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class CodecExchangeTest {
	private static DelimitedRow row(String... values) {
		return new DelimitedRow(List.of(values));
	}

	@Test
	void independentTableExamples() throws Exception {
		for(var format : List.of(CSV, TSV)) {
			String input = "name,name\n,дума,,\n#note\n";
			if(format == TSV) input = input.replace(',', '\t');
			var rows = List.of(row("name", "name"), row("", "дума", "", ""), row("#note"));
			assertEquals(rows, read(DEFAULT, format, input));
			assertEquals(List.of(), read(DEFAULT, format, ""));
			assertEquals(List.of(row("")), read(DEFAULT, format, "\n"));
			assertEquals(List.of(row(""), row("")), read(DEFAULT, format, "\r\n\r\n"));
			var mixed = read(DEFAULT, format, "а\r\nб\rв\nг");
			assertEquals("а\nб\nв\nг\n", write(DEFAULT, format, mixed));
			var words = WORDS.stream().map(CodecExchangeTest::row).toList();
			assertEquals(words, read(DEFAULT, format, write(DEFAULT, format, words)));
		}
	}

	@Test
	void generatedRoundTrips() throws Exception {
		var random = new Random(1607);
		var lines = new ArrayList<String>();
		var csv = new ArrayList<DelimitedRow>();
		var tsv = new ArrayList<DelimitedRow>();
		for(int i = 0; i < 500; i++) {
			var fields = new ArrayList<String>();
			int width = random.nextInt(1, 10);
			for(int j = 0; j < width; j++) {
				var value = new StringBuilder();
				int length = random.nextInt(24);
				String chars = " иѝ\u0300#,\r\n\t\"\\\u0000\uFEFF";
				for(int k = 0; k < length; k++) {
					value.append(chars.charAt(random.nextInt(chars.length())));
				}
				fields.add(value.toString());
			}
			csv.add(new DelimitedRow(fields));
			fields.replaceAll(s -> s.replace("\r", "").replace("\n", ""));
			lines.add(fields.getFirst());
			fields.replaceAll(s -> s.replace("\t", ""));
			tsv.add(new DelimitedRow(fields));
		}
		assertEquals(lines, read(DEFAULT, TEXT, write(DEFAULT, TEXT, lines)));
		assertEquals(csv, read(DEFAULT, CSV, write(DEFAULT, CSV, csv)));
		assertEquals(tsv, read(DEFAULT, TSV, write(DEFAULT, TSV, tsv)));
	}

	@Test
	void syntaxFailureAfterMultilineRecord() {
		String input = "\"a\nb\"\r\nsecret\"bad\nlater";
		var bytes = new ByteArrayInputStream(input.getBytes(UTF_8)) {
			@Override
			public void close() {
				fail("Closed input");
			}
		};
		var reader = DEFAULT.reader(CSV).orElseThrow();
		var rows = new ArrayList<DelimitedRow>();
		var error = assertThrows(RecordFormatException.class, () -> reader.read(bytes, rows::add));
		assertEquals("csv record 2: SYNTAX", error.getMessage());
		assertEquals(List.of(row("a\nb")), rows);
	}

	@Test
	void outputFailureStopsIteration() {
		var failure = new IOException();
		var output = new OutputStream() {
			@Override
			public void write(int b) throws IOException {
				if(b == '\n') throw failure;
			}

			@Override
			public void close() {
				fail("Closed output");
			}
		};
		var requests = new ArrayList<DelimitedRow>();
		var once = List.of(row("a"), row("b")).stream().peek(requests::add);
		var writer = DEFAULT.writer(CSV).orElseThrow();
		var error = assertThrows(IOException.class, () -> writer.write(once::iterator, output));
		assertSame(failure, error);
		assertEquals(List.of(row("a")), requests);
	}
}
