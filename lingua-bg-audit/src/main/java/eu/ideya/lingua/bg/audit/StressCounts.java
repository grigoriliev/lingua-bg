package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.core.BulgarianStress;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import java.util.regex.Pattern;

/** Counts retain no spellings. Only an optional comparison observer collects evidence. */
final class StressCounts {
	private static final Pattern SPACE = Pattern.compile("\\p{IsWhite_Space}++");
	private static final String LETTERS =
		"абвгдежзийклмнопрстуфхцчшщъьюяАБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЬЮЯ";

	interface Observer {
		void accept(
			BulgarianStress analysis, ResourceLocation location, long record, Integer subrecord
		);
	}

	private final Observer observer;
	private final boolean trace;
	private ResourceLocation location;
	private long startRecord;

	StressCounts() {
		this(null, false);
	}

	StressCounts(Observer observer, boolean trace) {
		this.observer = observer;
		this.trace = trace;
	}

	void begin(ResourceLocation payload) {
		payload();
		if (trace) {
			location = payload;
			startRecord = records;
		}
	}

	void end() {
		location = null;
	}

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

	boolean tracing() { return trace; }

	void projected(long visits, long filtered) {
		payloads = Math.addExact(payloads, visits);
		records = Math.addExact(records, filtered);
		headers = Math.addExact(headers, filtered);
	}

	void accept(String original) {
		accept(original, location, trace ? Math.incrementExact(records - startRecord) : 0, null);
	}

	void accept(String original, ResourceLocation where, long input, Integer subrecord) {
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
		observe(BulgarianStress.analyze(original.substring(start, end)), where, input, subrecord);
	}

	private void observe(
		BulgarianStress analysis, ResourceLocation where, long input, Integer subrecord
	) {
		if (analysis.isStandaloneGraveI()) {
			standaloneGraveI++;
			return;
		} else if (!analysis.malformedMarks().isEmpty()) {
			malformed++;
		} else if (!valid(analysis.comparisonSpelling())) {
			other++;
			return;
		} else if (analysis.positions().isEmpty()) {
			unmarked++;
		} else {
			marked++;
			if (analysis.positions().size() > 1) multiple++;
		}
		if (observer != null) {
			observer.accept(analysis, where, input, subrecord);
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
