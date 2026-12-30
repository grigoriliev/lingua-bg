package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.OutputStream;

/** A writer supporting both individual emissions and single-pass iterable input. */
@FunctionalInterface
public interface StreamingResourceWriter<T> extends ResourceWriter<T> {
	/**
	 * Open an independent session borrowing output until close. The caller owns final
	 * flushing and closing of output. If opening fails, the provider must release any
	 * partially acquired private resources before propagating the failure.
	 */
	RecordSession<T> open(OutputStream output) throws IOException;

	/** Write one pass in a fresh session, finishing only after iteration succeeds. */
	@Override
	default void write(Iterable<? extends T> records, OutputStream output) throws IOException {
		RecordPipeline.run(emit -> {
			for(T record : records) emit.accept(record);
		}, this, output);
	}
}
