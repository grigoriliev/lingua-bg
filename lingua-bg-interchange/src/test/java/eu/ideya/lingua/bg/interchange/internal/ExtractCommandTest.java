package eu.ideya.lingua.bg.interchange.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExtractCommandTest {
	@TempDir Path dir;

	private void storageError(ExtractCommand command, boolean competitor) throws IOException {
		var profile = Files.writeString(dir.resolve("profile"), """
			{"schemaVersion":1,"id":"x","version":"1","resource":{"id":"r"},
			"input":{"format":"text"},"fields":[{"target":"x","line":true}]}
			""");
		var input = Files.writeString(dir.resolve("input"), "x");
		var data = dir.resolve("output");
		var report = dir.resolve("report");
		String[] args = {
			"extract", "--profile", profile.toString(), "--input", input.toString(),
			"--output", data.toString(), "--report", report.toString()
		};
		var err = new PrintStream(new ByteArrayOutputStream());
		assertEquals(1, command.run(args, err));
		assertTrue(Files.readString(report).contains("\"event\":\"success\""));
		if(competitor) assertEquals("keep", Files.readString(data));
		else assertTrue(Files.notExists(data));
		try(var paths = Files.list(dir)) {
			assertEquals(competitor ? 4 : 3, paths.count());
		}
	}

	@Test
	void competingPublisher() throws IOException {
		storageError(new ExtractCommand() {
			@Override void publish(Path output, Path staging) throws IOException {
				Files.writeString(output, "keep");
				super.publish(output, staging);
			}
		}, true);
	}

	@Test
	void unsupportedPublication() throws IOException {
		storageError(new ExtractCommand() {
			@Override void publish(Path output, Path staging) {
				throw new UnsupportedOperationException();
			}
		}, false);
	}

	@Test
	void closeFailure() throws IOException {
		storageError(new ExtractCommand() {
			@Override OutputStream createReport(Path report) throws IOException {
				return new FilterOutputStream(super.createReport(report)) {
					@Override public void close() throws IOException {
						super.close();
						throw new IOException();
					}
				};
			}
		}, false);
	}
}
