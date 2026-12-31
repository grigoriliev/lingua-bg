package eu.ideya.lingua.bg.interchange;

/**
 * Positive UTF-8 byte limit on the expanded statement excluding LF, also applied
 * to raw lines in the line syntaxes and individual Turtle tokens. Only Turtle
 * readers use the optional absolute base. No external resource is opened.
 */
public record RdfFormatOptions(int maxRecordBytes, String baseIri) {
	public static final RdfFormatOptions DEFAULT = new RdfFormatOptions(8 << 20, null);

	public RdfFormatOptions {
		if(maxRecordBytes < 1) throw new IllegalArgumentException("Invalid byte budget");
		if(baseIri != null) new RdfStatement.Iri(baseIri);
	}
}
