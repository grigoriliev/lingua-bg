package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.OutputStream;

/** Encodes records incrementally to a byte stream. */
@FunctionalInterface
public interface ResourceWriter<T> {
	/**
	 * Consume records in a single pass in encounter order, including duplicates.
	 * The source may support only one iterator and need not fit in memory.
	 * Work sequentially on the calling thread. Implementations need not be thread-safe.
	 * Finish encoding buffers before returning. Retain neither argument and leave output
	 * open even on failure. The caller owns final flushing and closing.
	 * Stop at the first failure and propagate it. Partial output may remain.
	 *
	 * @throws IOException if writing fails with an I/O error
	 */
	void write(Iterable<? extends T> records, OutputStream output) throws IOException;
}
