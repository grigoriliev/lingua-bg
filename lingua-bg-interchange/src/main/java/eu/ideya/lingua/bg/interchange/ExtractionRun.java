package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;

/** Caller-thread state. Advance stages only on normal return to preserve failure coordinates. */
final class ExtractionRun<I, O> {
	enum Stage { SOURCE, TRAVERSAL, READ, TRANSFORM, WRITE, FINISH, CLEANUP }

	private final ExtractionRequest<I, O> request;
	private final ResourceReader<I> reader;
	private final Supplier<PayloadTransform<I, O>> transforms;
	private final StreamingResourceWriter<O> writer;
	private ExtractionReport report;

	Stage stage = Stage.SOURCE;
	long payloads, decoded, completed, filtered, accepted;
	Long activePayload, attempted;
	private long input;
	private Long before;

	ExtractionRun(
		ExtractionRequest<I, O> request,
		ResourceReader<I> reader,
		Supplier<PayloadTransform<I, O>> transforms,
		StreamingResourceWriter<O> writer
	) {
		this.request = request;
		this.reader = reader;
		this.transforms = transforms;
		this.writer = writer;
	}

	ExtractionSummary execute(
		OutputStream data, OutputStream events, UUID id, Clock clock
	) throws IOException {
		return execute(data, events, id, clock, XmlFormatOptions.DEFAULT, XmlFormatOptions.DEFAULT);
	}

	ExtractionSummary execute(
		OutputStream data,
		OutputStream events,
		UUID id,
		Clock clock,
		XmlFormatOptions xmlReader,
		XmlFormatOptions xmlWriter
	) throws IOException {
		report = new ExtractionReport(events, clock, id, request.mode());
		try(var session = report) {
			String config = session.start(request, xmlReader, xmlWriter);
			var output = new ExtractionBytes(data);
			ExtractionBytes.Source source;
			try {
				source = ExtractionBytes.fingerprint(request.source().path());
				session.source(source);
				stage = Stage.WRITE;
				RecordPipeline.<O>run(emit -> visit(source, emit), this::open, output);
			} catch(IOException | RuntimeException | Error failure) {
				session.failure(this, failure);
				throw failure;
			}
			var result = new ExtractionSummary(
				id,
				payloads,
				decoded,
				completed,
				filtered,
				accepted,
				source.initial().size(),
				source.sha256(),
				output.count(),
				output.finish(),
				config
			);
			session.success(this, result);
			return result;
		}
	}

	private RecordSession<O> open(OutputStream output) throws IOException {
		var delegate = writer.open(output);
		return new RecordSession<>() {
			@Override
			protected void writeRecord(O value) throws IOException {
				stage = Stage.WRITE;
				attempted = Math.incrementExact(accepted);
				delegate.accept(value);
				accepted = attempted;
				attempted = null;
				stage = Stage.TRANSFORM;
			}

			@Override
			protected void finishEncoding() throws IOException {
				stage = Stage.FINISH;
				delegate.finish();
				stage = Stage.CLEANUP;
			}

			@Override
			protected void release() throws IOException {
				delegate.close();
			}
		};
	}

	private void visit(
		ExtractionBytes.Source source, RecordConsumer<? super O> emit
	) throws IOException {
		stage = Stage.TRAVERSAL;
		request.source().visit(request.container(), (where, bytes) -> payload(where, bytes, emit));
		stage = Stage.SOURCE;
		source.verify();
	}

	private void payload(
		ResourceLocation where, InputStream bytes, RecordConsumer<? super O> emit
	) throws IOException {
		payloads = Math.incrementExact(payloads);
		activePayload = payloads;
		input = 0;
		report.payload(payloads, where);
		stage = Stage.TRANSFORM;
		var transform = transforms.get();
		stage = Stage.READ;
		reader.read(bytes, value -> {
			input = Math.incrementExact(input);
			decoded = Math.incrementExact(decoded);
			before = accepted;
			stage = Stage.TRANSFORM;
			try {
				transform.apply(value, emit);
			} catch(PayloadTransform.OutputLimit limit) {
				stage = Stage.WRITE;
				attempted = Math.incrementExact(accepted);
				throw new RecordFormatException(
					request.writer().format().id(), attempted, RecordFormatException.Reason.LIMIT
				);
			}
			completed = Math.incrementExact(completed);
			if(accepted == before) filtered = Math.incrementExact(filtered);
			report.record(payloads, input, firstOutput(), outputCount());
			before = null;
			stage = Stage.READ;
		});
		stage = Stage.TRANSFORM;
		transform.end();
		activePayload = null;
		stage = Stage.TRAVERSAL;
	}

	Long inputPosition(Throwable error) {
		if(before != null) return input;
		if(stage == Stage.READ && error instanceof RecordFormatException format) {
			return format.recordNumber();
		}
		return null;
	}

	Long firstOutput() {
		return before == null || before == accepted ? null : Math.incrementExact(before);
	}

	Long outputCount() {
		return before == null ? null : accepted - before;
	}
}
