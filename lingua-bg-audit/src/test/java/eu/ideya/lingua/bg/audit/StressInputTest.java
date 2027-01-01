package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.StressCoverage.Format.HUNSPELL_DIC;
import static eu.ideya.lingua.bg.audit.StressCoverage.Format.TEXT;
import static eu.ideya.lingua.bg.audit.StressCoverage.count;
import static eu.ideya.lingua.bg.audit.StressFixture.A;
import static eu.ideya.lingua.bg.audit.StressFixture.B;
import static eu.ideya.lingua.bg.audit.StressFixture.zip;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.TextFormatOptions;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StressInputTest {
	@TempDir Path work;

	static byte[] nested(byte[] first, byte[] last) throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var tar = new TarArchiveOutputStream(bytes)) {
			var entries = List.of(first, new byte[] {-1}, last);
			for (int i = 0; i < entries.size(); i++) {
				var data = entries.get(i);
				var entry = new TarArchiveEntry(i == 1 ? "bg.aff" : "bg.dic");
				entry.setSize(data.length);
				tar.putArchiveEntry(entry);
				tar.write(data);
				tar.closeArchiveEntry();
			}
		}
		return zip("data.tar", bytes.toByteArray());
	}

	static final List<String> CHAIN = List.of("data.tar", "bg.dic");

	@Test
	void oneDecodePerOccurrence() throws Exception {
		var dic = "0001\n\nкнига/A st:кни́га\nбял дом\n".getBytes(UTF_8);
		var file = Files.write(work.resolve("input"), nested(dic, dic));
		var expected = new Summary(2, 8, 0, 2, 0, 2, 2, 2, 0, 0, 0);
		assertEquals(expected, count(file, HUNSPELL_DIC, CHAIN));
		var gzip = new ByteArrayOutputStream();
		try (var stream = new GZIPOutputStream(gzip)) {
			stream.write("2\nкни\\/га/A\nрека́/B".getBytes(UTF_8));
		}
		Files.write(file, nested(dic, gzip.toByteArray()));
		var actual = count(file, HUNSPELL_DIC, CHAIN);
		assertEquals(new Summary(2, 7, 1, 1, 0, 2, 1, 1, 0, 0, 1), actual);
	}

	private void fails(String code, Path file, Format format, List<String> members) {
		var error = assertThrows(StressException.class, () -> count(file, format, members));
		assertEquals(code, error.code());
		assertEquals(code, error.getMessage());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
		assertEquals(0, error.getStackTrace().length);
	}

	@Test
	void selection() throws Exception {
		var file = work.resolve("private");
		assertThrows(IllegalArgumentException.class, () -> count(file, TEXT, List.of("")));
		assertThrows(NullPointerException.class, () -> count(file, null, List.of()));
		fails("INPUT_IO", file, TEXT, List.of());
		fails("INPUT_IO", work, TEXT, List.of());
		Files.write(file, A);
		fails("SELECTION_FAILED", file, TEXT, List.of("name"));
		Files.write(file, nested(B, B));
		for (var names : List.of(List.<String>of(), List.of("data.tar"), List.of("bg.dic"),
				List.of("data.tar", "BG.dic"))) {
			fails("SELECTION_FAILED", file, HUNSPELL_DIC, names);
		}
		Files.delete(file);
	}

	@Test
	void emptyAndBadRecords() throws Exception {
		var file = Files.createFile(work.resolve("private"));
		assertEquals(new Summary(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), count(file, TEXT, List.of()));
		Files.writeString(file, "0");
		var empty = count(file, HUNSPELL_DIC, List.of());
		assertEquals(1, empty.headers());
		assertTrue(empty.coverage().isEmpty());
		for (String bad : List.of("", "x", "1\nдом/", "\ufeff1", "1\n" + "x".repeat(8388609))) {
			Files.write(file, nested(B, bad.getBytes(UTF_8)));
			fails("RECORD_FAILED", file, HUNSPELL_DIC, CHAIN);
		}
		Files.write(file, nested(A, new byte[] {-1}));
		fails("RECORD_FAILED", file, TEXT, CHAIN);
		Files.delete(file);
	}

	@Test
	void lateTraversalFailure() throws Exception {
		var bytes = zip("text", A);
		var file = Files.write(work.resolve("private"), bytes);
		var options = new ContainerOptions(ContainerOptions.Mode.AUTO, 8, 1, 999, List.of("text"));
		var input = new StressInput(TEXT, options, TextFormatOptions.DEFAULT);
		var error = assertThrows(
			StressException.class, () -> input.visit(file, new StressCounts())
		);
		assertEquals("SELECTION_FAILED", error.code());
		// Flip the last central directory entry's CRC.
		bytes[bytes.length - 22 - 46 - 4 + 16] ^= 1;
		Files.write(file, bytes);
		fails("SELECTION_FAILED", file, TEXT, List.of("text"));
		Files.delete(file);
	}

	@Test
	void independentCalls() throws Exception {
		StressFixture.write(work);
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var a = pool.submit(() -> count(work.resolve("words.txt"), TEXT, List.of()));
			var b = pool.submit(
				() -> count(work.resolve("B.zip"), HUNSPELL_DIC, List.of("bg.dic"))
			);
			fails("RECORD_FAILED", work.resolve("words.txt"), HUNSPELL_DIC, List.of());
			assertEquals("5/6", a.get().coverage().orElseThrow().toString());
			assertEquals("3/5", b.get().coverage().orElseThrow().toString());
		}
	}
}
