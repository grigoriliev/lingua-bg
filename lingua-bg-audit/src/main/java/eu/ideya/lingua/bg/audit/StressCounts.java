package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.core.BulgarianStress;
import java.util.regex.Pattern;

/** One synchronous accumulator per request. No spellings survive delivery. */
final class StressCounts {
	private static final Pattern SPACE = Pattern.compile("\\p{IsWhite_Space}++");
	private static final String LETTERS =
		"абвгдежзийклмнопрстуфхцчшщъьюяАБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЬЮЯ";

	private long payloads;
	private long records;
	private long marked;
	private long unmarked;
	private long multiple;
	private long headers;
	private long layout;
	private long phrases;
	private long standaloneGraveI;
	private long malformed;
	private long other;

	long payloads() { return payloads; }

	void payload() {
		payloads = Math.incrementExact(payloads);
	}

	// All disposition counts (including multiple) are bounded by checked records.
	void header() {
		records = Math.incrementExact(records);
		headers++;
	}

	void accept(String original) {
		records = Math.incrementExact(records);
		var spaces = SPACE.matcher(original);
		int start = spaces.lookingAt() ? spaces.end() : 0;
		if (start == original.length()) {
			layout++;
			return;
		}
		int end = original.length();
		if (spaces.find(start)) {
			if (spaces.end() < end) {
				phrases++;
				return;
			}
			end = spaces.start();
		}
		observe(BulgarianStress.analyze(original.substring(start, end)));
	}

	private void observe(BulgarianStress analysis) {
		if (analysis.isStandaloneGraveI()) {
			standaloneGraveI++;
		} else if (!analysis.malformedMarks().isEmpty()) {
			malformed++;
		} else if (!valid(analysis.comparisonSpelling())) {
			other++;
		} else if (analysis.positions().isEmpty()) {
			unmarked++;
		} else {
			marked++;
			if (analysis.positions().size() > 1) multiple++;
		}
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

	StressCoverage.Summary summary() {
		return new StressCoverage.Summary(
			payloads, records, marked, unmarked, multiple, headers, layout, phrases,
			standaloneGraveI, malformed, other
		);
	}
}
