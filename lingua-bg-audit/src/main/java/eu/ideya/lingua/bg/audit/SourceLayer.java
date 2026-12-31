package eu.ideya.lingua.bg.audit;

import java.util.Objects;

public record SourceLayer(String id, Status status) {
	public enum Status { RESOLVED, UNRESOLVED }

	public SourceLayer {
		ManifestChecks.token(id);
		Objects.requireNonNull(status);
	}
}
