package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

/**
 * An exact format identifier and the class of each record exchanged in that format.
 * Wrap parameterized payloads in a record so the class token identifies the full type.
 *
 * @param <T> record type
 * @param id identifier matching {@code [a-z][a-z0-9-]*}
 * @param recordType non-null class token
 */
public record ResourceFormat<T>(String id, Class<T> recordType) {
	/** @throws IllegalArgumentException if the identifier is missing or invalid */
	public ResourceFormat {
		if(id == null || !id.matches("[a-z][a-z0-9-]*")) {
			throw new IllegalArgumentException("Invalid format identifier: " + id);
		}
		requireNonNull(recordType);
	}
}
