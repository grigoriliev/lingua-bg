package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

/**
 * One stable regular file and two independently configured built-in codecs.
 * Keep the file unchanged throughout fingerprinting and traversal.
 */
public record ExtractionRequest<I, O>(
	ResourceSource source,
	ContainerOptions container,
	Codec<I> reader,
	Codec<O> writer,
	ExtractionDeclaration declared,
	Mode mode
) {
	/** RECORDS discloses payload positions, input order and output ranges. */
	public enum Mode { SUMMARY, RECORDS }

	/** Only the options for the selected format family apply. */
	public record Codec<T>(
		ResourceFormat<T> format, TextFormatOptions text, JsonFormatOptions json
	) {
		public Codec(ResourceFormat<T> format) {
			this(format, TextFormatOptions.DEFAULT, JsonFormatOptions.DEFAULT);
		}

		public Codec {
			requireNonNull(format);
			requireNonNull(text);
			requireNonNull(json);
		}

		ResourceRegistry registry() {
			return registry(XmlFormatOptions.DEFAULT);
		}

		ResourceRegistry registry(XmlFormatOptions xml) {
			return registry(xml, RdfFormatOptions.DEFAULT);
		}

		ResourceRegistry registry(XmlFormatOptions xml, RdfFormatOptions rdf) {
			return BuiltInFormats.registry(text, json, xml, rdf);
		}
	}

	/** Use default limits, automatic traversal, all members and summary reporting. */
	public ExtractionRequest(
		ResourceSource source,
		ResourceFormat<I> reader,
		ResourceFormat<O> writer,
		ExtractionDeclaration declared
	) {
		this(
			source,
			ContainerOptions.DEFAULT,
			new Codec<>(reader),
			new Codec<>(writer),
			declared,
			Mode.SUMMARY
		);
	}

	public ExtractionRequest {
		requireNonNull(source);
		requireNonNull(container);
		requireNonNull(reader);
		requireNonNull(writer);
		requireNonNull(declared);
		requireNonNull(mode);
	}
}
