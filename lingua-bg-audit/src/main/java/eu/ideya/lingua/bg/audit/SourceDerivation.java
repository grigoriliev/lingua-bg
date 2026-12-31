package eu.ideya.lingua.bg.audit;

import java.util.Objects;

public record SourceDerivation(
	String id, String release, String distribution, String layer, String method, Certainty certainty
) {
	public enum Certainty { CONFIRMED, UNCERTAIN }

	public SourceDerivation {
		ManifestChecks.token(id);
		ManifestChecks.token(release);
		ManifestChecks.token(distribution);
		ManifestChecks.token(layer);
		ManifestChecks.token(method);
		Objects.requireNonNull(certainty);
	}

	boolean references(SourceIdentity source) {
		return id.equals(source.id()) && release.equals(source.release())
			&& distribution.equals(source.distribution()) && layer.equals(source.layer().id());
	}
}
