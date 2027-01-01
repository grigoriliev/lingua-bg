package eu.ideya.lingua.bg.audit;

import static java.util.Objects.requireNonNull;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Directional coverage of supplied stress patterns on Bulgarian spellings. */
public final class StressComparison {
	private StressComparison() {}

	/** Origin of the marked keys. Side identities never swap. */
	public enum Direction { A, B }

	/** All decisions with record links, or missing marked candidates only. */
	public enum Format { JSONL, TSV }

	/** One independent local selection. */
	public sealed interface Side permits Direct, Reviewed {}

	/**
	 * Caller-authorized input for the requested use. Supply bg and form or lemma.
	 * Exact, nonempty archive member names are copied in outermost-first order.
	 */
	public record Direct(
		Path input, StressCoverage.Format format, List<String> members, String language, String role
	) implements Side {
		public Direct {
			requireNonNull(input);
			requireNonNull(format);
			members = List.copyOf(members);
			if (members.contains("") || !"bg".equals(language)) {
				throw new IllegalArgumentException();
			}
			checkRole(role);
		}
	}

	/**
	 * All pinned inputs under a trusted stationary root. Use one role per side
	 * across text lines, dictionary words, TSV columns and XML texts. Each call
	 * checks grants afresh. JSON Lines links use the payload-local record including
	 * headers and a one-based subrecord for XML texts, null otherwise.
	 */
	public record Reviewed(SourceCollection collection, Path root) implements Side {
		public Reviewed {
			requireNonNull(collection);
			requireNonNull(root);
		}
	}

	static void checkRole(String role) {
		if (!"form".equals(role) && !"lemma".equals(role)) throw new IllegalArgumentException();
	}

	/** Ordered original roles. Both sides compare as A's role, even from B. */
	public record Mapping(String a, String b) {
		public Mapping {
			checkRole(a);
			checkRole(b);
		}
	}

	/** Private output in a fresh directory outside reviewed roots under a trusted parent. */
	public record Findings(Format format, Path runDirectory) {
		public Findings {
			requireNonNull(format);
			requireNonNull(runDirectory);
		}
	}

	/** Positive ceilings across both sides. Row bytes exclude the terminating LF. */
	public record Limits(
		long groups,
		long patterns,
		long spellings,
		long textBytes,
		long positions,
		long links,
		int rowBytes
	) {
		public static final Limits DEFAULT = new Limits(
			100_000, 200_000, 200_000, 16 << 20, 2_000_000, 100_000, 8 << 20
		);

		public Limits {
			if(
				groups < 1 || patterns < 1 || spellings < 1 || textBytes < 1 ||
				positions < 1 || links < 1 || rowBytes < 1
			) {
				throw new IllegalArgumentException();
			}
		}
	}

	/** Null mapping requires identical roles. Null findings requests aggregate counts only. */
	public record Request(
		Side a, Side b, Mapping mapping, Direction from, Limits limits, Findings findings
	) {
		public Request {
			requireNonNull(a);
			requireNonNull(b);
			requireNonNull(from);
			requireNonNull(limits);
		}

		Format format() { return findings == null ? null : findings.format(); }

		void checkRoles(String left, String right) throws ComparisonException {
			if (mapping == null ? !left.equals(right) : !mapping.equals(new Mapping(left, right))) {
				throw new ComparisonException("INCOMPATIBLE_ROLE");
			}
		}
	}

	/** Relationship between the origin's marked patterns and the other selection. */
	public enum Decision { ABSENT, UNMARKED_ONLY, DISJOINT, PARTIAL, COVERED }

	/** All eligible keys, including those with only unmarked occurrences. */
	public record Totals(StressCoverage.Summary occurrences, long keys, long markedKeys) {
		public Totals {
			if(
				markedKeys < 0 || markedKeys > keys ||
				markedKeys > occurrences.marked() || keys > occurrences.eligible()
			) {
				throw new IllegalArgumentException();
			}
		}
	}

	/** One decision per marked origin key, with all five counts present even when zero. */
	public record Summary(Direction from, Totals a, Totals b, Map<Decision, Long> decisions) {
		public Summary {
			requireNonNull(from);
			requireNonNull(a);
			requireNonNull(b);
			decisions = Map.copyOf(decisions);
			long remaining = (from == Direction.A ? a : b).markedKeys();
			for (var decision : Decision.values()) {
				long count = decisions.get(decision);
				if (count < 0 || count > remaining) throw new IllegalArgumentException();
				remaining -= count;
			}
			if (remaining != 0) throw new IllegalArgumentException();
		}
	}

	/**
	 * Check both selections before decoding and return totals only after all checks
	 * and any private publication succeed. Keep inputs and output parent stationary.
	 * Audit closes all files it opens. The collection loader borrows its stream.
	 *
	 * @throws ComparisonException on refusal, input failure, limit or publication failure
	 */
	public static Summary compare(Request request) throws ComparisonException {
		requireNonNull(request);
		try {
			var comparison = new Comparison(request);
			if (request.findings() != null) {
				ComparisonBundle.publish(
					comparison, EvidenceFile.CREATE, new ComparisonWriter(comparison)::write
				);
			}
			return comparison.summary;
		} catch (VerificationException e) {
			throw new ComparisonException(e.code());
		} catch (StressException e) {
			throw new ComparisonException(e.code());
		} catch (ArithmeticException e) {
			throw new ComparisonException("LIMIT");
		} catch (RuntimeException e) {
			throw new ComparisonException("INPUT_IO");
		}
	}

	/**
	 * Verify both files against the complete receipt in a trusted directory.
	 * This checks stored bytes only and grants no permission to reuse them.
	 * @throws ComparisonException with OUTPUT_IO if incomplete, altered or unreadable
	 */
	public static void recheck(Path runDirectory) throws ComparisonException {
		requireNonNull(runDirectory);
		try {
			ComparisonBundle.check(runDirectory);
		} catch (IOException | RuntimeException e) {
			throw new ComparisonException("OUTPUT_IO");
		}
	}
}
