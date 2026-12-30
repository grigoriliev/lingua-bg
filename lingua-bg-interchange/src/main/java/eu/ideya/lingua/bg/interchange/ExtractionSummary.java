package eu.ideya.lingua.bg.interchange;

import java.util.UUID;

/**
 * Successful run identity, counts and byte fingerprints. Accepted counts writer
 * acceptances. Filtered counts completed inputs with no accepted outputs.
 */
public record ExtractionSummary(
	UUID runId,
	long payloads,
	long decoded,
	long completed,
	long filtered,
	long accepted,
	long inputBytes,
	String inputSha256,
	long outputBytes,
	String outputSha256,
	String configSha256
) {}
