package eu.ideya.lingua.bg.audit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

record Fingerprint(long bytes, String sha256) {
	static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new AssertionError(e);
		}
	}

	static String hash(byte[] bytes) {
		return HexFormat.of().formatHex(digest().digest(bytes));
	}

	static Fingerprint read(Path file) throws IOException {
		var digest = digest();
		long size = 0;
		try (var input = Files.newInputStream(file)) {
			var buffer = new byte[65536];
			int n;
			while ((n = input.read(buffer)) != -1) {
				digest.update(buffer, 0, n);
				size += n;
			}
		}
		return new Fingerprint(size, HexFormat.of().formatHex(digest.digest()));
	}
}
