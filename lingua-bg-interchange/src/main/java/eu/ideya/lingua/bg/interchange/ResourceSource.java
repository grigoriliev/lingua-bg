package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.internal.Traversal;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/** Local regular file reopened independently for each operation. */
public record ResourceSource(Path path) {
	public ResourceSource {
		Objects.requireNonNull(path);
	}

	/**
	 * Return the layer chain through the first archive or plain payload.
	 * Does not validate the remainder.
	 *
	 * @throws IllegalArgumentException if options include a selector
	 * @throws IOException on input, detection or limit failure
	 */
	public String inspect(ContainerOptions options) throws IOException {
		if(!options.members().isEmpty()) throw new IllegalArgumentException("Unexpected selector");
		return new Traversal(path, options).inspect();
	}

	/**
	 * Visit matching payloads depth first, draining unread bytes after normal return.
	 * The first failure stops delivery. Earlier callbacks may already have completed.
	 *
	 * @throws IOException for input, decoding, limit or visitor errors or no selector match
	 */
	public void visit(ContainerOptions options, ResourceVisitor visitor) throws IOException {
		new Traversal(path, options).visit(Objects.requireNonNull(visitor));
	}
}
