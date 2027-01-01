package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ResourceLocation;

/** Counts retain no spellings. Only an optional comparison observer collects evidence. */
final class StressCounts {
	interface Observer {
		void accept(
			Candidate candidate, ResourceLocation location, long record, Integer subrecord
		);
	}

	private final Observer observer;
	private final boolean trace;
	private ResourceLocation location;
	private long startRecord;
	private boolean limit;

	boolean exceededLimit() { return limit; }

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
		try {
			count(original, where, input, subrecord);
		} catch (ArithmeticException e) {
			// Projection writers may wrap callback failures.
			limit = true;
			throw e;
		}
	}

	private void count(String original, ResourceLocation where, long input, Integer subrecord) {
		records = Math.incrementExact(records);
		var candidate = Candidate.classify(original);
		switch (candidate.disposition()) {
			case LAYOUT -> layout++;
			case PHRASE -> phrases++;
			case GRAVE_I -> standaloneGraveI++;
			case MALFORMED -> malformed++;
			case OTHER -> other++;
			case UNMARKED -> unmarked++;
			case MARKED -> {
				marked++;
				if (candidate.analysis().positions().size() > 1) multiple++;
			}
		}
		if (observer != null) observer.accept(candidate, where, input, subrecord);
	}

	StressCoverage.Summary summary() {
		return new StressCoverage.Summary(
			payloads, records, marked, unmarked, multiple, headers, layout, phrases,
			standaloneGraveI, malformed, other
		);
	}
}
