package eu.ideya.lingua.bg.interchange;

import java.util.Objects;

/**
 * Independent limits for each input or output record.
 * @param mode record boundary for JSON documents, ignored for JSON Lines
 * @param maxRecordBytes positive UTF-8 byte budget including syntax and escapes,
 *                       excluding line terminators or the outer array and its separators
 * @param maxDepth maximum nested containers per record (1 through 256).
 *                 Scalars have depth zero. The framing array is excluded.
 */
public record JsonFormatOptions(Mode mode, int maxRecordBytes, int maxDepth) {
	/** One complete root value or one record per direct element of a required array. */
	public enum Mode { DOCUMENT, ARRAY_ELEMENTS }

	/** One document, 8 MiB per record and 128 levels of nesting. */
	public static final JsonFormatOptions DEFAULT = new JsonFormatOptions(
		Mode.DOCUMENT, 8 << 20, 128
	);

	/** @throws IllegalArgumentException if a limit is out of range */
	public JsonFormatOptions {
		Objects.requireNonNull(mode);
		if(maxRecordBytes < 1 || maxDepth < 1 || maxDepth > 256) {
			throw new IllegalArgumentException("Invalid JSON limits");
		}
	}
}
