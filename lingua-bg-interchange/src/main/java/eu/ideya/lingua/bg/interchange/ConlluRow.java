package eu.ideya.lingua.bg.interchange;

import java.util.List;
import java.util.Objects;

/**
 * Ten non-null, literal CoNLL-U columns. Underscores and annotation separators
 * have no special representation. Only ID syntax is checked at construction.
 */
public record ConlluRow(
	String id,
	String form,
	String lemma,
	String upos,
	String xpos,
	String feats,
	String head,
	String deprel,
	String deps,
	String misc
) {
	/** Structural role of the row in its sentence. */
	public enum Kind { WORD, MULTIWORD_TOKEN, EMPTY_NODE }

	/** @throws IllegalArgumentException for a malformed ID or integer overflow */
	public ConlluRow {
		Objects.requireNonNull(id);
		Objects.requireNonNull(form);
		Objects.requireNonNull(lemma);
		Objects.requireNonNull(upos);
		Objects.requireNonNull(xpos);
		Objects.requireNonNull(feats);
		Objects.requireNonNull(head);
		Objects.requireNonNull(deprel);
		Objects.requireNonNull(deps);
		Objects.requireNonNull(misc);
		if(id.length() > 21) throw new IllegalArgumentException("Invalid CoNLL-U ID");
		int split = Math.max(id.indexOf('.'), id.indexOf('-'));
		int first = decimal(split < 0 ? id : id.substring(0, split));
		if(
			first < 0 ||
			first == 0 && id.indexOf('.') < 0 ||
			split >= 0 && decimal(id.substring(split + 1)) <= 0
		) {
			throw new IllegalArgumentException("Invalid CoNLL-U ID");
		}
	}

	/** @return the kind encoded by the original ID spelling */
	public Kind kind() {
		if(id.indexOf('.') >= 0) return Kind.EMPTY_NODE;
		return id.indexOf('-') >= 0 ? Kind.MULTIWORD_TOKEN : Kind.WORD;
	}

	List<String> fields() {
		return List.of(id, form, lemma, upos, xpos, feats, head, deprel, deps, misc);
	}

	// Negative means invalid. Avoid exceptions that include caller data.
	static int decimal(String value) {
		if(value.isEmpty() || value.length() > 10) return -1;
		if(value.length() > 1 && value.startsWith("0")) return -1;
		long result = 0;
		for(int i = 0; i < value.length(); i++) {
			int digit = value.charAt(i) - '0';
			if(digit < 0 || digit > 9) return -1;
			result = result * 10 + digit;
		}
		return result > Integer.MAX_VALUE ? -1 : (int)result;
	}
}
