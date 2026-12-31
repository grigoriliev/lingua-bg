package eu.ideya.lingua.bg.audit;

/** A refusal or execution failure with no input, causes, suppression or stack trace. */
public final class ScopeViolation extends Exception {
	public enum Reason {
		SOURCE_MISMATCH, LAYER_UNRESOLVED, REVIEW_REQUIRED,
		PERMISSION_UNRESOLVED, PERMISSION_DENIED, OBLIGATIONS_UNMET,
		LANGUAGE_FORBIDDEN, FIELD_FORBIDDEN, EVIDENCE_FORBIDDEN, LIMIT, EXECUTION_FAILED
	}

	private final Reason reason;

	ScopeViolation(Reason reason) {
		super(reason.name(), null, false, false);
		this.reason = reason;
	}

	public Reason reason() {
		return reason;
	}
}
