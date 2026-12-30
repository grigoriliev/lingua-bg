package eu.ideya.lingua.bg.interchange;

import java.util.Objects;

/**
 * Strict UTF-8 JSON readers and session-capable writers. Each operation borrows
 * its stream and leaves final flushing and closing to the caller. Codec failures
 * raise {@link RecordFormatException}. Earlier records may remain visible.
 */
public final class JsonFormats {
	/** One document by default. Array-element mode frames direct elements as records. */
	public static final ResourceFormat<JsonValue> JSON = new ResourceFormat<>(
		"json", JsonValue.class
	);

	/** One value per LF or CRLF line, optional final terminator. Writers always append LF. */
	public static final ResourceFormat<JsonValue> JSONL = new ResourceFormat<>(
		"jsonl", JsonValue.class
	);

	private JsonFormats() {}

	/** @return both JSON formats using {@link JsonFormatOptions#DEFAULT} */
	public static ResourceRegistry registry() {
		return registry(JsonFormatOptions.DEFAULT);
	}

	/** @return both JSON formats with independent limits per record */
	public static ResourceRegistry registry(JsonFormatOptions options) {
		var builder = ResourceRegistry.builder();
		register(builder, options);
		return builder.build();
	}

	static void register(ResourceRegistry.Builder builder, JsonFormatOptions options) {
		Objects.requireNonNull(options);
		var mode = switch(options.mode()) {
			case DOCUMENT -> JsonFraming.DOCUMENT;
			case ARRAY_ELEMENTS -> JsonFraming.ARRAY;
		};
		register(builder, JSON, mode, options);
		register(builder, JSONL, JsonFraming.LINES, options);
	}

	private static void register(
		ResourceRegistry.Builder builder,
		ResourceFormat<JsonValue> format,
		JsonFraming framing,
		JsonFormatOptions options
	) {
		builder.registerReader(format, (input, sink) ->
			new JsonRecordReader(framing, options, sink).read(input));
		StreamingResourceWriter<JsonValue> writer = output ->
			new JsonRecordWriter(framing, options, output);
		builder.registerWriter(format, writer);
	}
}
