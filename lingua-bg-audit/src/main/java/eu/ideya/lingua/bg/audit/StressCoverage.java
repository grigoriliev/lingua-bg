package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.TextFormatOptions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Counts supplied stress on Bulgarian form occurrences, preserving duplicates. */
public final class StressCoverage {
	private StressCoverage() {}

	public enum Format { TEXT, HUNSPELL_DIC }

	/**
	 * Count one caller-authorized local file with automatic container detection.
	 * Supply exact nonempty member names outermost first, one per archive and
	 * none for compression. The list is copied. Audit closes all opened files.
	 * This operation makes no collection review or rights checks.
	 *
	 * @throws NullPointerException for null arguments or members
	 * @throws IllegalArgumentException for an empty member name
	 * @throws StressException with INPUT_IO, SELECTION_FAILED or RECORD_FAILED
	 *     if file checks, traversal or decoding fail
	 */
	public static Summary count(
		Path input, Format format, List<String> members
	) throws StressException {
		Objects.requireNonNull(input);
		Objects.requireNonNull(format);
		var d = ContainerOptions.DEFAULT;
		var options = new ContainerOptions(
			d.outer(), d.maxDepth(), d.maxEntries(), d.maxBytes(), members
		);
		try {
			LocalFiles.regular(input);
		} catch (IOException | RuntimeException e) {
			throw new StressException("INPUT_IO");
		}
		var counts = new StressCounts();
		new StressInput(format, options, TextFormatOptions.DEFAULT).visit(input, counts);
		return counts.summary();
	}

	/**
	 * Count only reviewed bg form projections under a trusted, stationary local root.
	 * Select a text line, dictionary word, TSV column or XML texts. Each TSV header
	 * counts once. Each selected XML string counts once, including empty strings.
	 * Each call checks PROCESS and TRANSFORM in memory without record evidence,
	 * verifies all whole artifacts before decoding and checks them again after.
	 * Audit closes all files it opens and returns only totals. The caller owns
	 * the stream used to load the collection. A prior receipt grants no access.
	 *
	 * @throws NullPointerException for a null collection or root
	 * @throws StressException on review, verification, selection or record failure
	 */
	public static Summary count(SourceCollection collection, Path root) throws StressException {
		Objects.requireNonNull(collection);
		Objects.requireNonNull(root);
		var attempt = UUID.randomUUID();
		try {
			var reviews = new ReviewBindings(attempt, root);
			reviews.preflightForms(collection);
			var files = new ArrayList<ArtifactPass>();
			for (var entry : collection.inputs()) {
				files.add(ArtifactPass.measure(attempt, reviews, entry));
			}

			var counts = new StressCounts();
			for (int i = 0; i < files.size(); i++) {
				var input = reviews.forms(collection.inputs().get(i));
				var file = files.get(i);
				file.stable(attempt);
				try {
					input.visit(file, counts);
				} finally {
					file.stable(attempt);
				}
			}
			recheck(attempt, reviews, collection, files);
			return counts.summary();
		} catch (VerificationException e) {
			throw new StressException(e.code());
		}
	}

	static void recheck(
		UUID attempt, ReviewBindings reviews, SourceCollection collection, List<ArtifactPass> files
	) throws VerificationException {
		for (var entry : collection.inputs()) ArtifactPass.measure(attempt, reviews, entry);
		for (var file : files) file.stable(attempt);
	}

	/** Unreduced marked/eligible pair with a positive denominator. */
	public record Fraction(long numerator, long denominator) {
		public Fraction {
			if (numerator < 0 || numerator > denominator || denominator <= 0) {
				throw new IllegalArgumentException();
			}
		}

		@Override
		public String toString() {
			return numerator + "/" + denominator;
		}
	}

	/**
	 * Every record is marked, unmarked or in exactly one exclusion category.
	 * Multiple counts marked occurrences with at least two stress positions.
	 */
	public record Summary(
		long payloads,
		long records,
		long marked,
		long unmarked,
		long multiple,
		long headers,
		long layout,
		long phrases,
		long standaloneGraveI,
		long malformed,
		long other
	) {
		public Summary {
			if (payloads < 0 || multiple < 0 || multiple > marked) {
				throw new IllegalArgumentException();
			}
			long remaining = records;
			for (long value : new long[] {
				marked, unmarked, headers, layout, phrases, standaloneGraveI, malformed, other
			}) {
				if (value < 0 || value > remaining) throw new IllegalArgumentException();
				remaining -= value;
			}
			if (remaining != 0) throw new IllegalArgumentException();
		}

		public long eligible() {
			return marked + unmarked;
		}

		/** @return the exact fraction, empty only when no occurrence was eligible */
		public Optional<Fraction> coverage() {
			if (eligible() == 0) return Optional.empty();
			return Optional.of(new Fraction(marked, eligible()));
		}
	}
}
