package eu.ideya.lingua.bg.audit;

import java.util.Objects;

/** The release and selected layer remain significant even when artifact bytes match. */
public record SourceIdentity(
	String id, String release, String distribution, String artifactSha256, SourceLayer layer
) {
	public SourceIdentity {
		ManifestChecks.token(id);
		ManifestChecks.token(release);
		ManifestChecks.token(distribution);
		ManifestChecks.require(artifactSha256.matches("[0-9a-f]{64}"));
		Objects.requireNonNull(layer);
	}
}
