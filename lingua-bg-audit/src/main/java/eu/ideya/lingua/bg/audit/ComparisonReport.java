package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.ComparisonInputs.Selection;
import eu.ideya.lingua.bg.audit.StressComparison.Decision;
import eu.ideya.lingua.bg.audit.StressComparison.Reviewed;
import eu.ideya.lingua.bg.audit.StressComparison.Summary;
import eu.ideya.lingua.bg.audit.StressComparison.Totals;

/** Only public mapping labels, pins and aggregates leave the comparison. */
final class ComparisonReport {
	private ComparisonReport() {}

	private static JsonObject totals(Totals totals) {
		var row = StressCommand.json(totals.occurrences());
		row.addProperty("keys", totals.keys());
		row.addProperty("markedKeys", totals.markedKeys());
		return row;
	}

	static JsonObject summary(Summary summary) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("from", summary.from().name());
		row.add("a", totals(summary.a()));
		row.add("b", totals(summary.b()));
		var decisions = new JsonObject();
		for (var decision : Decision.values()) {
			decisions.addProperty(decision.name(), summary.decisions().get(decision));
		}
		row.add("decisions", decisions);
		return row;
	}

	private static JsonObject policy(Comparison c) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("policyVersion", 1);
		row.addProperty("language", "bg");
		row.addProperty("from", c.request.from().name());
		row.addProperty("mode", c.request.format().name());
		row.addProperty("roleA", c.inputs.a.role);
		row.addProperty("roleB", c.inputs.b.role);
		row.addProperty("mapping", c.request.mapping() == null ? null :
			c.inputs.a.role + "=" + c.inputs.b.role);
		return row;
	}

	private static void legacy(JsonObject config, StressInput input) {
		var reader = input.settings();
		var container = input.container();
		config.addProperty("format", input.format().name());
		config.addProperty("encoding", "UTF-8");
		config.addProperty("stripInitialBom", reader.stripInitialBom());
		config.addProperty("maxRecordBytes", reader.maxRecordBytes());
		config.addProperty("maxFields", reader.maxFields());
		config.addProperty("outer", container.outer().name());
		var members = new JsonArray();
		container.members().forEach(members::add);
		config.add("members", members);
		config.addProperty("maxDepth", container.maxDepth());
		config.addProperty("maxEntries", container.maxEntries());
		config.addProperty("maxBytes", container.maxBytes());
	}

	private static String configuration(
		Comparison c, Selection side, WordInput input, int index
	) {
		var config = policy(c);
		var limits = c.request.limits();
		config.addProperty("role", side.role);
		switch (input) {
			case StressInput legacy -> legacy(config, legacy);
			case ProjectedInput projection -> {
				config.addProperty("format", projection.xml() ? "XML" : "TSV");
				config.addProperty("extractionConfigSha256", side.extractionHashes.get(index));
			}
		}
		config.addProperty("groups", limits.groups());
		config.addProperty("patterns", limits.patterns());
		config.addProperty("spellings", limits.spellings());
		config.addProperty("textBytes", limits.textBytes());
		config.addProperty("positions", limits.positions());
		config.addProperty("links", limits.links());
		config.addProperty("rowBytes", limits.rowBytes());
		return Fingerprint.hash(config.toString().getBytes(UTF_8));
	}

	private static JsonArray inputs(Comparison c, Selection side) throws VerificationException {
		var inputs = new JsonArray();
		for (int i = 0; i < side.files.size(); i++) {
			var input = new JsonObject();
			var settings = side.settings(i);
			var file = side.files.get(i).fingerprint();
			input.addProperty("input", i + 1);
			input.addProperty("bytes", file.bytes());
			input.addProperty("sha256", file.sha256());
			input.addProperty("configurationSha256", configuration(c, side, settings, i));
			if (side.side instanceof Reviewed r) {
				var entry = r.collection().inputs().get(i);
				var mapping = side.reviews.mapping(entry);
				input.addProperty("authority", "reviewed");
				input.addProperty("scopeVersion", SourceManifest.VERSION);
				input.addProperty("collectionSha256", r.collection().sha256());
				input.addProperty("manifestSha256", entry.manifest().sha256());
				input.addProperty("profileSha256", entry.profile().sha256());
				input.addProperty("profile", mapping.id());
				input.addProperty("profileVersion", mapping.version());
			} else {
				input.addProperty("authority", "caller");
				input.addProperty("profile", switch (((StressInput) settings).format()) {
					case TEXT -> "line";
					case HUNSPELL_DIC -> "word";
				});
				input.addProperty("profileVersion", "1");
			}
			inputs.add(input);
		}
		return inputs;
	}

	static JsonObject report(
		Comparison c, long rows, Fingerprint data
	) throws VerificationException {
		var report = policy(c);
		report.add("a", inputs(c, c.inputs.a));
		report.add("b", inputs(c, c.inputs.b));
		report.add("summary", summary(c.summary));
		report.addProperty("findingsRows", rows);
		report.addProperty("findingsBytes", data.bytes());
		report.addProperty("findingsSha256", data.sha256());
		return report;
	}
}
