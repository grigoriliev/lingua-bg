package eu.ideya.lingua.bg.interchange;

/** Combined text, delimited, Hunspell, CoNLL-U, XML, RDF and JSON formats for packaged discovery. */
public final class BuiltInFormats {
	private BuiltInFormats() {}

	/** @return all built-in formats using their default options */
	public static ResourceRegistry registry() {
		return registry(TextFormatOptions.DEFAULT, JsonFormatOptions.DEFAULT);
	}

	/** @return all built-in formats configured independently by family */
	public static ResourceRegistry registry(TextFormatOptions text, JsonFormatOptions json) {
		return registry(text, json, XmlFormatOptions.DEFAULT);
	}

	/** @return all built-in formats with explicit XML options */
	public static ResourceRegistry registry(
		TextFormatOptions text, JsonFormatOptions json, XmlFormatOptions xml
	) {
		return registry(text, json, xml, RdfFormatOptions.DEFAULT);
	}

	/** @return combined registry with independent settings for each format family */
	public static ResourceRegistry registry(
		TextFormatOptions text,
		JsonFormatOptions json,
		XmlFormatOptions xml,
		RdfFormatOptions rdf
	) {
		var builder = ResourceRegistry.builder();
		TextFormats.register(builder, text);
		ConlluFormats.register(builder, text);
		HunspellFormats.register(builder, text);
		JsonFormats.register(builder, json);
		XmlFormats.register(builder, xml);
		RdfFormats.register(builder, rdf);
		return builder.build();
	}
}
