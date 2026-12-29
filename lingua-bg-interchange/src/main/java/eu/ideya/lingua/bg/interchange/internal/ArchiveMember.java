package eu.ideya.lingua.bg.interchange.internal;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

@FunctionalInterface
interface ArchiveMember {
	void visit(long position, String name, InputStream bytes) throws IOException;

	static void validate(String name) throws IOException {
		if(
			name.isEmpty() || name.startsWith("/") || name.contains("\\") ||
			name.matches("[a-zA-Z]:.*") || name.chars().anyMatch(Character::isISOControl) ||
			Arrays.asList(name.split("/")).contains("..")
		) {
			throw new ContainerFailure("Unsafe archive member name");
		}
	}
}
