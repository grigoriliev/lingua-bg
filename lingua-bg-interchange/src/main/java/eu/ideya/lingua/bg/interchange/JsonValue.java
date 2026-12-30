package eu.ideya.lingua.bg.interchange;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An immutable JSON value. Constructors reject Java nulls, unpaired surrogates
 * and invalid number tokens. Strings and member names retain their exact spelling.
 */
public sealed interface JsonValue {
	/** Members in the iteration order of the supplied map. Missing keys return Java null. */
	record ObjectValue(Map<String, JsonValue> members) implements JsonValue {
		public ObjectValue {
			var copy = new LinkedHashMap<String, JsonValue>();
			members.forEach((name, value) -> {
				validate(name);
				if(copy.putIfAbsent(name, Objects.requireNonNull(value)) != null) {
					throw new IllegalArgumentException("Duplicate name");
				}
			});
			members = Collections.unmodifiableMap(copy);
		}
	}

	/** Ordered elements, including repetitions. */
	record ArrayValue(List<JsonValue> elements) implements JsonValue {
		public ArrayValue {
			elements = List.copyOf(elements);
		}
	}

	/** Decoded text, without JSON quotes or escaping. */
	record StringValue(String value) implements JsonValue {
		public StringValue {
			validate(value);
		}
	}

	/** A complete JSON number, preserving up to 512 ASCII characters verbatim. */
	record NumberValue(String token) implements JsonValue {
		static final int MAX_LENGTH = 512;
		private static final Pattern NUMBER = Pattern.compile(
			"-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?"
		);

		public NumberValue {
			if(token.length() > MAX_LENGTH || !NUMBER.matcher(token).matches()) {
				throw new IllegalArgumentException("Invalid JSON number");
			}
		}
	}

	/** A JSON true or false literal. */
	record BooleanValue(boolean value) implements JsonValue {}

	/** An explicit JSON null. */
	enum NullValue implements JsonValue { INSTANCE }

	private static void validate(String text) {
		for(int i = 0; i < text.length(); i++) {
			if(!Character.isSurrogate(text.charAt(i))) continue;
			if(!Character.isSupplementaryCodePoint(text.codePointAt(i))) {
				throw new IllegalArgumentException("Unpaired surrogate");
			}
			i++;
		}
	}
}
