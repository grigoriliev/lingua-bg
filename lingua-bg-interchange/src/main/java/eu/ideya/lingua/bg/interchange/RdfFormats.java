package eu.ideya.lingua.bg.interchange;

import java.util.List;
import java.util.Objects;

/** RDF 1.1 statement streams in encounter order, including duplicates. */
public final class RdfFormats {
	public static final ResourceFormat<RdfStatement> TTL = format("ttl");
	public static final ResourceFormat<RdfStatement> NT = format("nt");
	public static final ResourceFormat<RdfStatement> NQ = format("nq");

	private static ResourceFormat<RdfStatement> format(String id) {
		return new ResourceFormat<>(id, RdfStatement.class);
	}

	private RdfFormats() {}

	public static ResourceRegistry registry() {
		return registry(RdfFormatOptions.DEFAULT);
	}

	/** Borrow input and output streams. Discard partial results on failure. */
	public static ResourceRegistry registry(RdfFormatOptions options) {
		var builder = ResourceRegistry.builder();
		register(builder, options);
		return builder.build();
	}

	static void register(ResourceRegistry.Builder builder, RdfFormatOptions options) {
		Objects.requireNonNull(options);
		for(var format : List.of(TTL, NT, NQ)) {
			builder.registerReader(format, (input, sink) ->
				new RdfReader(format, options, sink).read(input));
			StreamingResourceWriter<RdfStatement> writer =
				output -> new RdfWriter(format, options, output);
			builder.registerWriter(format, writer);
		}
	}
}
