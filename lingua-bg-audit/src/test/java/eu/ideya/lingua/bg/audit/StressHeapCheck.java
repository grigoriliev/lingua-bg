package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.StressCoverage.Format.TEXT;
import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import java.io.BufferedOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class StressHeapCheck {
	public static void main(String[] args) throws Exception {
		var plain = Files.createTempFile("forms", ".txt");
		var zip = Files.createTempFile("forms", ".zip");
		try {
			try (var out = new BufferedOutputStream(Files.newOutputStream(plain))) {
				String base = "дом".repeat(60);
				for (int i = 0; i < 100_000; i++) {
					var form = new StringBuilder(base);
					for (int n = i; n > 0; n /= 16) form.append((char) ('а' + n % 16));
					form.append(i % 4 == 0 ? "а́\n" : "а\n");
					out.write(form.toString().getBytes(UTF_8));
				}
			}
			if (Files.size(plain) <= 32L << 20) throw new AssertionError();
			try (var out = new ZipOutputStream(Files.newOutputStream(zip))) {
				out.putNextEntry(new ZipEntry("forms"));
				Files.copy(plain, out);
			}
			check(StressCoverage.count(plain, TEXT, List.of()));
			check(StressCoverage.count(zip, TEXT, List.of("forms")));
		} finally {
			Files.deleteIfExists(plain);
			Files.deleteIfExists(zip);
		}
	}

	private static void check(Summary actual) {
		var expected = new Summary(1, 100000, 25000, 75000, 0, 0, 0, 0, 0, 0, 0);
		if (!expected.equals(actual)) throw new AssertionError(actual);
		System.out.println(actual.coverage().orElseThrow());
	}
}
