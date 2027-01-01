package caller;

import static eu.ideya.lingua.bg.audit.AuditCategory.CORE;
import static eu.ideya.lingua.bg.audit.AuditCategory.LINT;
import static eu.ideya.lingua.bg.audit.AuditCategory.METRIC;
import static eu.ideya.lingua.bg.audit.AuditCategory.STRUCTURAL;

import eu.ideya.lingua.bg.audit.Audit;
import eu.ideya.lingua.bg.audit.AuditCategory;
import eu.ideya.lingua.bg.audit.AuditId;
import eu.ideya.lingua.bg.audit.AuditRegistry;
import eu.ideya.lingua.bg.audit.AuditResult;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison;
import eu.ideya.lingua.bg.audit.LinguaBGAudit;
import eu.ideya.lingua.bg.audit.SourceCollection;
import eu.ideya.lingua.bg.audit.SourceVerification;
import eu.ideya.lingua.bg.audit.StressComparison;
import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressCoverage;
import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Caller {
	private record Example(
		AuditId id, AuditCategory category, String description, Map<String, Number> metrics
	) implements Audit<String> {
		@Override
		public AuditResult run(String input) {
			metrics.put("length", input.length());
			return new AuditResult(metrics);
		}
	}

	public static void main(String[] args) throws Exception {
		try (var stream = Files.newInputStream(Path.of("inventory.json"))) {
			var collection = SourceCollection.load(stream);
			var result = LexicalInventoryComparison.compare(collection, Path.of("inventory"));
			var pairs = result.sourcePairs();
			assert pairs.getFirst().metrics().jaccard().toString().equals("2/8");
			assert pairs.getLast().metrics().jaccard().toString().equals("4/6");
			assert result.knownFamilies() == 2;
		}
		var root = Path.of("features");
		try (var stream = Files.newInputStream(root.resolve("collection.json"))) {
			var result = LexicalFeatureCoverage.profile(SourceCollection.load(stream), root);
			var rows = result.inputs().getFirst();
			assert rows.units().analysis() == 2;
			assert rows.units().spelling() == 1;
			assert result.inputs().getLast().units().form() == 2;
		} catch (LexicalFeatureCoverage.Failure e) {
			throw new AssertionError(e.code());
		}
		try (var input = Files.newInputStream(Path.of("forms.json"))) {
			var summary = StressCoverage.count(SourceCollection.load(input), Path.of("forms"));
			assert summary.equals(new Summary(2, 12, 8, 3, 0, 1, 0, 0, 0, 0, 0));
			assert summary.coverage().orElseThrow().toString().equals("8/11");
		}
		try (var input = Files.newInputStream(Path.of("projected.json"))) {
			var summary = StressCoverage.count(SourceCollection.load(input), Path.of("projected"));
			assert summary.equals(new Summary(2, 5, 3, 1, 0, 1, 0, 0, 0, 0, 0));
			assert summary.coverage().orElseThrow().toString().equals("3/4");
		}
		var left = new Direct(Path.of("words.txt"), Format.TEXT, List.of(), "bg", "form");
		var right = new Direct(Path.of("bg.dic"), Format.HUNSPELL_DIC, List.of(), "bg", "form");
		var output = new StressComparison.Findings(StressComparison.Format.TSV, Path.of("missing"));
		var comparison = StressComparison.compare(new StressComparison.Request(
			left, right, null, StressComparison.Direction.A, StressComparison.Limits.DEFAULT, output
		));
		assert comparison.decisions().get(StressComparison.Decision.ABSENT) == 1;
		StressComparison.recheck(output.runDirectory());
		var a = new Summary(1, 6, 5, 1, 0, 0, 0, 0, 0, 0, 0);
		var b = new Summary(1, 6, 3, 2, 0, 1, 0, 0, 0, 0, 0);
		assert StressCoverage.count(Path.of("words.txt"), Format.TEXT, List.of()).equals(a);
		assert StressCoverage.count(Path.of("bg.dic"), Format.HUNSPELL_DIC, List.of()).equals(b);
		assert StressCoverage.count(
			Path.of("A.zip"), Format.TEXT, List.of("words.txt")
		).equals(a);
		assert StressCoverage.count(
			Path.of("B.zip"), Format.HUNSPELL_DIC, List.of("bg.dic")
		).equals(b);
		assert a.coverage().orElseThrow().toString().equals("5/6");
		assert b.coverage().orElseThrow().toString().equals("3/5");
		try (var input = Files.newInputStream(Path.of("side.json"))) {
			var collection = SourceCollection.load(input);
			var run = Path.of("caller-run");
			var receipt = SourceVerification.verify(collection, Path.of("tree"), run);
			assert receipt.payloads() == 1;
			assert receipt.equals(SourceVerification.check(run));
		}
		assert LinguaBGAudit.APP_NAME.equals("lingua-bg-audit");
		assert LinguaBGAudit.APP_VERSION.equals("0.1.0-SNAPSHOT");
		var module = Audit.class.getModule();
		assert module.isNamed() == Caller.class.getModule().isNamed();
		if (module.isNamed()) {
			var exports = module.getDescriptor().exports();
			assert exports.size() == 1;
			var api = exports.iterator().next();
			assert !api.isQualified() && api.source().equals("eu.ideya.lingua.bg.audit");
		}

		var metrics = new HashMap<String, Number>();
		Audit<String> first = new Example(new AuditId("x"), METRIC, "length", metrics);
		var second = new Example(new AuditId("y"), LINT, "lint", new HashMap<>());
		var third = new Example(new AuditId("x"), METRIC, "other", new HashMap<>());
		AuditRegistry registry = () -> List.of(first, second, third);
		assert registry.stream().toList().equals(List.of(first, second, third));
		assert registry.getByCategory(METRIC).stream().toList().equals(List.of(first, third));
		assert registry.getByCategory(LINT).stream().toList().equals(List.of(second));
		assert registry.getByCategory(CORE).isEmpty();
		assert registry.getByCategory(STRUCTURAL).isEmpty();
		assert registry.getAuditByID("x").orElseThrow() == first;
		assert registry.getAuditByID("X").isEmpty();
		assert registry.getAuditByID(" x").isEmpty();

		assert first.id().getName().equals("x");
		assert first.category() == METRIC;
		assert first.description().equals("length");
		AuditResult result = first.run("книга");
		assert result.getMetrics() == metrics;
		assert result.getMetrics().get("length").equals(5);
		metrics.put("length", 7);
		assert result.getMetrics().get("length").equals(7);
	}
}
