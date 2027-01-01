package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Feature;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Input;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Progress;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Result;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

final class ProfileCommand {
	private ProfileCommand() {}

	static int run(String[] args) {
		if (
			args.length != 5 ||
			!args[1].equals("--collection") ||
			!args[3].equals("--root") ||
			!LocalFiles.local(args[2]) ||
			!LocalFiles.local(args[4])
		) {
			return usage();
		}
		try {
			var file = Path.of(args[2]);
			var root = Path.of(args[4]);
			LocalFiles.regular(file);
			SourceCollection collection;
			try (var stream = Files.newInputStream(file)) {
				collection = SourceCollection.load(stream);
			}
			var result = LexicalFeatureCoverage.profile(collection, root);
			System.out.writeBytes((json(result) + "\n").getBytes(UTF_8));
			return 0;
		} catch (InvalidPathException e) {
			return usage();
		} catch (SourceCollection.LoadException e) {
			return failure(e.reason().name(), null);
		} catch (LexicalFeatureCoverage.Failure e) {
			return failure(e.code(), e.progress());
		} catch (IOException | RuntimeException e) {
			return failure("INPUT_IO", null);
		}
	}

	private static int usage() {
		var line = "Usage: lingua-bg-audit profile --collection FILE --root DIR\n";
		System.err.writeBytes(line.getBytes(UTF_8));
		return 2;
	}

	private static int failure(String code, Progress progress) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("code", code);
		row.add("progress", progress == null ? JsonNull.INSTANCE : json(progress));
		row.add("unread", JsonNull.INSTANCE);
		System.err.writeBytes((row + "\n").getBytes(UTF_8));
		return 1;
	}

	static JsonObject json(Result result) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("collectionId", result.collectionId());
		var inputs = new JsonArray();
		for (var input : result.inputs()) inputs.add(json(input));
		row.add("inputs", inputs);
		return row;
	}

	private static JsonObject json(Progress p) {
		var row = new JsonObject();
		row.addProperty("payloads", p.payloads());
		row.addProperty("decoded", p.decoded());
		row.addProperty("completed", p.completed());
		row.addProperty("filtered", p.filtered());
		row.addProperty("accepted", p.accepted());
		return row;
	}

	private static JsonObject json(Input input) {
		var row = new JsonObject();
		row.addProperty("inputId", input.inputId());
		row.add("progress", json(input.progress()));
		var units = new JsonObject();
		var u = input.units();
		units.addProperty("analysis", u.analysis());
		units.addProperty("entry", u.entry());
		units.addProperty("lemma", u.lemma());
		units.addProperty("form", u.form());
		units.addProperty("spelling", u.spelling());
		units.addProperty("paradigm", u.paradigm());
		units.addProperty("multiword", u.multiword());
		units.addProperty("title", u.title());
		units.addProperty("subword", u.subword());
		row.add("units", units);
		var blanks = new JsonObject();
		blanks.addProperty("lemma", input.blanks().lemma());
		blanks.addProperty("form", input.blanks().form());
		row.add("blanks", blanks);
		var features = new JsonObject();
		input.features().forEach((name, f) ->
			features.add(name, f == null ? JsonNull.INSTANCE : json(f))
		);
		row.add("features", features);
		return row;
	}

	private static JsonObject json(Feature f) {
		var row = new JsonObject();
		row.addProperty("unit", f.unit());
		row.addProperty("eligible", f.eligible());
		row.addProperty("observed", f.observed());
		row.addProperty("missing", f.missing());
		row.addProperty("unverified", f.unverified());
		row.addProperty("conflicting", f.conflicting());
		var excluded = new JsonObject();
		f.excluded().forEach(excluded::addProperty);
		row.add("excluded", excluded);
		return row;
	}
}
