package eu.ideya.lingua.bg.audit;

import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** One version 1 declaration. Audit trusts the supplied review and artifact identity. */
public record SourceManifest(
	SourceIdentity identity, String name, SourceFamily family, Rights rights, UsagePolicy policy
) {
	public static final int VERSION = 1;

	/** Borrows input, reading at most 1 MiB plus one overflow byte. */
	public static SourceManifest load(InputStream input) throws LoadException {
		return ManifestLoader.load(input);
	}

	public static final class LoadException extends Exception {
		public enum Reason { MANIFEST_IO, INVALID_MANIFEST, UNSUPPORTED_VERSION }

		private final Reason reason;

		LoadException(Reason reason) {
			super(reason.name(), null, false, false);
			this.reason = reason;
		}

		public Reason reason() {
			return reason;
		}
	}

	public record Rights(
		Optional<String> license,
		Optional<String> reviewReference,
		Status status,
		String credit,
		List<String> notices
	) {
		public enum Status { REVIEWED, UNRESOLVED }

		public Rights {
			license.ifPresent(ManifestChecks::text);
			reviewReference.ifPresent(ManifestChecks::unicode);
			Objects.requireNonNull(status);
			ManifestChecks.text(credit);
			notices = ManifestChecks.unique(notices);
			notices.forEach(ManifestChecks::text);
		}
	}

	public SourceManifest {
		Objects.requireNonNull(identity);
		ManifestChecks.text(name);
		ManifestChecks.require(
			family.derivations().stream().noneMatch(d -> d.references(identity))
		);
		Objects.requireNonNull(rights);
		Objects.requireNonNull(policy);
	}
}
