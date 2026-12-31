package eu.ideya.lingua.bg.interchange;

/** Namespace-aware UTF-8 XML 1.0. All operations borrow the supplied streams. */
public final class XmlFormats {
	/** A complete document element or a detached matching subtree. */
	public static final ResourceFormat<XmlElement> XML = new ResourceFormat<>(
		"xml", XmlElement.class
	);

	private XmlFormats() {}

	/** @return only XML, with document defaults */
	public static ResourceRegistry registry() {
		return registry(XmlFormatOptions.DEFAULT);
	}

	/**
	 * Read a validated document or emit each matching subtree at its closing tag.
	 * Write one deferred document or stream records under a wrapper until finish.
	 * Earlier deliveries can remain visible after failure.
	 */
	public static ResourceRegistry registry(XmlFormatOptions options) {
		var builder = ResourceRegistry.builder();
		register(builder, options);
		return builder.build();
	}

	static void register(ResourceRegistry.Builder builder, XmlFormatOptions options) {
		java.util.Objects.requireNonNull(options);
		builder.registerReader(XML, (input, sink) -> new XmlReader(options, input, sink).read());
		StreamingResourceWriter<XmlElement> writer = output -> new XmlWriter(options, output);
		builder.registerWriter(XML, writer);
	}
}
