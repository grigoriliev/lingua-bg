package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.InputStream;

/** Receives one payload at a time on the visiting thread. */
@FunctionalInterface
public interface ResourceVisitor {
	/**
	 * Borrow the payload until this callback returns. Closing it only closes this view.
	 * The location may be retained. Read the stream only within this call.
	 *
	 * @throws IOException to stop traversal immediately
	 */
	void accept(ResourceLocation location, InputStream payload) throws IOException;
}
