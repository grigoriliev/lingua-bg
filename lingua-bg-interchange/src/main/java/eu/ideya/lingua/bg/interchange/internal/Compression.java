package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.tukaani.xz.XZInputStream;

final class Compression {
	private Compression() {}

	static InputStream decode(Mode mode, InputStream input) throws IOException {
		var view = new BorrowedStream(input);
		return switch(mode) {
			case XZ -> new XZInputStream(view, 64 * 1024);
			case BZIP2 -> new BZip2CompressorInputStream(view, true);
			case GZIP -> new GzipCompressorInputStream(new GzipInput(view), true);
			default -> throw new IllegalArgumentException();
		};
	}

	// Commons Compress 1.28 reads variable length names and comments byte by byte,
	// then reads DEFLATE blocks in bulk. Bound metadata even on concatenated streams.
	private static final class GzipInput extends BufferedInputStream {
		private int metadata;

		GzipInput(InputStream input) {
			super(input);
		}

		@Override
		public int read() throws IOException {
			if(++metadata > 1024 * 1024) throw new ContainerFailure("GZip metadata limit exceeded");
			return super.read();
		}

		@Override
		public int read(byte[] bytes, int offset, int length) throws IOException {
			metadata = 0;
			return super.read(bytes, offset, length);
		}
	}
}
