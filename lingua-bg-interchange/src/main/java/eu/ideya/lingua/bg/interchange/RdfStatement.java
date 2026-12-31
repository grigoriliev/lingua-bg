package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

import java.net.URI;
import java.util.IllformedLocaleException;
import java.util.Locale;
import java.util.regex.Pattern;

/** An RDF 1.1 statement. A null graph denotes the default graph. */
public record RdfStatement(Resource subject, Iri predicate, Term object, Resource graph) {
	public RdfStatement {
		requireNonNull(subject);
		requireNonNull(predicate);
		requireNonNull(object);
	}

	public RdfStatement(Resource subject, Iri predicate, Term object) {
		this(subject, predicate, object, null);
	}

	/** Object position. */
	public sealed interface Term permits Resource, Literal {}

	/** Subject or named graph position. */
	public sealed interface Resource extends Term permits Iri, Blank {}

	/** Absolute, case-sensitive IRI with its original spelling. */
	public record Iri(String value) implements Resource {
		public Iri {
			checkUnicode(value);
			try {
				if(!URI.create(value).isAbsolute()) throw new IllegalArgumentException();
			} catch(IllegalArgumentException ex) {
				throw new IllegalArgumentException("Expected absolute IRI");
			}
		}
	}

	/** Identity shared by the blank nodes of one document. */
	public static final class Scope {
		public Scope() {}
	}

	/** Document-local identifier without the blank node marker. */
	public record Blank(Scope scope, String local) implements Resource {
		// RDF 1.1 BLANK_NODE_LABEL, without "_:".
		private static final String FIRST = "a-zA-Z0-9_\u00c0-\u00d6\u00d8-\u00f6"
			+ "\u00f8-\u02ff\u0370-\u037d\u037f-\u1fff"
			+ "\u200c\u200d\u2070-\u218f\u2c00-\u2fef\u3001-\ud7ff"
			+ "\uf900-\ufdcf\ufdf0-\ufffd\\x{10000}-\\x{effff}";
		private static final Pattern LABEL = Pattern.compile(
			"[" + FIRST + "][" + FIRST + ".\u00b7\u0300-\u036f\u203f-\u2040-]*"
		);

		public Blank {
			requireNonNull(scope);
			if(local.endsWith(".") || !LABEL.matcher(local).matches()) {
				throw new IllegalArgumentException("Invalid blank node label");
			}
		}

		String label(long ordinal) {
			return "b" + ordinal + "_" + local;
		}
	}

	/** The lexical value is never converted to a Java numeric or calendar value. */
	public record Literal(String value, Iri datatype, String language) implements Term {
		public static final Iri STRING = new Iri("http://www.w3.org/2001/XMLSchema#string");
		public static final Iri LANG_STRING = new Iri(
			"http://www.w3.org/1999/02/22-rdf-syntax-ns#langString"
		);

		public Literal(String value) {
			this(value, STRING, null);
		}

		public Literal {
			checkUnicode(value);
			if(requireNonNull(datatype).equals(LANG_STRING) != (language != null)) {
				throw new IllegalArgumentException("Inconsistent language and datatype");
			}
			if(language != null) {
				try {
					if(language.isEmpty()) throw new IllegalArgumentException();
					new Locale.Builder().setLanguageTag(language);
				} catch(IllformedLocaleException ex) {
					throw new IllegalArgumentException("Invalid language tag");
				}
				language = language.toLowerCase(Locale.ROOT);
			}
		}
	}

	private static void checkUnicode(String value) {
		if(value.codePoints().anyMatch(c -> c >= 0xd800 && c <= 0xdfff)) {
			throw new IllegalArgumentException("Invalid Unicode");
		}
	}
}
