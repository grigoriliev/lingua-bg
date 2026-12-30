package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

import java.io.IOException;

/** A synchronous step that can filter, map or expand one input. */
@FunctionalInterface
public interface RecordTransform<I, O> {
	/**
	 * Emit zero or more outputs in order. Use the callback only during this call on
	 * the calling thread. Propagate downstream failures immediately.
	 */
	void apply(I value, RecordConsumer<? super O> emit) throws IOException;

	/** Compose without running either step. Each emission runs the next step immediately. */
	default <R> RecordTransform<I, R> andThen(RecordTransform<O, R> next) {
		requireNonNull(next);
		return (value, emit) -> apply(value, intermediate -> next.apply(intermediate, emit));
	}
}
