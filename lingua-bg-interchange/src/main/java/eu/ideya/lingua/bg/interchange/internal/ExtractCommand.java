package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ProfileException;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import eu.ideya.lingua.bg.interchange.ResourceProfiles;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.HashMap;
import java.util.Set;

class ExtractCommand {
	static final String SYNTAX =
		"extract --profile PROFILE --input INPUT --output DATA --report REPORT [--records]";

	private record Arguments(Path profile, Path input, Path output, Path report, Mode mode) {
		static Arguments parse(String[] args) {
			var paths = new HashMap<String, Path>();
			var mode = Mode.SUMMARY;
			for(int i = 1; i < args.length; i++) {
				var key = args[i];
				if(key.equals("--records") && mode == Mode.SUMMARY) {
					mode = Mode.RECORDS;
					continue;
				}
				if(
					!Set.of("--profile", "--input", "--output", "--report").contains(key) ||
					++i == args.length ||
					args[i].isEmpty() ||
					args[i].startsWith("--") ||
					paths.put(key, Path.of(args[i])) != null
				) {
					throw new IllegalArgumentException();
				}
			}
			if(paths.size() != 4) throw new IllegalArgumentException();
			return new Arguments(
				paths.get("--profile"),
				paths.get("--input"),
				paths.get("--output"),
				paths.get("--report"),
				mode
			);
		}
	}

	int run(String[] args, PrintStream err) {
		Arguments files;
		ResourceProfile profile;
		Path output, report;
		try {
			files = Arguments.parse(args);
			if(!Files.isRegularFile(files.profile)) throw new IOException();
			try(var input = Files.newInputStream(files.profile)) {
				profile = ResourceProfile.load(input);
			}
			if(!Files.isRegularFile(files.input)) throw new IOException();
			output = destination(files.output);
			report = destination(files.report);
			if(
				Files.isSameFile(files.input, files.profile) ||
				alias(output, report) ||
				alias(output, files.input) ||
				alias(output, files.profile) ||
				alias(report, files.input) ||
				alias(report, files.profile)
			) {
				throw new IllegalArgumentException();
			}
			if(occupied(output) || occupied(report)) throw new IOException();
		} catch(ProfileException | IllegalArgumentException e) {
			err.println("Invalid profile or arguments. Usage: " + SYNTAX);
			return 2;
		} catch(IOException | RuntimeException e) {
			err.println("Cannot prepare extraction files");
			return 1;
		}
		try {
			extract(files, profile, output, report);
			return 0;
		} catch(IOException | RuntimeException e) {
			err.println("Extraction or file operation failed");
			return 1;
		}
	}

	private static Path destination(Path path) throws IOException {
		var absolute = path.toAbsolutePath();
		if(absolute.getParent() == null) throw new IOException();
		var parent = absolute.getParent().toRealPath();
		if(!Files.isDirectory(parent)) throw new IOException();
		return parent.resolve(absolute.getFileName());
	}

	private static boolean alias(Path a, Path b) throws IOException {
		return a.equals(b) || Files.exists(a) && Files.exists(b) && Files.isSameFile(a, b);
	}

	private static boolean occupied(Path path) {
		return !Files.notExists(path, LinkOption.NOFOLLOW_LINKS);
	}

	private static FileAttribute<?>[] permissions(Path parent) throws IOException {
		if(!Files.getFileStore(parent).supportsFileAttributeView("posix")) {
			return new FileAttribute<?>[0];
		}
		return new FileAttribute<?>[] {
			PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
		};
	}

	private record Staging(Path path) implements AutoCloseable {
		@Override
		public void close() throws IOException {
			Files.delete(path);
		}
	}

	private void extract(
		Arguments files, ResourceProfile profile, Path output, Path report
	) throws IOException {
		var parent = output.getParent();
		var path = Files.createTempFile(parent, ".extract-", ".tmp", permissions(parent));
		try(var temp = new Staging(path)) {
			try(var data = Files.newOutputStream(temp.path, LinkOption.NOFOLLOW_LINKS);
				var events = createReport(report)) {
				var source = new ResourceSource(files.input);
				ResourceProfiles.run(profile, source, data, events, files.mode, null);
			}
			publish(output, temp.path);
		}
	}

	OutputStream createReport(Path report) throws IOException {
		var options = Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW);
		return Channels.newOutputStream(
			Files.newByteChannel(report, options, permissions(report.getParent()))
		);
	}

	void publish(Path output, Path staging) throws IOException {
		Files.createLink(output, staging);
	}
}
