package eu.ideya.lingua.bg.interchange;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Independent UTF-8 Hunspell payloads. Each record preserves one physical line.
 * Readers accept LF, CRLF and final EOF. Writers emit LF after every line.
 * RecordFormatException identifies the format, one-based line and reason.
 * Streams remain caller-owned. No companion file is accessed.
 */
public final class HunspellFormats {
	/** Dictionary estimate followed by entries and blanks. */
	public static final ResourceFormat<HunspellDicRecord> DIC = new ResourceFormat<>(
		"hunspell-dic", HunspellDicRecord.class
	);
	/** Affix directives, counted classes and layout. */
	public static final ResourceFormat<HunspellAffRecord> AFF = new ResourceFormat<>(
		"hunspell-aff", HunspellAffRecord.class
	);

	private HunspellFormats() {}

	/** @return both Hunspell formats with an 8 MiB line limit and no initial BOM allowed */
	public static ResourceRegistry registry() {
		return registry(TextFormatOptions.DEFAULT);
	}

	/**
	 * Count line bytes excluding the terminator and any stripped initial BOM.
	 * Readers may strip one marker per payload. Both formats ignore maxFields.
	 * @return only the two Hunspell formats
	 */
	public static ResourceRegistry registry(TextFormatOptions options) {
		var builder = ResourceRegistry.builder();
		register(builder, options);
		return builder.build();
	}

	static void register(ResourceRegistry.Builder builder, TextFormatOptions options) {
		Objects.requireNonNull(options);
		add(builder, options, DIC, HunspellParser.Dictionary::new, HunspellDicRecord::raw);
		add(builder, options, AFF, HunspellParser.Affix::new, HunspellAffRecord::raw);
	}

	private static <T> void add(
		ResourceRegistry.Builder builder,
		TextFormatOptions options,
		ResourceFormat<T> key,
		Supplier<HunspellParser<T>> parser,
		Function<T, String> raw
	) {
		builder.registerReader(key, (input, sink) ->
			new HunspellReader<>(key, options, parser.get()).read(input, sink));
		StreamingResourceWriter<T> writer = output ->
			new HunspellWriter<>(key, options, parser.get(), raw, output);
		builder.registerWriter(key, writer);
	}
}
