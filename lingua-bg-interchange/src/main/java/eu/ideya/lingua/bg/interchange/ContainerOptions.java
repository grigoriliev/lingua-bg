package eu.ideya.lingua.bg.interchange;

import java.util.List;
import java.util.Objects;

/**
 * Limits apply to one operation. Depth is 1 through 64, other limits are positive.
 * Members are exact names in outermost-first order. An empty list selects all.
 */
public record ContainerOptions(
	Mode outer, int maxDepth, long maxEntries, long maxBytes, List<String> members
) {
	/** AUTO probes the outer signature. PLAIN bypasses recognition entirely. */
	public enum Mode { AUTO, PLAIN, GZIP, BZIP2, XZ, ZIP, TAR }

	public static final ContainerOptions DEFAULT = new ContainerOptions(
		Mode.AUTO, 8, 100_000, 8L << 30, List.of()
	);

	public ContainerOptions {
		Objects.requireNonNull(outer);
		if(maxDepth < 1 || maxDepth > 64 || maxEntries < 1 || maxBytes < 1) {
			throw new IllegalArgumentException("Invalid container limits");
		}
		members = List.copyOf(members);
		if(members.contains("")) throw new IllegalArgumentException("Empty member name");
	}
}
