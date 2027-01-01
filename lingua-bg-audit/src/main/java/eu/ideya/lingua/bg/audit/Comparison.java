package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.StressComparison.Direction.A;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.B;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.JSONL;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.TSV;
import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.StressComparison.Decision;
import eu.ideya.lingua.bg.audit.StressComparison.Direction;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import eu.ideya.lingua.bg.audit.StressComparison.Summary;
import eu.ideya.lingua.bg.audit.StressComparison.Totals;
import eu.ideya.lingua.bg.core.BulgarianStress.MalformedMark;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;

/** Per-request state. Language and common role are constant across the two vocabularies. */
final class Comparison {
	final Request request;
	final ComparisonInputs inputs;
	final Vocabulary a;
	final Vocabulary b;
	final Vocabulary origin;
	final Summary summary;

	private long groups;
	private long patterns;
	private long spellings;
	private long text;
	private long positions;
	private long links;

	Comparison(Request request) throws VerificationException, ComparisonException, StressException {
		this.request = request;
		inputs = new ComparisonInputs(request);
		a = new Vocabulary(A, inputs.a);
		b = new Vocabulary(B, inputs.b);
		inputs.recheck();
		origin = request.from() == A ? a : b;
		var target = request.from() == A ? b : a;
		var counts = new EnumMap<Decision, Long>(Decision.class);
		for (var decision : Decision.values()) counts.put(decision, 0L);
		origin.words.forEach((key, group) -> {
			if (group.marked()) {
				group.decision = group.compare(target.words.get(key));
				counts.merge(group.decision, 1L, Math::addExact);
			}
		});
		summary = new Summary(request.from(), a.totals(), b.totals(), counts);
	}

	static long charge(long used, long amount, long limit) {
		long next = Math.addExact(used, amount);
		if (next > limit) throw new ArithmeticException();
		return next;
	}

	private void text(String value) {
		text = charge(text, value.getBytes(UTF_8).length, request.limits().textBytes());
	}

	private void positions(int count) {
		positions = charge(positions, count, request.limits().positions());
	}

	record Layer(String kind, long position) {}
	record Link(int input, List<Layer> layers, long record, Integer subrecord, String candidate) {}
	record Review(List<MalformedMark> marks, Support support) {}

	static final class Support {
		long count;
		final List<Link> links = new ArrayList<>();
	}

	static final class Group {
		final TreeMap<List<Integer>, Support> variants = new TreeMap<>(Group::order);
		final TreeSet<String> candidates = new TreeSet<>();
		Decision decision;

		private static int order(List<Integer> x, List<Integer> y) {
			for (int i = 0; i < Math.min(x.size(), y.size()); i++) {
				int result = Integer.compare(x.get(i), y.get(i));
				if (result != 0) return result;
			}
			return Integer.compare(x.size(), y.size());
		}

		boolean marked() { return !variants.lastKey().isEmpty(); }

		Decision compare(Group target) {
			if (target == null) return Decision.ABSENT;
			if (!target.marked()) return Decision.UNMARKED_ONLY;
			boolean shared = false;
			boolean missing = false;
			for (var pattern : variants.keySet()) {
				if (pattern.isEmpty()) continue;
				if (target.variants.containsKey(pattern)) shared = true;
				else missing = true;
			}
			if (!shared) return Decision.DISJOINT;
			return missing ? Decision.PARTIAL : Decision.COVERED;
		}
	}

	final class Vocabulary implements StressCounts.Observer {
		final Direction side;
		final TreeMap<String, Group> words = new TreeMap<>();
		final TreeMap<String, Review> reviews = new TreeMap<>();
		final StressCounts counts = new StressCounts(this, request.format() == JSONL);
		private int input;

		Vocabulary(
			Direction side, ComparisonInputs.Selection selection
		) throws StressException, VerificationException {
			this.side = side;
			selection.visit(counts, ordinal -> input = ordinal);
		}

		Totals totals() {
			long marked = words.values().stream().filter(Group::marked).count();
			return new Totals(counts.summary(), words.size(), marked);
		}

		private void group(String key) {
			groups = charge(groups, 1, request.limits().groups());
			text(key);
		}

		@Override
		public void accept(
			Candidate value, ResourceLocation location, long record, Integer subrecord
		) {
			if (!value.eligible() && value.disposition() != Candidate.Disposition.MALFORMED) return;
			var analysis = value.analysis();
			String candidate = value.trimmed();
			Support support;
			if (!analysis.malformedMarks().isEmpty()) {
				if (request.format() != JSONL) return;
				support = reviews.computeIfAbsent(candidate, key -> {
					group(key);
					positions(analysis.malformedMarks().size());
					return new Review(analysis.malformedMarks(), new Support());
				}).support();
			} else {
				var word = words.computeIfAbsent(value.core(), key -> {
					group(key);
					return new Group();
				});
				support = word.variants.computeIfAbsent(analysis.positions(), pattern -> {
					patterns = charge(patterns, 1, request.limits().patterns());
					positions(pattern.size());
					return new Support();
				});
				if(
					request.format() == TSV && side == request.from() &&
					!analysis.positions().isEmpty() && !word.candidates.contains(candidate)
				) {
					spellings = charge(spellings, 1, request.limits().spellings());
					text(candidate);
					word.candidates.add(candidate);
				}
			}
			support.count = Math.incrementExact(support.count);
			if (request.format() == JSONL) {
				links = charge(links, 1, request.limits().links());
				text(candidate);
				positions(location.steps().size());
				var layers = location.steps().stream()
					.map(step -> new Layer(step.layer().name(), step.position())).toList();
				support.links.add(new Link(input, layers, record, subrecord, candidate));
			}
		}
	}
}
