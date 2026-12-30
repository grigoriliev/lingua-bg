package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

import java.util.regex.Pattern;

/**
 * Caller assertions. Only resourceId and transformId are required. Use null for unknowns.
 * Labels are public within the report. Use opaque ASCII references, never paths or secrets.
 * The optional transform settings digest is lowercase hexadecimal SHA-256.
 */
public record ExtractionDeclaration(
	String resourceId,
	String release,
	String sourceRef,
	String rightsRef,
	String transformId,
	String transformRevision,
	String transformSettingsSha256,
	String softwareRevision
) {
	private static final Pattern LABEL = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,127}");

	public ExtractionDeclaration(String resourceId, String transformId) {
		this(resourceId, null, null, null, transformId, null, null, null);
	}

	public ExtractionDeclaration {
		requireNonNull(resourceId);
		requireNonNull(transformId);
		for(String label : new String[] {
			resourceId,
			release, sourceRef, rightsRef, transformId, transformRevision, softwareRevision
		}) {
			if(label != null && !LABEL.matcher(label).matches()) {
				throw new IllegalArgumentException("Invalid extraction label");
			}
		}
		if(transformSettingsSha256 != null && !transformSettingsSha256.matches("[0-9a-f]{64}")) {
			throw new IllegalArgumentException("Invalid settings digest");
		}
	}
}
