package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

final class Budget {
	private final int depth;
	private long entries;
	private long bytes;

	Budget(ContainerOptions options) {
		depth = options.maxDepth();
		entries = options.maxEntries();
		bytes = options.maxBytes();
	}

	void checkDepth(int active) throws IOException {
		if(active > depth) throw new ContainerFailure("Layer depth limit exceeded");
	}

	void checkEntries(long count) throws IOException {
		if(count > entries) throw new ContainerFailure("Archive entry limit exceeded");
	}

	void entry() throws IOException {
		checkEntries(1);
		entries--;
	}

	InputStream charge(InputStream input) {
		return new BorrowedStream(input) {
			private IOException failure;
			private final byte[] buffer = new byte[8192];

			@Override
			public int read(byte[] data, int offset, int length) throws IOException {
				if(failure != null) throw failure;
				// Probe one byte at the boundary to distinguish EOF from overflow.
				Objects.checkFromIndexSize(offset, length, data.length);
				if(length == 0) return 0;
				int request = (int) Math.min(Math.min(length, buffer.length), Math.max(1, bytes));
				try {
					int count = super.read(buffer, 0, request);
					// The decoder may itself have consumed charged input during this read.
					if(count > bytes) throw new ContainerFailure("Expanded byte limit exceeded");
					if(count > 0) {
						bytes -= count;
						System.arraycopy(buffer, 0, data, offset, count);
					}
					return count;
				} catch(IOException e) {
					failure = e;
					throw e;
				}
			}
		};
	}
}
