package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import org.apache.commons.cli.DefaultParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommandProcessTest {
	@ParameterizedTest
	@ValueSource(strings = {
		"", "--unknown", "--hel", "-help", "--help=value", "convert", "formats extra",
		"--help formats", "--help --help", "formats --help", "--"
	})
	void invalidInvocationPrintsOnlyUsageOnStandardError(String arguments) throws Exception {
		var java = Path.of(System.getProperty("java.home"), "bin", "java");
		var main = LinguaBGInterchange.class;
		String path = location(main) + File.pathSeparator + location(DefaultParser.class);
		var builder = new ProcessBuilder(java.toString(), "-cp", path, main.getName());
		if(!arguments.isEmpty()) builder.command().addAll(List.of(arguments.split(" ")));

		Process process = builder.start();
		String output = new String(process.getInputStream().readAllBytes(), UTF_8);
		String error = new String(process.getErrorStream().readAllBytes(), UTF_8);
		assertEquals(2, process.waitFor());
		assertEquals("", output);
		assertEquals("Usage: LinguaBGInterchange --help | formats" + System.lineSeparator(), error);
	}

	private static Path location(Class<?> type) throws URISyntaxException {
		return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
	}
}
