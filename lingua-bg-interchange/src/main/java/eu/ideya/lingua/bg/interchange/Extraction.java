package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

import java.io.IOException;
import java.io.OutputStream;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;

/** Opt-in extraction with a separate version 1 JSON Lines report. */
public final class Extraction {
	private Extraction() {}

	/**
	 * Keep the source stable and supply fresh destinations independent of it and of
	 * each other. Aliasing through wrappers cannot be detected. Neither destination
	 * is flushed or closed. Check both closes before publishing either result.
	 * Transform one input at a time, emit synchronously on this thread, never retain
	 * the callback and propagate downstream failures immediately.
	 *
	 * @throws IllegalArgumentException for identical streams or unavailable typed formats
	 * @throws IOException on processing or reporting failure, possibly after partial writes
	 */
	public static <I, O> ExtractionSummary run(
		ExtractionRequest<I, O> request,
		RecordTransform<I, O> transform,
		OutputStream data,
		OutputStream report
	) throws IOException {
		var defaults = XmlFormatOptions.DEFAULT;
		return run(request, transform, data, report, defaults, defaults);
	}

	/**
	 * Run with independent XML settings under the same stream and callback contract.
	 * Only the XML reader uses the path. Only the XML writer uses the wrapper.
	 */
	public static <I, O> ExtractionSummary run(
		ExtractionRequest<I, O> request,
		RecordTransform<I, O> transform,
		OutputStream data,
		OutputStream report,
		XmlFormatOptions input,
		XmlFormatOptions output
	) throws IOException {
		var rdf = RdfFormatOptions.DEFAULT;
		return run(request, transform, data, report, new ExtractionOptions(input, output, rdf, rdf));
	}

	/** Run with independent XML and RDF settings under the same ownership contract. */
	public static <I, O> ExtractionSummary run(
		ExtractionRequest<I, O> request,
		RecordTransform<I, O> transform,
		OutputStream data,
		OutputStream report,
		ExtractionOptions options
	) throws IOException {
		requireNonNull(transform);
		PayloadTransform<I, O> shared = transform::apply;
		return runVisits(request, () -> shared, data, report, options);
	}

	static <I, O> ExtractionSummary runVisits(
		ExtractionRequest<I, O> request,
		Supplier<PayloadTransform<I, O>> transform,
		OutputStream data,
		OutputStream report,
		ExtractionOptions options
	) throws IOException {
		if(requireNonNull(data) == requireNonNull(report)) {
			throw new IllegalArgumentException("Independent destinations required");
		}
		var reader = request.reader().registry(options.xmlReader(), options.rdfReader())
			.reader(request.reader().format())
			.orElseThrow(() -> new IllegalArgumentException("Unavailable reader"));
		var writer = request.writer().registry(options.xmlWriter(), options.rdfWriter())
			.streamingWriter(request.writer().format())
			.orElseThrow(() -> new IllegalArgumentException("Unavailable writer"));
		return new ExtractionRun<>(request, reader, transform, writer)
			.execute(data, report, UUID.randomUUID(), Clock.systemUTC(), options);
	}
}
