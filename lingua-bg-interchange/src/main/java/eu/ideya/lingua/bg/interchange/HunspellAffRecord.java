package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

/**
 * One affix line. Factories parse a line or throw IllegalArgumentException.
 * Writers check all fields and class membership against the original text.
 */
public sealed interface HunspellAffRecord {
	/** @return the original line without its terminator */
	String raw();

	/** Empty or horizontal whitespace only. */
	record Blank(String raw) implements HunspellAffRecord {
		public Blank { requireNonNull(raw); }
	}

	/** Full-line comment including indentation. */
	record Comment(String raw) implements HunspellAffRecord {
		public Comment { requireNonNull(raw); }
	}

	/** Ordinary directive with a nullable argument tail. */
	record Directive(String raw, String directive, String arguments) implements HunspellAffRecord {
		public Directive {
			requireNonNull(raw);
			requireNonNull(directive);
		}
	}

	/** Prefix or suffix class with literal count digits and cross-product marker. */
	record ClassHeader(
		String raw,
		String directive,
		String arguments,
		String flag,
		String crossProduct,
		String count
	) implements HunspellAffRecord {
		public ClassHeader {
			requireNonNull(raw);
			requireNonNull(directive);
			requireNonNull(arguments);
			requireNonNull(flag);
			requireNonNull(crossProduct);
			requireNonNull(count);
		}
	}

	/** Literal rule tokens with nullable condition and morphology. */
	record Rule(
		String raw,
		String directive,
		String arguments,
		String flag,
		String strip,
		String add,
		String condition,
		String morphology
	) implements HunspellAffRecord {
		public Rule {
			requireNonNull(raw);
			requireNonNull(directive);
			requireNonNull(arguments);
			requireNonNull(flag);
			requireNonNull(strip);
			requireNonNull(add);
		}
	}

	/** Parse a line outside a rule block, including layout and extensions. */
	static HunspellAffRecord line(String raw) {
		return HunspellSyntax.affix(raw, false);
	}

	/** Parse an explicit PFX or SFX class header. */
	static ClassHeader header(String raw) {
		if(line(raw) instanceof ClassHeader header) return header;
		throw new IllegalArgumentException();
	}

	/** Parse a rule in isolation. Its enclosing class determines membership. */
	static Rule rule(String raw) {
		if(HunspellSyntax.affix(raw, true) instanceof Rule rule) return rule;
		throw new IllegalArgumentException();
	}
}
