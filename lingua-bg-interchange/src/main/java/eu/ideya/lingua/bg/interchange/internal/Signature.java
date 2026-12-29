package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import java.io.IOException;
import java.io.PushbackInputStream;
import java.util.Arrays;
import org.apache.commons.compress.archivers.tar.TarUtils;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;

final class Signature {
	static final int PREFIX = 1024;
	private static final byte[] ZERO_BLOCK = new byte[512];

	private Signature() {}

	static Mode detect(PushbackInputStream input, Mode requested) throws IOException {
		if(requested == Mode.PLAIN) return Mode.PLAIN;
		byte[] prefix = input.readNBytes(6);
		Mode mode = identify(prefix);
		input.unread(prefix);
		if(mode == Mode.PLAIN && prefix.length == 6 && isTar(input)) mode = Mode.TAR;
		if(requested != Mode.AUTO && requested != mode) {
			throw new ContainerFailure("Outer signature mismatch");
		}
		return mode;
	}

	private static Mode identify(byte[] bytes) {
		int length = bytes.length;
		if(GzipCompressorInputStream.matches(bytes, length)) return Mode.GZIP;
		if(BZip2CompressorInputStream.matches(bytes, length)) return Mode.BZIP2;
		if(XZCompressorInputStream.matches(bytes, length)) return Mode.XZ;
		if(length >= 4 && bytes[0] == 'P' && bytes[1] == 'K') {
			if(bytes[2] == 3 && bytes[3] == 4 || bytes[2] == 5 && bytes[3] == 6) return Mode.ZIP;
		}
		return Mode.PLAIN;
	}

	private static boolean isTar(PushbackInputStream input) throws IOException {
		byte[] header = input.readNBytes(512);
		if(Arrays.equals(header, ZERO_BLOCK)) {
			byte[] second = input.readNBytes(512);
			input.unread(second);
			input.unread(header);
			return Arrays.equals(second, ZERO_BLOCK);
		}
		input.unread(header);
		try {
			return header.length == 512 && TarUtils.verifyCheckSum(header);
		} catch(IllegalArgumentException invalidOctal) {
			return false;
		}
	}
}
