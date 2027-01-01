package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.InventoryBudget.Keys;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Contribution;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Counts;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Diagnostic;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Family;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Input;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Metrics;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Options;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Pair;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Reason;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Result;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Rule;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Selection;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Size;
import eu.ideya.lingua.bg.audit.StressCoverage.Fraction;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class InventoryRun {
	private static final List<String> ROLES = List.of("form", "lemma");
	private final InventoryBudget budget;
	private final Options options;
	private final Map<String, InventoryDiagnostics> diagnostics = new HashMap<>();
	private final Map<String, Keys> running = new HashMap<>();

	InventoryRun(Options options) {
		this.options = options;
		budget = new InventoryBudget(options.limits());
	}

	private final class Inventory {
		final String id;
		final Map<String, Keys> roles = new LinkedHashMap<>();
		final List<String> members = new ArrayList<>();

		Inventory(String id) { this.id = id; }

		Keys keys(String role) {
			return roles.computeIfAbsent(role, _ -> budget.new Keys());
		}

		Family family() {
			var sizes = new ArrayList<Size>();
			for (var role : ROLES) {
				var keys = roles.get(role);
				if (keys == null) continue;
				sizes.add(new Size(role, Rule.EXACT, keys.exact.size()));
				sizes.add(new Size(role, Rule.CORE, keys.core.size()));
			}
			return new Family(id, members, sizes);
		}
	}

	Result compare(
		SourceCollection collection, Path root
	) throws VerificationException, StressException {
		var reader = new InventoryReader(collection, root, options.examples());
		var sources = new ArrayList<Inventory>();
		var known = new LinkedHashMap<String, Inventory>();
		long unresolved = 0;
		for (var entry : collection.inputs()) {
			var credit = reader.credits.get(sources.size());
			var source = new Inventory(entry.id());
			sources.add(source);
			for (var role : ROLES) {
				if (entry.fields().contains(role)) source.keys(role);
			}
			if (credit.familyId().equals("unknown")) {
				unresolved = Math.incrementExact(unresolved);
			} else {
				var family = known.computeIfAbsent(credit.familyId(), Inventory::new);
				family.members.add(entry.id());
				source.roles.keySet().forEach(family::keys);
			}
		}
		var families = List.copyOf(known.values());
		reserve(sources);
		reserve(families);
		var inputs = new ArrayList<Input>();
		for (var source : sources) {
			int index = inputs.size();
			var credit = reader.credits.get(index);
			var family = known.get(credit.familyId());
			var counts = new LinkedHashMap<String, StressCounts>();
			source.roles.forEach((role, keys) -> {
				var groups = diagnostics.computeIfAbsent(role,
					_ -> new InventoryDiagnostics(budget, options.examples()));
				counts.put(role, new StressCounts((value, _, _, _) -> {
					keys.accept(value);
					groups.accept(source.id, value);
				}, false));
			});
			long headers = reader.read(index, counts);
			var selections = new ArrayList<Selection>();
			source.roles.forEach((role, keys) -> {
				if (family != null) family.keys(role).merge(keys);
				selections.add(selection(role, keys, counts.get(role).summary()));
			});
			boolean first = family != null && family.members.getFirst().equals(source.id);
			inputs.add(new Input(
				source.id, credit.source(), credit.familyId(), credit.credit(), credit.notices(),
				first, headers, selections
			));
		}
		var rows = new ArrayList<Diagnostic>();
		for (var role : ROLES) {
			if (diagnostics.containsKey(role)) rows.addAll(diagnostics.get(role).results(role));
		}
		var result = new Result(
			collection.id(), inputs, families.stream().map(Inventory::family).toList(),
			families.size(), unresolved, pairs(sources), pairs(families), rows
		);
		reader.recheck();
		return result;
	}

	private Selection selection(String role, Keys keys, StressCoverage.Summary s) {
		var counts = new Counts(
			s.marked(), s.unmarked(), s.multiple(), s.layout(), s.phrases(),
			s.standaloneGraveI(), s.malformed(), s.other()
		);
		var all = running.computeIfAbsent(role, _ -> budget.new Keys());
		long exact = all.exact.size();
		long core = all.core.size();
		all.merge(keys);
		return new Selection(role, counts, List.of(
			new Contribution(Rule.EXACT, keys.exact.size(), all.exact.size() - exact),
			new Contribution(Rule.CORE, keys.core.size(), all.core.size() - core)
		));
	}

	// Two rules per unordered pair, excluding only pairs where neither maps the role.
	private void reserve(List<Inventory> level) {
		long n = level.size();
		for (var role : ROLES) {
			long absent = level.stream().filter(i -> !i.roles.containsKey(role)).count();
			budget.pairs(Math.multiplyExact(n, n - 1) - Math.multiplyExact(absent, absent - 1));
		}
	}

	private static List<Pair> pairs(List<Inventory> level) {
		var rows = new ArrayList<Pair>();
		for (int i = 0; i < level.size(); i++) {
			var a = level.get(i);
			for (int j = i + 1; j < level.size(); j++) {
				var b = level.get(j);
				for (var role : ROLES) {
					var x = a.roles.get(role);
					var y = b.roles.get(role);
					if (x == null && y == null) continue;
					if (x == null || y == null) {
						for (var rule : Rule.values()) {
							rows.add(new Pair(a.id, b.id, role, rule, Reason.MISSING_ROLE, null));
						}
					} else {
						rows.add(pair(a.id, b.id, role, Rule.EXACT, x.exact, y.exact));
						rows.add(pair(a.id, b.id, role, Rule.CORE, x.core, y.core));
					}
				}
			}
		}
		return rows;
	}

	private static Pair pair(
		String left, String right, String role, Rule rule, Set<String> a, Set<String> b
	) {
		long x = a.size();
		long y = b.size();
		var small = x <= y ? a : b;
		var large = x <= y ? b : a;
		long common = small.stream().filter(large::contains).count();
		long union = Math.addExact(x, y - common);
		var fraction = union == 0 ? null : new Fraction(common, union);
		var metrics = new Metrics(x, y, common, union, x - common, y - common, fraction);
		return new Pair(left, right, role, rule, union == 0 ? Reason.EMPTY_UNION : null, metrics);
	}
}
