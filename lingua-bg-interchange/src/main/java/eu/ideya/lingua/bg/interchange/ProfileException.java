package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/** Invalid profile content. Messages contain only a fixed category, never source text. */
public final class ProfileException extends IOException {
	ProfileException(String category) {
		super(category);
	}
}
