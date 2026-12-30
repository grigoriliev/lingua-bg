package eu.ideya.lingua.bg.interchange;

import java.io.IOException;

/** A decoded record lacks a selection or a payload lacks a valid required header. */
public final class ProfileMappingException extends IOException {
	ProfileMappingException(String category) {
		super(category);
	}
}
