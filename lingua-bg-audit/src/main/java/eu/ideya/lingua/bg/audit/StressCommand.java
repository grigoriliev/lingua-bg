package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;

final class StressCommand {
	private static final String USAGE = "Usage: lingua-bg-audit stress " +
		"(--input FILE --format FORMAT [--member NAME]... | --collection FILE --root DIR)\n";

	private StressCommand() {}

	static int run(String[] args) {
		try {
			if (args.length < 5 || args.length % 2 == 0 || !LocalFiles.local(args[2])) {
				return usage();
			}
			var file = Path.of(args[2]);
			Summary summary;
			if (args[1].equals("--input") && args[3].equals("--format")) {
				var format = switch (args[4]) {
					case "text" -> Format.TEXT;
					case "hunspell-dic" -> Format.HUNSPELL_DIC;
					default -> null;
				};
				if (format == null) return usage();
				var members = new ArrayList<String>();
				for (int i = 5; i < args.length; i += 2) {
					if (!args[i].equals("--member") || args[i + 1].isEmpty()) return usage();
					members.add(args[i + 1]);
				}
				summary = StressCoverage.count(file, format, members);
			} else if (
				args.length == 5 &&
				args[1].equals("--collection") &&
				args[3].equals("--root") &&
				LocalFiles.local(args[4])
			) {
				var root = Path.of(args[4]);
				LocalFiles.regular(file);
				SourceCollection collection;
				try (var stream = Files.newInputStream(file)) {
					collection = SourceCollection.load(stream);
				}
				summary = StressCoverage.count(collection, root);
			} else {
				return usage();
			}
			System.out.writeBytes((json(summary) + "\n").getBytes(UTF_8));
			return 0;
		} catch (InvalidPathException e) {
			return usage();
		} catch (StressException e) {
			return failure(e.code());
		} catch (SourceCollection.LoadException e) {
			return failure(e.reason().name());
		} catch (IOException | RuntimeException e) {
			return failure("INPUT_IO");
		}
	}

	private static int usage() {
		System.err.writeBytes(USAGE.getBytes(UTF_8));
		return 2;
	}

	private static int failure(String code) {
		System.err.writeBytes((code + "\n").getBytes(UTF_8));
		return 1;
	}

	private static JsonObject json(Summary s) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("payloads", s.payloads());
		row.addProperty("records", s.records());
		row.addProperty("eligible", s.eligible());
		row.addProperty("marked", s.marked());
		row.addProperty("unmarked", s.unmarked());
		row.addProperty("multiple", s.multiple());
		row.addProperty("headers", s.headers());
		row.addProperty("layout", s.layout());
		row.addProperty("phrases", s.phrases());
		row.addProperty("standaloneGraveI", s.standaloneGraveI());
		row.addProperty("malformed", s.malformed());
		row.addProperty("other", s.other());
		row.addProperty("coverage", s.coverage().map(Object::toString).orElse(null));
		return row;
	}
}
