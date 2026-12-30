package eu.ideya.lingua.bg.interchange;

import java.util.List;
import java.util.Objects;

/**
 * Strict UTF-8 without normalization or replacement. Readers retain U+FEFF by default.
 * Enable {@link TextFormatOptions#stripInitialBom()} to discard one initial marker per input.
 * Writers never add a marker. Readers accept CR, LF, CRLF and an unterminated last record.
 * Writers support iterable and session output. Each acceptance writes the validated record
 * and LF before returning. Finish and close add no bytes.
 *
 * <p>Each call borrows its stream and stops on the first failure. Callers own final flushing
 * and closing. Earlier records may remain visible. Codec failures raise
 * {@link RecordFormatException}. Stream and callback exceptions pass through unchanged.
 */
public final class TextFormats {
	/** One literal string per line. Writers reject embedded CR and LF. */
	public static final ResourceFormat<String> TEXT = new ResourceFormat<>("text", String.class);

	/**
	 * Comma-separated fields. A double quote can open a field only at its start.
	 * Inside quotes, doubled quotes denote one quote and line endings are preserved.
	 * A closing quote must precede a comma, a record boundary or EOF.
	 * Writers quote exactly fields containing comma, double quote, CR or LF.
	 * Each multiline row counts as one logical record.
	 */
	public static final ResourceFormat<DelimitedRow> CSV = new ResourceFormat<>(
		"csv", DelimitedRow.class
	);

	/**
	 * Literal tab-separated fields. Quotes and backslashes have no special meaning.
	 * Writers reject tabs, CR and LF in fields. No headers or comments are skipped.
	 */
	public static final ResourceFormat<DelimitedRow> TSV = new ResourceFormat<>(
		"tsv", DelimitedRow.class
	);

	private TextFormats() {}

	/** @return a fresh registry using {@link TextFormatOptions#DEFAULT} */
	public static ResourceRegistry registry() {
		return registry(TextFormatOptions.DEFAULT);
	}

	/** @return a registry applying the supplied settings independently on each call */
	public static ResourceRegistry registry(TextFormatOptions options) {
		var builder = ResourceRegistry.builder();
		register(builder, options);
		return builder.build();
	}

	static void register(ResourceRegistry.Builder builder, TextFormatOptions options) {
		Objects.requireNonNull(options);
		StreamingResourceWriter<String> text = output ->
			new TextRecordWriter<>(TEXT, options, output, List::of);
		builder
			.registerReader(TEXT, (input, sink) ->
				new TextRecordReader(TEXT, options, row -> sink.accept(row.getFirst()))
					.read(input))
			.registerWriter(TEXT, text);
		registerTable(builder, TSV, options);
		registerTable(builder, CSV, options);
	}

	private static void registerTable(
		ResourceRegistry.Builder builder,
		ResourceFormat<DelimitedRow> format,
		TextFormatOptions options
	) {
		builder.registerReader(format, (input, sink) ->
			new TextRecordReader(format, options, row -> sink.accept(new DelimitedRow(row)))
				.read(input));
		StreamingResourceWriter<DelimitedRow> writer = output ->
			new TextRecordWriter<>(format, options, output, DelimitedRow::fields);
		builder.registerWriter(format, writer);
	}
}
