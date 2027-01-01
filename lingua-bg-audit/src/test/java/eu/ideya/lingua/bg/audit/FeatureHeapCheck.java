package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Progress;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.List;

/** Run from the Audit module with a 32 MiB heap. */
public class FeatureHeapCheck {
	public static void main(String[] args) throws Exception {
		var root = Files.createTempDirectory("features");
		try {
			for (boolean xml : List.of(false, true)) {
				var name = xml ? "xml" : "tsv";
				var f = ProjectionHeapCheck.generate(root.resolve(name), xml);
				if (!xml) {
					var entry = f.collection.getAsJsonArray("inputs").get(0).getAsJsonObject();
					var profile = f.metadata(entry, "profile");
					profile.getAsJsonObject("input").addProperty("maxFields", 1);
					f.pin(entry, "profile", profile);
				}
				var input = LexicalFeatureCoverage.profile(f.load(), f.root).inputs().getFirst();
				int n = xml ? 40000 : 40001;
				var expected = new Progress(1, n, n, n - 40000, 40000);
				var units = input.units();
				var stress = input.features().get("stress");
				if (
					!expected.equals(input.progress()) ||
					(xml ? units.entry() : units.analysis()) != 40000 ||
					units.form() != (xml ? 80000 : 40000) ||
					units.spelling() != (xml ? 3 : 2) ||
					stress.observed() != (xml ? 50000 : 10000) ||
					stress.missing() != 30000
				) {
					throw new AssertionError(input);
				}
				System.out.println(name + " " + units.form() + " " + units.spelling());
			}
		} finally {
			try (var paths = Files.walk(root)) {
				for (var file : paths.sorted(Comparator.reverseOrder()).toList()) {
					Files.delete(file);
				}
			}
		}
	}
}
