package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Failure;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Input;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.JsonValue;
import java.io.IOException;
import java.util.Map;

final class FeatureRun extends ProjectionEvidence {
	private final FeatureCounts counts;
	private boolean limit;

	FeatureRun(ArtifactPass file, boolean header, FeatureCounts counts) {
		super(file, Mode.SUMMARY, header);
		this.counts = counts;
	}

	@Override
	void accept(Map<String, JsonValue> row) {
		try {
			counts.accept(row);
		} catch (ArithmeticException e) {
			// A writer may wrap the exception before returning to Audit.
			limit = true;
			throw e;
		}
	}

	Input visit(String id, ReviewBindings.Features input) throws Failure {
		try {
			var s = extract(input.profile(), input.container());
			return counts.result(id, progress(s));
		} catch (ArithmeticException e) {
			throw new Failure("LIMIT", failureProgress);
		} catch (IOException | RuntimeException e) {
			throw new Failure(limit ? "LIMIT" : failure, failureProgress);
		}
	}
}
