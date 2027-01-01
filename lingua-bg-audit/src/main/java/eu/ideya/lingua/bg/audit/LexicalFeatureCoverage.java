package eu.ideya.lingua.bg.audit;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Aggregate evidence supplied by reviewed Bulgarian TSV analyses and XML entries. */
public final class LexicalFeatureCoverage {
	private LexicalFeatureCoverage() {}

	/** Only a safe code and, when available, the failing extraction's terminal counters. */
	public static final class Failure extends Exception {
		private final Progress progress;

		Failure(String code, Progress progress) {
			super(code, null, false, false);
			this.progress = progress;
		}

		public String code() { return getMessage(); }

		/** Null without a trusted failure report. The unread remainder is always unknown. */
		public Progress progress() { return progress; }
	}

	/**
	 * Profile a reviewed collection under a trusted, stationary local root.
	 * Requires PROCESS and TRANSFORM in memory for all mapped fields, without record
	 * evidence. Each call checks all pins and whole artifacts independently. Audit
	 * closes its files and private sinks. The caller owns the collection load stream.
	 * No lexical inventory or partial results are returned.
	 *
	 * @throws NullPointerException for a null collection or root
	 * @throws Failure on review, verification, selection, decoding or reconciliation errors,
	 *     or LIMIT above 100000 distinct spellings or 16777216 distinct UTF-8 bytes per input
	 */
	public static Result profile(SourceCollection collection, Path root) throws Failure {
		Objects.requireNonNull(collection);
		Objects.requireNonNull(root);
		var attempt = UUID.randomUUID();
		try {
			var reviews = new ReviewBindings(attempt, root);
			reviews.preflight(collection, ReviewBindings.Use.PROFILE);
			var files = new ArrayList<ArtifactPass>();
			for (var entry : collection.inputs()) {
				files.add(ArtifactPass.measure(attempt, reviews, entry));
			}
			var results = new ArrayList<Input>();
			for (int i = 0; i < files.size(); i++) {
				var entry = collection.inputs().get(i);
				var input = reviews.features(entry);
				var file = files.get(i);
				file.stable(attempt);
				try {
					var counts = new FeatureCounts(input.xml(), entry.fields());
					var run = new FeatureRun(file, input.header(), counts);
					results.add(run.visit(entry.id(), input));
				} finally {
					file.stable(attempt);
				}
			}
			StressCoverage.recheck(attempt, reviews, collection, files);
			return new Result(collection.id(), results);
		} catch (VerificationException e) {
			throw new Failure(e.code(), null);
		}
	}

	/** One extraction. A failed transform can leave a decoded record incomplete. */
	public record Progress(
		long payloads, long decoded, long completed, long filtered, long accepted
	) {
		public Progress {
			if (
				payloads < 0 || decoded < completed || completed < 0 || filtered < 0 ||
				filtered > completed || accepted != completed - filtered
			) {
				throw new IllegalArgumentException();
			}
		}
	}

	/** Null means unmeasured. Lemma and form count nonblank occurrences, spelling exact keys. */
	public record Units(
		Long analysis, Long entry, Long lemma, long form, long spelling,
		Long paradigm, Long multiword, Long title, Long subword
	) {}

	/** Empty or Unicode White_Space selections. Lemma is null when unmapped. */
	public record Blanks(Long lemma, long form) {}

	/** Evidence per parent or form. Exclusions lie outside the four eligible dispositions. */
	public record Feature(
		String unit, long observed, long missing, long unverified, long conflicting,
		Map<String, Long> excluded
	) {
		public Feature {
			excluded = Collections.unmodifiableMap(new LinkedHashMap<>(excluded));
		}

		public long eligible() {
			return Math.addExact(
				Math.addExact(observed, missing), Math.addExact(unverified, conflicting)
			);
		}
	}

	/** All feature names in report order. A null value means the feature was unmeasured. */
	public record Input(
		String inputId, Progress progress, Units units, Blanks blanks, Map<String, Feature> features
	) {
		public Input {
			features = Collections.unmodifiableMap(new LinkedHashMap<>(features));
		}
	}

	/** Immutable totals in declaration order. */
	public record Result(String collectionId, List<Input> inputs) {
		public Result {
			inputs = List.copyOf(inputs);
		}
	}
}
