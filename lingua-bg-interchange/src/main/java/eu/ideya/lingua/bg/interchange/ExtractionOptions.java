package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

/** Independent XML and RDF settings. Only the selected codec's settings take effect. */
public record ExtractionOptions(
	XmlFormatOptions xmlReader,
	XmlFormatOptions xmlWriter,
	RdfFormatOptions rdfReader,
	RdfFormatOptions rdfWriter
) {
	public static final ExtractionOptions DEFAULT = new ExtractionOptions(
		XmlFormatOptions.DEFAULT, XmlFormatOptions.DEFAULT,
		RdfFormatOptions.DEFAULT, RdfFormatOptions.DEFAULT
	);

	public ExtractionOptions {
		requireNonNull(xmlReader);
		requireNonNull(xmlWriter);
		requireNonNull(rdfReader);
		requireNonNull(rdfWriter);
	}
}
