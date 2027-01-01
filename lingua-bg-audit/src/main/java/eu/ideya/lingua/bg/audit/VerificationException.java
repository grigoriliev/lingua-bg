package eu.ideya.lingua.bg.audit;

import java.util.UUID;

/** Bounded refusal for a verification or recheck. No original exception or private data. */
public final class VerificationException extends Exception {
	private final UUID attemptId;

	VerificationException(UUID attemptId, String code) {
		super(code, null, false, false);
		this.attemptId = attemptId;
	}

	public UUID attemptId() { return attemptId; }
	public String code() { return getMessage(); }
}
