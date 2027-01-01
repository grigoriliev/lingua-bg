package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Limits;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Options;
import java.nio.file.Files;
import java.util.Comparator;

/** Repeated padded spellings with examples under 32 MiB. */
public class InventoryHeapCheck {
	public static void main(String[] args) throws Exception {
		var root = Files.createTempDirectory("inventory");
		try {
			var f = ProjectionHeapCheck.generate(root.resolve("rows"), false);
			f.authorize(f.collection.getAsJsonArray("inputs").get(0).getAsJsonObject(), "one");
			var options = new Options(true, new Limits(100, 16384, 1, 16384));
			var r = LexicalInventoryComparison.compare(f.load(), f.root, options);
			var role = r.inputs().getFirst().roles().getFirst();
			long n = role.counts().marked() + role.counts().unmarked();
			long keys = role.rules().getFirst().size();
			if (n != 40000 || keys != 2) throw new AssertionError();
			System.out.println(n + " " + keys);
		} finally {
			try (var paths = Files.walk(root)) {
				for (var file : paths.sorted(Comparator.reverseOrder()).toList()) {
					Files.delete(file);
				}
			}
		}
	}
}
