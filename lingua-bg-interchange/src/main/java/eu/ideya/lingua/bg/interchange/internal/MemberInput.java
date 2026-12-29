package eu.ideya.lingua.bg.interchange.internal;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

final class MemberInput extends BorrowedStream {
	private long remaining;

	MemberInput(InputStream input, long size) {
		super(input);
		remaining = size;
	}

	@Override
	public int read(byte[] data, int offset, int length) throws IOException {
		if(remaining == 0) return -1;
		int n = super.read(data, offset, (int) Math.min(length, remaining));
		if(n < 0) throw new EOFException("Truncated archive member");
		remaining -= n;
		return n;
	}
}
