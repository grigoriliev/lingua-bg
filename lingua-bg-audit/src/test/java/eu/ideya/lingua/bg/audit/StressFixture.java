package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class StressFixture {
	static final byte[] A = "кни́га\nвода́\nвъ́лна\nград\nпланина́\nпланина́\n".getBytes(UTF_8);
	static final byte[] B = "5\nкнига/A\nвода́\nвълна́\nград\nрека́\n".getBytes(UTF_8);

	static byte[] zip(String name, byte[] payload) throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var out = new ZipOutputStream(bytes)) {
			out.putNextEntry(new ZipEntry(name));
			out.write(payload);
			out.closeEntry();
			out.putNextEntry(new ZipEntry("skip"));
			out.write(255);
		}
		return bytes.toByteArray();
	}

	static void write(Path work) throws Exception {
		Files.write(work.resolve("words.txt"), A);
		Files.write(work.resolve("bg.dic"), B);
		Files.write(work.resolve("A.zip"), zip("words.txt", A));
		Files.write(work.resolve("B.zip"), zip("bg.dic", B));
	}
}
