package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/** A built-in codec failure. The diagnostic omits record contents. */
public final class RecordFormatException extends IOException {
	/** Invalid UTF-8 or UTF-16, malformed CSV, unsupported field content or a record limit. */
	public enum Reason { ENCODING, SYNTAX, UNREPRESENTABLE, LIMIT }

	private final String formatId;
	private final long recordNumber;
	private final Reason reason;

	RecordFormatException(String formatId, long recordNumber, Reason reason) {
		super(formatId + " record " + recordNumber + ": " + reason);
		this.formatId = formatId;
		this.recordNumber = recordNumber;
		this.reason = reason;
	}

	/** @return the identifier of the failing format */
	public String formatId() {
		return formatId;
	}

	/** @return the one-based logical record in this read or output session */
	public long recordNumber() {
		return recordNumber;
	}

	/** @return the category of the failure */
	public Reason reason() {
		return reason;
	}
}
