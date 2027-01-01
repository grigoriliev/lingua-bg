package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

enum Launch {
	CLASSPATH, MODULE_PATH;

	private List<String> command(String tool, Path caller) throws IOException {
		var command = new ArrayList<String>();
		command.add(Path.of(System.getProperty("java.home"), "bin", tool).toString());
		var classes = Path.of("target/classes").toAbsolutePath();
		var runtime = Files.readString(Path.of("target/runtime-path.txt")).strip();
		var path = classes + File.pathSeparator + runtime;
		if (caller != null) {
			path = caller + File.pathSeparator + path;
		}
		if (this == MODULE_PATH) {
			command.addAll(List.of("--module-path", path));
			if (tool.equals("java")) {
				command.addAll(List.of("--add-modules", "ALL-MODULE-PATH"));
			}
		} else {
			command.addAll(List.of("-cp", path));
		}
		return command;
	}

	void checkCaller(Path work) throws Exception {
		var source = Path.of("src/test/resources/caller").toAbsolutePath();
		var output = work.resolve("compiled");
		var compile = command("javac", null);
		compile.addAll(List.of("-encoding", "UTF-8", "-d", output.toString()));
		if (this == MODULE_PATH) {
			compile.add(source.resolve("module-info.java").toString());
		}
		compile.add(source.resolve("Caller.java").toString());
		run(work, compile).expectStatus(0);

		StressFixture.write(work);
		var inventory = new CollectionFixture(work.resolve("inventory"));
		inventory.roadmap();
		Files.writeString(work.resolve("inventory.json"), inventory.collection.toString());
		var forms = new CollectionFixture(work.resolve("forms"));
		forms.forms();
		Files.writeString(work.resolve("forms.json"), forms.collection.toString());
		var features = new CollectionFixture(work.resolve("features"));
		features.features();
		Files.writeString(features.root.resolve("collection.json"), features.collection.toString());
		var projected = new CollectionFixture(work.resolve("projected"));
		projected.projections();
		Files.writeString(work.resolve("projected.json"), projected.collection.toString());
		var fixture = new CollectionFixture(work.resolve("tree"));
		fixture.add("caller", new byte[0]);
		Files.writeString(work.resolve("side.json"), fixture.collection.toString());
		var java = command("java", output);
		java.add("-ea");
		if (this == MODULE_PATH) {
			java.addAll(List.of("-m", "audit.caller/caller.Caller"));
		} else {
			java.add("caller.Caller");
		}
		run(work, java).expectStatus(0);
	}

	Result cli(Path work, String... args) throws Exception {
		var java = command("java", null);
		var main = LinguaBGAudit.class.getName();
		if (this == MODULE_PATH) {
			java.addAll(List.of("-m", "eu.ideya.lingua.bg.audit/" + main));
		} else {
			java.add(main);
		}
		java.addAll(List.of(args));
		return run(work, java);
	}

	record Result(int status, String out, String err) {
		void expectStatus(int expected) {
			assertEquals(expected, status, this::toString);
		}
	}

	private static Result run(Path work, List<String> command) throws Exception {
		var out = work.resolve("stdout");
		var err = work.resolve("stderr");
		var process = new ProcessBuilder(command).directory(work.toFile())
			.redirectOutput(out.toFile()).redirectError(err.toFile()).start();
		try {
			if (!process.waitFor(30, TimeUnit.SECONDS)) {
				fail("Timed out running " + command);
			}
			return new Result(process.exitValue(), read(out), read(err));
		} finally {
			if (process.isAlive()) {
				process.destroyForcibly().waitFor();
			}
		}
	}

	private static String read(Path file) throws IOException {
		return Files.readString(file).replace("\r\n", "\n");
	}
}
