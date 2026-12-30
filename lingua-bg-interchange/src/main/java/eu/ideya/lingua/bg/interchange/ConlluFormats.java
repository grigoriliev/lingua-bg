package eu.ideya.lingua.bg.interchange;

import java.util.Objects;

/**
 * Strict UTF-8 CoNLL-U with leading comments and ten literal tab-separated columns.
 * Readers accept LF, CRLF and final EOF. Writers emit LF and one blank line per
 * sentence. Both check structure before delivery and borrow the caller's streams.
 * Codec errors report the one-based sentence in the read or session.
 */
public final class ConlluFormats {
	/** One annotated sentence per record. */
	public static final ResourceFormat<ConlluSentence> CONLLU = new ResourceFormat<>(
		"conllu", ConlluSentence.class
	);

	private ConlluFormats() {}

	/** @return only CoNLL-U with an 8 MiB sentence limit and no initial BOM allowed */
	public static ResourceRegistry registry() {
		return registry(TextFormatOptions.DEFAULT);
	}

	/**
	 * Count encoded bytes including internal line endings and at most 65536 nonempty
	 * lines per sentence. The reader can strip one initial BOM. Ignore maxFields.
	 * @return only CoNLL-U with the supplied byte and input marker settings
	 */
	public static ResourceRegistry registry(TextFormatOptions options) {
		var builder = ResourceRegistry.builder();
		register(builder, options);
		return builder.build();
	}

	static void register(ResourceRegistry.Builder builder, TextFormatOptions options) {
		Objects.requireNonNull(options);
		builder.registerReader(CONLLU, (input, sink) ->
			new ConlluReader(options, sink).read(input));
		StreamingResourceWriter<ConlluSentence> writer = output ->
			new ConlluWriter(options, output);
		builder.registerWriter(CONLLU, writer);
	}
}
