package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Blanks;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Feature;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Input;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Progress;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Units;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** One input. Only exact form keys survive the current projected record. */
final class FeatureCounts {
	private static final Pattern BLANK = Pattern.compile("\\p{IsWhite_Space}*+");
	private static final List<String> FEATURES = List.of(
		"pos", "tag", "stress", "pronunciation", "notation", "syllabification",
		"sense", "translation", "identifier", "frequency", "scale"
	);

	private final boolean xml;
	private final Set<String> targets;
	private final Map<String, Tally> annotations = new HashMap<>();
	private final StressCounts stress = new StressCounts();
	private final Set<String> spellings = new HashSet<>();
	private long bytes;
	private long parents;
	private long lemmas;
	private long blankLemmas;
	private long forms;

	FeatureCounts(boolean xml, List<String> targets) {
		this.xml = xml;
		this.targets = Set.copyOf(targets);
		for (var name : FEATURES) {
			if (targets.contains(name)) annotations.put(name, new Tally());
		}
	}

	private static final class Tally {
		long observed;
		long missing;
		long unverified;
		long conflicting;
		long inapplicable;

		Feature feature(String unit, boolean qualifier) {
			Map<String, Long> excluded = qualifier
				? Map.of("inapplicable", inapplicable) : Map.of();
			return new Feature(unit, observed, missing, unverified, conflicting, excluded);
		}
	}

	// All annotation tallies advance at most once per checked parent.
	void accept(Map<String, JsonValue> row) {
		if (!row.keySet().equals(targets)) throw new IllegalArgumentException();
		parents = Math.incrementExact(parents);
		var evidence = new HashMap<String, Evidence>();
		row.forEach((name, value) -> {
			if (xml != (value instanceof ArrayValue)) throw new IllegalArgumentException();
			var values = xml ? ((ArrayValue) value).elements() : List.of(value);
			var supplied = new Evidence();
			for (var element : values) {
				if (!(element instanceof StringValue string)) throw new IllegalArgumentException();
				var text = string.value();
				boolean blank = BLANK.matcher(text).matches();
				switch (name) {
					case "form" -> {
						stress.accept(text);
						if (!blank) form(text);
					}
					case "lemma" -> {
						if (blank) blankLemmas = Math.incrementExact(blankLemmas);
						else lemmas = Math.incrementExact(lemmas);
					}
					default -> {
						if (!blank) supplied.add(text);
					}
				}
			}
			evidence.put(name, supplied);
		});

		annotations.forEach((name, tally) -> {
			switch (name) {
				case "notation", "scale" -> {} // Counted with the base.
				case "pronunciation" -> pair(tally, evidence.get(name), "notation", evidence);
				case "frequency" -> pair(tally, evidence.get(name), "scale", evidence);
				default -> {
					if (evidence.get(name).first == null) tally.missing++;
					else tally.observed++;
				}
			}
		});
	}

	private void form(String text) {
		forms = Math.incrementExact(forms);
		if (spellings.contains(text)) return;
		long next = Math.addExact(bytes, text.getBytes(UTF_8).length);
		if (spellings.size() >= 100_000 || next > 16_777_216) throw new ArithmeticException();
		bytes = next;
		spellings.add(text);
	}

	private static final class Evidence {
		String first;
		boolean multiple;

		void add(String value) {
			if (first == null) first = value;
			else if (!first.equals(value)) multiple = true;
		}
	}

	private void pair(
		Tally base, Evidence values, String name, Map<String, Evidence> evidence
	) {
		var qualifier = annotations.get(name);
		var labels = evidence.get(name);
		boolean frequenciesConflict = name.equals("scale") && values.multiple;
		if (values.first == null) {
			base.missing++;
			if (qualifier != null) qualifier.inapplicable++;
		} else if (frequenciesConflict || labels != null && labels.multiple) {
			base.conflicting++;
			if (qualifier != null) qualifier.conflicting++;
		} else if (labels == null || labels.first == null) {
			base.unverified++;
			if (qualifier != null) qualifier.missing++;
		} else {
			base.observed++;
			qualifier.observed++;
		}
	}

	private Feature stressFeature(StressCoverage.Summary s) {
		var excluded = new LinkedHashMap<String, Long>();
		excluded.put("layout", s.layout());
		excluded.put("phrases", s.phrases());
		excluded.put("standaloneGraveI", s.standaloneGraveI());
		excluded.put("malformed", s.malformed());
		excluded.put("other", s.other());
		return new Feature("form", s.marked(), s.unmarked(), 0, 0, excluded);
	}

	Input result(String id, Progress progress) {
		if (parents != progress.accepted()) throw new IllegalArgumentException();
		boolean lemma = targets.contains("lemma");
		var units = new Units(
			xml ? null : parents, xml ? parents : null, lemma ? lemmas : null, forms,
			spellings.size(), null, null, null, null
		);
		var summary = stress.summary();
		var blanks = new Blanks(lemma ? blankLemmas : null, summary.layout());
		var features = new LinkedHashMap<String, Feature>();
		for (var name : FEATURES) {
			var tally = annotations.get(name);
			boolean qualifier = name.equals("notation") || name.equals("scale");
			Feature feature = null;
			if (name.equals("stress")) feature = stressFeature(summary);
			else if (tally != null) feature = tally.feature(xml ? "entry" : "analysis", qualifier);
			features.put(name, feature);
		}
		return new Input(id, progress, units, blanks, features);
	}
}
