package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.StressCoverage.Fraction;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/** Set comparisons of reviewed Bulgarian spelling inventories in collection order. */
public final class LexicalInventoryComparison {
	private LexicalInventoryComparison() {}

	/** Safe operational failure with no original exception or partial results. */
	public static final class Failure extends Exception {
		Failure(String code) {
			super(code, null, false, false);
		}

		public String code() { return getMessage(); }
	}

	/** Compare in aggregate mode with default limits. */
	public static Result compare(SourceCollection collection, Path root) throws Failure {
		return compare(collection, root, Options.DEFAULT);
	}

	/**
	 * Compare one pinned collection under a trusted stationary local root.
	 * Audit closes all opened files. The collection load stream remains caller-owned.
	 * Counts and diagnostics are local to this invocation. Examples are for private use.
	 *
	 * @throws NullPointerException for a null argument
	 * @throws Failure on admission, integrity, decoding or output failure, or LIMIT
	 *     for counter overflow or any exceeded ceiling
	 */
	public static Result compare(
		SourceCollection collection, Path root, Options options
	) throws Failure {
		Objects.requireNonNull(collection);
		Objects.requireNonNull(root);
		Objects.requireNonNull(options);
		try (var sink = OutputStream.nullOutputStream()) {
			var result = new InventoryRun(options).compare(collection, root);
			InventoryJson.encode(result, options.limits().outputBytes(), sink);
			return result;
		} catch (VerificationException e) {
			throw new Failure(e.code());
		} catch (StressException e) {
			throw new Failure(e.code());
		} catch (ArithmeticException e) {
			throw new Failure("LIMIT");
		} catch (IOException | RuntimeException e) {
			throw new Failure("RECORD_FAILED");
		}
	}

	public enum Rule { EXACT, CORE }
	public enum Category { WHITESPACE, CASE, STRESS, BOUNDARY, MIXED_SCRIPT }
	public enum Reason { MISSING_ROLE, EMPTY_UNION }

	/** Positive ceilings for one request. Output bytes include the terminating LF. */
	public record Limits(long memberships, long textBytes, long pairRows, long outputBytes) {
		public static final Limits DEFAULT = new Limits(1_000_000, 32L << 20, 100_000, 16L << 20);

		public Limits {
			if (memberships < 1 || textBytes < 1 || pairRows < 1 || outputBytes < 1) {
				throw new IllegalArgumentException();
			}
		}
	}

	/** Examples additionally require RETAIN and TRACE for the compared roles. */
	public record Options(boolean examples, Limits limits) {
		public static final Options DEFAULT = new Options(false, Limits.DEFAULT);

		public Options {
			Objects.requireNonNull(limits);
		}
	}

	public record Counts(
		long marked, long unmarked, long multiple, long layout, long phrases,
		long standaloneGraveI, long malformed, long other
	) {}

	/** Keys absent from the preceding union for this role and rule. */
	public record Contribution(Rule rule, long size, long addedKeys) {}

	public record Selection(String role, Counts counts, List<Contribution> rules) {
		public Selection { rules = List.copyOf(rules); }
	}

	public record Input(
		String inputId, SourceIdentity source, String familyId, String credit, List<String> notices,
		boolean introducesFamily, long headers, List<Selection> roles
	) {
		public Input {
			notices = List.copyOf(notices);
			roles = List.copyOf(roles);
		}
	}

	public record Size(String role, Rule rule, long size) {}

	public record Family(String familyId, List<String> members, List<Size> sizes) {
		public Family {
			members = List.copyOf(members);
			sizes = List.copyOf(sizes);
		}
	}

	/** Jaccard is null for an empty union. */
	public record Metrics(
		long leftSize, long rightSize, long intersection, long union,
		long leftOnly, long rightOnly, Fraction jaccard
	) {}

	/** Null reason for a defined ratio. Only MISSING_ROLE has null metrics. */
	public record Pair(
		String left, String right, String role, Rule rule, Reason reason, Metrics metrics
	) {}

	public record Original(String value, List<String> inputs) {
		public Original { inputs = List.copyOf(inputs); }
	}

	public record Example(Original first, Original second) {}

	/** Examples are null in aggregate mode. */
	public record Diagnostic(String role, Category category, long groups, List<Example> examples) {
		public Diagnostic {
			if (examples != null) examples = List.copyOf(examples);
		}
	}

	public record Result(
		String collectionId, List<Input> inputs, List<Family> families, long knownFamilies,
		long unresolvedInputs, List<Pair> sourcePairs, List<Pair> familyPairs,
		List<Diagnostic> diagnostics
	) {
		public Result {
			inputs = List.copyOf(inputs);
			families = List.copyOf(families);
			sourcePairs = List.copyOf(sourcePairs);
			familyPairs = List.copyOf(familyPairs);
			diagnostics = List.copyOf(diagnostics);
		}
	}
}
