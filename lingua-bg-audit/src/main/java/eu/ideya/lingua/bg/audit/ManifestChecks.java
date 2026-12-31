package eu.ideya.lingua.bg.audit;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

final class ManifestChecks {
	private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,127}");

	private ManifestChecks() {}

	static void require(boolean valid) {
		if (!valid) {
			throw new IllegalArgumentException("INVALID_MANIFEST");
		}
	}

	static void token(String value) {
		require(TOKEN.matcher(value).matches());
	}

	static void text(String value) {
		require(!value.isBlank());
		unicode(value);
	}

	static void unicode(String value) {
		require(value.codePoints().noneMatch(
			c -> Character.isISOControl(c) || Character.getType(c) == Character.SURROGATE
		));
	}

	static <T> List<T> unique(List<T> values) {
		var copy = List.copyOf(values);
		require(new HashSet<>(copy).size() == copy.size());
		return copy;
	}

	static Set<String> fields(Set<String> values) {
		var copy = Set.copyOf(values);
		require(!copy.isEmpty());
		copy.forEach(ManifestChecks::token);
		return copy;
	}
}
