package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.core.BulgarianStress;
import java.util.regex.Pattern;

/** One transient selection. Analysis is absent for layout and phrases. */
record Candidate(String raw, String trimmed, Disposition disposition, BulgarianStress analysis) {
	enum Disposition { LAYOUT, PHRASE, GRAVE_I, MALFORMED, OTHER, UNMARKED, MARKED }

	private static final Pattern SPACE = Pattern.compile("\\p{IsWhite_Space}++");
	private static final String LETTERS =
		"абвгдежзийклмнопрстуфхцчшщъьюяАБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЬЮЯ";

	boolean eligible() {
		return disposition == Disposition.MARKED || disposition == Disposition.UNMARKED;
	}

	String core() {
		return analysis.comparisonSpelling();
	}

	static Candidate classify(String raw) {
		var spaces = SPACE.matcher(raw);
		int start = spaces.lookingAt() ? spaces.end() : 0;
		if (start == raw.length()) return new Candidate(raw, "", Disposition.LAYOUT, null);
		int end = raw.length();
		boolean phrase = false;
		while (spaces.find()) {
			if (spaces.end() == end) end = spaces.start();
			else phrase = true;
		}
		var trimmed = raw.substring(start, end);
		if (phrase) return new Candidate(raw, trimmed, Disposition.PHRASE, null);
		var analysis = BulgarianStress.analyze(trimmed);
		Disposition disposition;
		if (analysis.isStandaloneGraveI()) disposition = Disposition.GRAVE_I;
		else if (!analysis.malformedMarks().isEmpty()) disposition = Disposition.MALFORMED;
		else if (!valid(analysis.comparisonSpelling())) disposition = Disposition.OTHER;
		else if (analysis.positions().isEmpty()) disposition = Disposition.UNMARKED;
		else disposition = Disposition.MARKED;
		return new Candidate(raw, trimmed, disposition, analysis);
	}

	private static boolean valid(String spelling) {
		boolean attached = false;
		for (int i = 0; i < spelling.length();) {
			int cp = spelling.codePointAt(i);
			i += Character.charCount(cp);
			if (LETTERS.indexOf(cp) >= 0) {
				attached = true;
			} else if (!attached) {
				return false;
			} else if (cp == '-') {
				attached = false;
			} else {
				switch (Character.getType(cp)) {
					case Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK,
						Character.ENCLOSING_MARK -> {}
					default -> { return false; }
				}
			}
		}
		return attached;
	}
}
