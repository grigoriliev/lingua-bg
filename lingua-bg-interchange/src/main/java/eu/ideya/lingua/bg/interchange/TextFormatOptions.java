package eu.ideya.lingua.bg.interchange;

/**
 * Limits apply independently to each logical record on input and output.
 * {@link ContainerOptions} separately limits traversal across payloads.
 *
 * @param stripInitialBom remove one initial U+FEFF before parsing each input
 * @param maxRecordBytes positive UTF-8 byte limit including delimiters, quoting and embedded
 *                       newlines, excluding the terminator and any stripped marker
 * @param maxFields positive field limit per row (text has one field)
 */
public record TextFormatOptions(boolean stripInitialBom, int maxRecordBytes, int maxFields) {
	/** Preserve the marker and allow 8 MiB and 65,536 fields per record. */
	public static final TextFormatOptions DEFAULT = new TextFormatOptions(false, 8 << 20, 65_536);

	/** @throws IllegalArgumentException if either limit is nonpositive */
	public TextFormatOptions {
		if(maxRecordBytes < 1 || maxFields < 1) {
			throw new IllegalArgumentException("Record limits must be positive");
		}
	}
}
