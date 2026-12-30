package eu.ideya.lingua.bg.interchange;

import java.util.List;

/**
 * An ordered CSV or TSV row. Empty strings and repeated fields are significant.
 *
 * @param fields one or more non-null strings, copied into an immutable list
 */
public record DelimitedRow(List<String> fields) {
	/** @throws IllegalArgumentException if there are no fields */
	public DelimitedRow {
		fields = List.copyOf(fields);
		if(fields.isEmpty()) throw new IllegalArgumentException("Expected at least one field");
	}
}
