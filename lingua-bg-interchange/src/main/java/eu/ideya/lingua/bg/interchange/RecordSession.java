package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/**
 * Sequential output on the calling thread. Accept records, then explicitly {@link #finish()}
 * on success. Always {@link #close()}, typically with try-with-resources. Closing without
 * finishing abandons pending finalization. Previously written bytes may remain visible.
 * Implementations must leave the caller's stream open and final flushing to the caller.
 */
public abstract class RecordSession<T> implements RecordConsumer<T>, AutoCloseable {
	private enum State { OPEN, TERMINAL, CLOSED }

	private State state = State.OPEN;

	/** Start an open session. */
	protected RecordSession() {}

	/**
	 * Write one record. Any failure terminates acceptance and prevents finishing.
	 * @throws IllegalStateException after an error, finish or close
	 */
	@Override
	public final void accept(T record) throws IOException {
		requireOpen();
		try {
			writeRecord(record);
		} catch(IOException | RuntimeException | Error failure) {
			state = State.TERMINAL;
			throw failure;
		}
	}

	/**
	 * Complete encoding exactly once. Even a failed attempt leaves only cleanup available.
	 * @throws IllegalStateException after an error, finish or close
	 */
	public final void finish() throws IOException {
		requireOpen();
		state = State.TERMINAL;
		finishEncoding();
	}

	/** Release private resources once, even if cleanup fails. Never calls finish. */
	@Override
	public final void close() throws IOException {
		if(state == State.CLOSED) return;
		state = State.CLOSED;
		release();
	}

	private void requireOpen() {
		if(state != State.OPEN) throw new IllegalStateException("Session is no longer open");
	}

	/** Encode one record and propagate any failure. */
	protected abstract void writeRecord(T record) throws IOException;

	/** Write pending bytes and any success trailer. */
	protected void finishEncoding() throws IOException {}

	/** Free private resources on success or abandonment without emitting a trailer. */
	protected void release() throws IOException {}
}
