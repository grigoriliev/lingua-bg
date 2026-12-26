package eu.ideya.lingua.bg.core;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

final class TrackedInput extends ByteArrayInputStream {
	boolean closed;

	TrackedInput(String text) {
		super(text.getBytes(StandardCharsets.UTF_8));
	}

	@Override
	public void close() {
		closed = true;
	}
}
