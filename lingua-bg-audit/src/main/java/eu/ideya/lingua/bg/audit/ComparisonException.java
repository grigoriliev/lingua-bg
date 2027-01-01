package eu.ideya.lingua.bg.audit;

/** A failed comparison or bundle check. Only a bounded reason code is exposed. */
public final class ComparisonException extends Exception {
	ComparisonException(String code) {
		super(code, null, false, false);
	}

	/** The same reason printed by the command on operational failure. */
	public String code() { return getMessage(); }
}
