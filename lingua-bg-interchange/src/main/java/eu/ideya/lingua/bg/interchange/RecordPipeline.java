package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.OutputStream;

/**
 * Synchronous transfer on the caller's thread without collecting records. Each emission
 * completes before the producer resumes. The caller owns final flushing and closing of
 * streams. Any failure may leave partial output, even after the last emission.
 */
public final class RecordPipeline {
	private RecordPipeline() {}

	/**
	 * Open one session before invoking the source once. Finish only on normal return,
	 * then close on every exit. A distinct cleanup failure is suppressed on an earlier
	 * failure. No records are retried or rolled back.
	 */
	public static <T> void run(
		RecordProducer<T> source, StreamingResourceWriter<T> writer, OutputStream output
	) throws IOException {
		try(var session = writer.open(output)) {
			source.produce(session::accept);
			session.finish();
		}
	}

	/** Run each input through the transform with the same session lifetime as direct transfer. */
	public static <I, O> void run(
		RecordProducer<I> source,
		RecordTransform<I, O> transform,
		StreamingResourceWriter<O> writer,
		OutputStream output
	) throws IOException {
		run(emit -> source.produce(value -> transform.apply(value, emit)), writer, output);
	}
}
