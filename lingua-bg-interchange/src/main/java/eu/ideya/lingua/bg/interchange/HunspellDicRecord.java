package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

/**
 * One dictionary line. Factories parse a line or throw IllegalArgumentException.
 * Writers also check directly constructed records against their raw spelling and position.
 */
public sealed interface HunspellDicRecord {
	/** @return the original line without its terminator */
	String raw();

	/** Approximate entry count. The raw digits may include leading zeros. */
	record Count(String raw, long estimate) implements HunspellDicRecord {
		public Count { requireNonNull(raw); }
	}

	/** Empty or horizontal whitespace only. */
	record Blank(String raw) implements HunspellDicRecord {
		public Blank { requireNonNull(raw); }
	}

	/** Decoded word with nullable opaque flags and morphology. */
	record Entry(String raw, String word, String flags, String morphology)
		implements HunspellDicRecord {
		public Entry {
			requireNonNull(raw);
			requireNonNull(word);
		}
	}

	/** Parse the required first line, preserving leading zeros. */
	static Count count(String digits) {
		return new Count(digits, HunspellSyntax.count(digits));
	}

	/** Parse an entry line, including an all-digit word. */
	static Entry entry(String raw) {
		return HunspellSyntax.entry(raw);
	}

	/** Escape word slashes and use a tab for morphology. Reject ambiguous combinations. */
	static Entry entry(String word, String flags, String morphology) {
		String raw = word.replace("/", "\\/") + (flags == null ? "" : "/" + flags)
			+ (morphology == null ? "" : "\t" + morphology);
		var requested = new Entry(raw, word, flags, morphology);
		if(!entry(raw).equals(requested)) throw new IllegalArgumentException();
		return requested;
	}
}
