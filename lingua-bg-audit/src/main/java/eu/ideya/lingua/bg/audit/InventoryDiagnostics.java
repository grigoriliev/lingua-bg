package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Category;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Diagnostic;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Example;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Original;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** One role across all inputs. Each fold starts from the same trimmed observation. */
final class InventoryDiagnostics {
	private static final Pattern BREAK = Pattern.compile("[\\p{IsWhite_Space}-]++");
	private static final String LATIN = "aeopcxAEOPCX";
	private static final String CYRILLIC = "аеорсхАЕОРСХ";

	private static final class Group {
		final Map<String, String> variants = new HashMap<>();
		boolean qualifies;
	}

	private final InventoryBudget budget;
	private final Map<Category, Map<String, Group>> groups = new EnumMap<>(Category.class);
	private final Map<String, Set<String>> support;

	InventoryDiagnostics(InventoryBudget budget, boolean examples) {
		this.budget = budget;
		support = examples ? new HashMap<>() : null;
		for (var category : Category.values()) groups.put(category, new TreeMap<>());
	}

	void accept(String id, Candidate candidate) {
		var text = candidate.trimmed();
		if (text.isEmpty()) return;
		if (candidate.eligible()) {
			group(Category.WHITESPACE, text, candidate, true, id);
			group(Category.CASE, text.toLowerCase(Locale.ROOT), candidate, true, id);
			boolean marked = candidate.disposition() == Candidate.Disposition.MARKED;
			group(Category.STRESS, candidate.core(), candidate, marked, id);
		}
		var joined = BREAK.matcher(text).replaceAll("");
		boolean changed = !joined.equals(text);
		if (changed ? Candidate.classify(joined).eligible() : candidate.eligible()) {
			group(Category.BOUNDARY, joined, candidate, changed, id);
		}
		var mapped = mapLetters(text);
		if (mapped.equals(text)) {
			if (candidate.eligible()) group(Category.MIXED_SCRIPT, text, candidate, false, id);
		} else if (Candidate.classify(mapped).eligible()) {
			boolean mixed = text.codePoints().anyMatch(cp ->
				Character.isLetter(cp) && Character.UnicodeScript.of(cp) ==
					Character.UnicodeScript.CYRILLIC
			);
			group(Category.MIXED_SCRIPT, mapped, candidate, mixed, id);
		}
	}

	private static String mapLetters(String text) {
		for (int i = 0; i < LATIN.length(); i++) {
			text = text.replace(LATIN.charAt(i), CYRILLIC.charAt(i));
		}
		return text;
	}

	private void group(
		Category category, String key, Candidate value, boolean qualifies, String id
	) {
		var group = groups.get(category).computeIfAbsent(key, k -> {
			budget.store(k);
			return new Group();
		});
		group.qualifies |= qualifies;
		var raw = value.raw();
		var variant = category == Category.WHITESPACE ? raw : value.trimmed();
		if (!group.variants.containsKey(variant)) {
			budget.store(variant);
			group.variants.put(variant, support == null ? variant : raw);
		}
		if (support == null) return;
		var ids = support.computeIfAbsent(raw, k -> {
			budget.store(k);
			return new LinkedHashSet<>();
		});
		if (ids.add(id)) budget.membership();
		group.variants.merge(variant, raw, (a, b) -> a.compareTo(b) < 0 ? a : b);
	}

	private Original original(String raw) {
		return new Original(raw, List.copyOf(support.get(raw)));
	}

	List<Diagnostic> results(String role) {
		var rows = new ArrayList<Diagnostic>();
		groups.forEach((category, buckets) -> {
			var examples = support == null ? null : new ArrayList<Example>();
			long count = 0;
			for (var group : buckets.values()) {
				if (!group.qualifies || group.variants.size() < 2) continue;
				count = Math.incrementExact(count);
				if (examples != null) {
					var pair = group.variants.values().stream().sorted().limit(2).toList();
					examples.add(new Example(original(pair.getFirst()), original(pair.getLast())));
				}
			}
			rows.add(new Diagnostic(role, category, count, examples));
		});
		return rows;
	}
}
