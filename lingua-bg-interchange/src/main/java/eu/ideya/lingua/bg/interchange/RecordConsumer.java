package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/** Receives one record at a time on the reader's calling thread. */
@FunctionalInterface
public interface RecordConsumer<T> {
	/** Process this record or throw to stop the read immediately. */
	void accept(T record) throws IOException;
}
