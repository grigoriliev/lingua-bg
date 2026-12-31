package eu.ideya.lingua.bg.audit;

import java.util.List;
import java.util.Objects;

public record SourceFamily(String id, Ancestry ancestry, List<SourceDerivation> derivations) {
	public enum Ancestry { ORIGINAL, UNKNOWN, DERIVED }

	public SourceFamily {
		ManifestChecks.token(id);
		Objects.requireNonNull(ancestry);
		derivations = ManifestChecks.unique(derivations);
		ManifestChecks.require((ancestry == Ancestry.DERIVED) == !derivations.isEmpty());
	}

	/** Unknown family names never establish a relationship. */
	public boolean sharesFamily(SourceFamily other) {
		return !id.equals("unknown") && id.equals(other.id);
	}
}
