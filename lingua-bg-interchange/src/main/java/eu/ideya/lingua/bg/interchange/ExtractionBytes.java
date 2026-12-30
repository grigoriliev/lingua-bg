package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/** Measure successful writes only. The caller retains stream ownership. */
final class ExtractionBytes extends OutputStream {
	private final OutputStream destination;
	private final MessageDigest digest;
	private long count;

	ExtractionBytes(OutputStream destination) {
		this.destination = destination;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch(NoSuchAlgorithmException unavailable) {
			throw new AssertionError(unavailable);
		}
	}

	@Override
	public void write(int value) throws IOException {
		write(new byte[] {(byte) value}, 0, 1);
	}

	@Override
	public void write(byte[] bytes, int offset, int length) throws IOException {
		destination.write(bytes, offset, length);
		count = Math.addExact(count, length);
		digest.update(bytes, offset, length);
	}

	long count() {
		return count;
	}

	String finish() {
		return HexFormat.of().formatHex(digest.digest());
	}

	static final class SourceChanged extends IOException {
		SourceChanged() {
			super("Source changed during extraction");
		}
	}

	record Source(Path path, BasicFileAttributes initial, String sha256) {
		void verify() throws IOException {
			var current = Files.readAttributes(path, BasicFileAttributes.class);
			if(
				!current.isRegularFile() ||
				initial.size() != current.size() ||
				!initial.lastModifiedTime().equals(current.lastModifiedTime()) ||
				!Objects.equals(initial.fileKey(), current.fileKey())
			) {
				throw new SourceChanged();
			}
		}
	}

	static Source fingerprint(Path path) throws IOException {
		var initial = Files.readAttributes(path, BasicFileAttributes.class);
		if(!initial.isRegularFile()) throw new IOException("Expected a regular file");
		var bytes = new ExtractionBytes(OutputStream.nullOutputStream());
		try(var input = Files.newInputStream(path)) {
			byte[] buffer = new byte[16384];
			int length;
			while((length = input.read(buffer)) != -1) bytes.write(buffer, 0, length);
		}
		if(bytes.count() != initial.size()) throw new SourceChanged();
		var source = new Source(path, initial, bytes.finish());
		source.verify();
		return source;
	}
}
