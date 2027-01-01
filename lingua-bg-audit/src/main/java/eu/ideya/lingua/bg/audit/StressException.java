package eu.ideya.lingua.bg.audit;

/** An unsuccessful count. Only the bounded failure code is exposed. */
public final class StressException extends Exception {
	StressException(String code) {
		super(code, null, false, false);
	}

	public String code() {
		return getMessage();
	}
}
