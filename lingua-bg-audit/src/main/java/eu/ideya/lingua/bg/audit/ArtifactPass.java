package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.SourceCollection.Input;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.UUID;

/** Keep only fixed-size observations between complete passes. */
record ArtifactPass(Path path, Stamp stamp, Fingerprint fingerprint) {
	record Stamp(long size, FileTime modified, Object key) {
		Stamp(BasicFileAttributes attrs) {
			this(attrs.size(), attrs.lastModifiedTime(), attrs.fileKey());
		}
	}

	static ArtifactPass measure(
		UUID attempt, ReviewBindings reviews, Input entry
	) throws VerificationException {
		var path = reviews.root().resolve(entry.artifact());
		return measure(attempt, path, entry.source().artifactSha256(), List.of(reviews));
	}

	static ArtifactPass measure(
		UUID attempt, Path file, String expected, List<ReviewBindings> controls
	) throws VerificationException {
		try {
			var stamp = new Stamp(LocalFiles.regular(file));
			for (var review : controls) {
				if (review.isControl(stamp.key())) throw new IOException();
			}
			var result = new ArtifactPass(file, stamp, Fingerprint.read(file));
			result.stable(attempt);
			if (
				result.fingerprint.bytes() != stamp.size() ||
				expected != null && !expected.equals(result.fingerprint.sha256())
			) {
				throw new VerificationException(attempt, "DIGEST_MISMATCH");
			}
			return result;
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "INPUT_IO");
		}
	}

	void stable(UUID attempt) throws VerificationException {
		try {
			if (!stamp.equals(new Stamp(LocalFiles.regular(path)))) {
				throw new VerificationException(attempt, "DIGEST_MISMATCH");
			}
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "INPUT_IO");
		}
	}
}
