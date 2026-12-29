package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.InputStream;

/** Decodes records incrementally from a byte stream. */
@FunctionalInterface
public interface ResourceReader<T> {
	/**
	 * Deliver records synchronously in encounter order, including duplicates.
	 * Complete each callback before delivering the next record.
	 * Work sequentially on the calling thread. Implementations need not be thread-safe.
	 * Leave input open even on failure. Retain neither input nor sink after returning.
	 * Stop at the first failure and propagate it. Earlier deliveries remain visible.
	 *
	 * @throws IOException if reading or the callback fails with an I/O error
	 */
	void read(InputStream input, RecordConsumer<? super T> sink) throws IOException;
}
