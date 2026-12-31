package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.EXPORT;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.PROCESS;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.REDISTRIBUTE;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.RETAIN;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.TRACE;

import eu.ideya.lingua.bg.audit.ScopeViolation.Reason;
import eu.ideya.lingua.bg.audit.UsagePolicy.Evidence;
import eu.ideya.lingua.bg.audit.UsagePolicy.Operation;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Preflight for one trusted declaration. No data or destination is opened by a check. */
public final class ScopeValidator {
	private ScopeValidator() {}

	/** Persistent includes scratch. Sharing implies export. Carry all obligations. */
	public record Destination(
		String id,
		boolean persistent,
		boolean outgoing,
		boolean shared,
		boolean carriesCredit,
		boolean carriesNotices
	) {
		public static final Destination MEMORY =
			new Destination("memory", false, false, false, false, false);

		public Destination {
			ManifestChecks.token(id);
		}
	}

	/** Include every input field used by each operation. Use RECORD_LINKS for any record link. */
	public record Request(
		SourceIdentity identity,
		String language,
		Map<Operation, Set<String>> uses,
		Evidence evidence,
		Destination destination
	) {
		public Request {
			Objects.requireNonNull(identity);
			ManifestChecks.token(language);
			Objects.requireNonNull(evidence);
			Objects.requireNonNull(destination);
			var copy = new EnumMap<Operation, Set<String>>(Operation.class);
			uses.forEach((op, fields) -> copy.put(op, ManifestChecks.fields(fields)));
			if (copy.isEmpty()) {
				throw new IllegalArgumentException("Missing operation");
			}
			uses = Map.copyOf(copy);
		}
	}

	/** Approval is specific to this request. The manifest retains the review and obligations. */
	public static final class Authorization {
		private final SourceManifest manifest;
		private final Request request;
		private final Map<String, Set<Operation>> operations;

		private Authorization(
			SourceManifest manifest, Request request, Map<Operation, Set<String>> uses
		) {
			this.manifest = manifest;
			this.request = request;
			var fields = new HashMap<String, Set<Operation>>();
			uses.forEach((op, names) -> {
				for (String name : names) {
					fields.computeIfAbsent(name, k -> EnumSet.noneOf(Operation.class)).add(op);
				}
			});
			fields.replaceAll((name, ops) -> Set.copyOf(ops));
			operations = Map.copyOf(fields);
		}

		public SourceManifest manifest() {
			return manifest;
		}

		public int policyVersion() {
			return SourceManifest.VERSION;
		}

		public Request request() {
			return request;
		}

		/** Applicable uses by field, including implicit prerequisites. */
		public Map<String, Set<Operation>> operations() {
			return operations;
		}
	}

	static void baseline(SourceManifest manifest) throws ScopeViolation {
		if (manifest.identity().layer().status() != SourceLayer.Status.RESOLVED) {
			throw new ScopeViolation(Reason.LAYER_UNRESOLVED);
		}
		var rights = manifest.rights();
		if (
			rights.status() != SourceManifest.Rights.Status.REVIEWED ||
			rights.reviewReference().orElse("").isBlank()
		) {
			throw new ScopeViolation(Reason.REVIEW_REQUIRED);
		}
		permission(manifest.policy(), PROCESS);
	}

	static void permission(UsagePolicy policy, Operation op) throws ScopeViolation {
		Boolean grant = policy.permissions().get(op);
		if (grant == null) {
			throw new ScopeViolation(Reason.PERMISSION_UNRESOLVED);
		}
		if (!grant) {
			throw new ScopeViolation(Reason.PERMISSION_DENIED);
		}
	}

	private static Map<Operation, Set<String>> required(Request request) {
		var uses = new EnumMap<>(request.uses());
		var fields = new HashSet<String>();
		uses.values().forEach(fields::addAll);
		uses.put(PROCESS, fields);
		var sink = request.destination();
		if (sink.persistent()) {
			uses.put(RETAIN, fields);
		}
		if (sink.shared()) {
			uses.put(REDISTRIBUTE, fields);
		}
		if (sink.outgoing() || sink.shared()) {
			uses.put(EXPORT, fields);
		} else if (uses.containsKey(REDISTRIBUTE)) {
			var exported = new HashSet<>(uses.getOrDefault(EXPORT, Set.of()));
			exported.addAll(uses.get(REDISTRIBUTE));
			uses.put(EXPORT, exported);
		}
		if (!request.evidence().equals(Evidence.NONE)) {
			uses.put(TRACE, fields);
		}
		return uses;
	}

	/** Checks all requested and implied uses before issuing a field-specific authorization. */
	public static Authorization check(
		SourceManifest manifest, Request request
	) throws ScopeViolation {
		if (!manifest.identity().equals(request.identity())) {
			throw new ScopeViolation(Reason.SOURCE_MISMATCH);
		}
		baseline(manifest);
		var policy = manifest.policy();
		var uses = required(request);
		for (var op : uses.keySet()) {
			permission(policy, op);
		}
		var sink = request.destination();
		boolean missingNotices = !manifest.rights().notices().isEmpty() && !sink.carriesNotices();
		if (uses.containsKey(EXPORT) && (!sink.carriesCredit() || missingNotices)) {
			throw new ScopeViolation(Reason.OBLIGATIONS_UNMET);
		}
		if (!policy.language().equals(request.language())) {
			throw new ScopeViolation(Reason.LANGUAGE_FORBIDDEN);
		}
		for (var entry : uses.entrySet()) {
			if (!policy.limit(entry.getKey()).containsAll(entry.getValue())) {
				throw new ScopeViolation(Reason.FIELD_FORBIDDEN);
			}
		}
		var need = request.evidence();
		var allow = policy.evidence();
		if (
			need.order() && !allow.order() ||
			need.identifiers() && !allow.identifiers() ||
			need.positions() && !allow.positions()
		) {
			throw new ScopeViolation(Reason.EVIDENCE_FORBIDDEN);
		}
		return new Authorization(manifest, request, uses);
	}
}
