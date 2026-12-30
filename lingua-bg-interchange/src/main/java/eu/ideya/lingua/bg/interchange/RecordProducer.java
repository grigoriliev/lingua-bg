package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/** A synchronous source of zero or more records, possibly spanning several inputs. */
@FunctionalInterface
public interface RecordProducer<T> {
	/**
	 * Emit in encounter order on the calling thread. Use the callback only during this call,
	 * propagate failures immediately and respect the lifetime of each borrowed input stream.
	 */
	void produce(RecordConsumer<? super T> emit) throws IOException;
}
