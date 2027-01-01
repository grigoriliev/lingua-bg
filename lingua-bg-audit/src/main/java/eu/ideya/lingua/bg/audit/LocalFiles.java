package eu.ideya.lingua.bg.audit;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

final class LocalFiles {
	private LocalFiles() {}

	static boolean local(String value) {
		return !value.isBlank() && !value.startsWith("-") &&
			(!value.matches("(?s)[A-Za-z][A-Za-z0-9+.-]*:.*") ||
			java.io.File.separatorChar == '\\' && value.matches("[A-Za-z]:.*"));
	}

	static Path directory(Path path) throws IOException {
		if (path.getFileSystem() != FileSystems.getDefault()) throw new IOException();
		var absolute = path.toAbsolutePath();
		var current = absolute.getRoot();
		for (Path part : absolute) {
			current = current.resolve(part);
			if (!Files.isDirectory(current, NOFOLLOW_LINKS)) throw new IOException();
		}
		return current.toRealPath();
	}

	static BasicFileAttributes regular(Path path) throws IOException {
		directory(path.toAbsolutePath().getParent());
		var attrs = Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
		if (!attrs.isRegularFile()) throw new IOException();
		return attrs;
	}
}
