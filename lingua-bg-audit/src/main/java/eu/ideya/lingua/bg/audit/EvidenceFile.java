package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

import com.google.gson.JsonObject;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Count and fingerprint the exact framed bytes. Only closed files may be confirmed. */
final class EvidenceFile extends OutputStream {
	interface Factory {
		OutputStream open(Path path) throws IOException;
	}

	static final Factory CREATE = path -> Files.newOutputStream(path, CREATE_NEW);

	private final Path path;
	private final OutputStream output;
	private final MessageDigest digest = Fingerprint.digest();
	private long count;
	private long size;
	private Fingerprint closed;
	private boolean failed;

	EvidenceFile(Path path, Factory factory) throws IOException {
		this.path = path;
		output = new BufferedOutputStream(factory.open(path));
	}

	long count() { return count; }
	boolean failed() { return failed; }
	long size() { return size; }

	void write(JsonObject row) throws IOException {
		var bytes = (row.toString() + "\n").getBytes(UTF_8);
		write(bytes);
		count = Math.incrementExact(count);
	}

	@Override
	public void write(int value) throws IOException {
		output.write(value);
		digest.update((byte) value);
		size = Math.incrementExact(size);
	}

	@Override
	public void write(byte[] bytes, int offset, int length) throws IOException {
		try {
			output.write(bytes, offset, length);
		} catch (IOException | RuntimeException e) {
			failed = true;
			throw e;
		}
		digest.update(bytes, offset, length);
		size = Math.addExact(size, length);
	}

	@Override
	public void close() throws IOException {
		output.close();
		closed = new Fingerprint(size, HexFormat.of().formatHex(digest.digest()));
	}

	Fingerprint confirm() throws IOException {
		LocalFiles.regular(path);
		if (failed || !Fingerprint.read(path).equals(closed)) throw new IOException();
		return closed;
	}
}
