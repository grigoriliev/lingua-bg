package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/** One visit, including the normal end of an empty payload. */
interface PayloadTransform<I, O> extends RecordTransform<I, O> {
	default void end() throws IOException {}
}
