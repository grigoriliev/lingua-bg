package eu.ideya.lingua.bg.interchange.internal;

import java.io.IOException;

/** Processing diagnostic with a fixed message safe to print verbatim. */
final class ContainerFailure extends IOException {
	ContainerFailure(String message) {
		super(message);
	}

	ContainerFailure(String message, Throwable cause) {
		super(message, cause);
	}
}
