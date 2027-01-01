package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.Executors;

/** Run from the Audit module with a shared 32 MiB heap. */
public class ProjectionHeapCheck {
	public static void main(String[] args) throws Exception {
		var root = Files.createTempDirectory("projection");
		try {
			var rows = generate(root.resolve("rows"), false);
			var entries = generate(root.resolve("entries"), true);
			try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
				var a = pool.submit(() -> StressCoverage.count(rows.load(), rows.root));
				var b = pool.submit(() -> StressCoverage.count(entries.load(), entries.root));
				check(a.get(), new Summary(1, 40001, 10000, 30000, 0, 1, 0, 0, 0, 0, 0));
				check(b.get(), new Summary(1, 80000, 50000, 30000, 0, 0, 0, 0, 0, 0, 0));
			}
		} finally {
			try (var paths = Files.walk(root)) {
				for (var file : paths.sorted(Comparator.reverseOrder()).toList()) {
					Files.delete(file);
				}
			}
		}
	}

	private static CollectionFixture generate(Path path, boolean xml) throws Exception {
		var fixture = new CollectionFixture(path);
		var entry = fixture.projection(
			"large",
			new byte[0],
			xml ? CollectionFixture.XML : CollectionFixture.TSV,
			xml ? CollectionFixture.TEXTS : CollectionFixture.COLUMN
		);
		var file = path.resolve("large.private");
		try (var out = Files.newBufferedWriter(file)) {
			out.write(xml ? "<words>" : "form\n");
			var padding = " ".repeat(1024);
			for (int i = 0; i < 40000; i++) {
				if (xml) out.write("<entry><form>вода́</form><form>");
				out.write(padding);
				out.write(i % 4 == 0 ? "кни́га" : "град");
				out.write(xml ? "</form></entry>" : "\n");
			}
			if (xml) out.write("</words>");
		}
		if (Files.size(file) <= 32L << 20) throw new AssertionError();
		var hash = Fingerprint.read(file).sha256();
		var review = fixture.metadata(entry, "manifest");
		review.getAsJsonObject("source").addProperty("artifactSha256", hash);
		entry.getAsJsonObject("source").addProperty("artifactSha256", hash);
		fixture.pin(entry, "manifest", review);
		return fixture;
	}

	private static void check(Summary actual, Summary expected) {
		if (!expected.equals(actual)) throw new AssertionError(actual);
		System.out.println(actual.coverage().orElseThrow());
	}
}
