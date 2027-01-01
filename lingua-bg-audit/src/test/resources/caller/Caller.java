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
import eu.ideya.lingua.bg.audit.LinguaBGAudit;
import eu.ideya.lingua.bg.audit.SourceCollection;
import eu.ideya.lingua.bg.audit.SourceVerification;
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
