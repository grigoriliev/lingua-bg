package eu.ideya.lingua.bg.interchange.internal;

import java.io.IOException;
import java.io.InputStream;

/** Route bulk reads, skips and transfers through the same checks. Never close the parent. */
class BorrowedStream extends InputStream {
	private InputStream input;
	private final byte[] single = new byte[1];

	BorrowedStream(InputStream input) {
		this.input = input;
	}

	@Override
	public int read() throws IOException {
		return read(single, 0, 1) < 0 ? -1 : single[0] & 255;
	}

	@Override
	public int read(byte[] bytes, int offset, int length) throws IOException {
		if(input == null) throw new ContainerFailure("Payload stream closed");
		return input.read(bytes, offset, length);
	}

	@Override
	public void close() {
		input = null;
	}
}
