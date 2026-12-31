package eu.ideya.lingua.bg.audit;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Missing permission keys mean unresolved. Field limits can only narrow the ceiling. */
public record UsagePolicy(
	Map<Operation, Boolean> permissions,
	String language,
	Set<String> allowedFields,
	Map<Operation, Set<String>> operationFields,
	Evidence evidence
) {
	public enum Operation { PROCESS, TRANSFORM, RETAIN, COMPARE, TRACE, EXPORT, REDISTRIBUTE }

	public record Evidence(boolean order, boolean identifiers, boolean positions) {
		public static final Evidence NONE = new Evidence(false, false, false);
		public static final Evidence RECORD_LINKS = new Evidence(true, true, true);
	}

	public UsagePolicy {
		permissions = Map.copyOf(permissions);
		ManifestChecks.token(language);
		allowedFields = ManifestChecks.fields(allowedFields);
		var copy = new EnumMap<Operation, Set<String>>(Operation.class);
		for (var entry : operationFields.entrySet()) {
			var fields = ManifestChecks.fields(entry.getValue());
			ManifestChecks.require(allowedFields.containsAll(fields));
			copy.put(entry.getKey(), fields);
		}
		operationFields = Map.copyOf(copy);
		Objects.requireNonNull(evidence);
	}

	Set<String> limit(Operation operation) {
		return operationFields.getOrDefault(operation, allowedFields);
	}
}
