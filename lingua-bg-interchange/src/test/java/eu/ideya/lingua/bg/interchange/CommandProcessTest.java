package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import java.io.File;
import java.lang.module.ResolvedModule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommandProcessTest {
	@Test
	void packagedFormats() throws Exception {
		String lines = """
			conllu read,write
			csv read,write
			hunspell-aff read,write
			hunspell-dic read,write
			json read,write
			jsonl read,write
			nq read,write
			nt read,write
			text read,write
			tsv read,write
			ttl read,write
			xml read,write
			""";
		check("formats", 0, lines.replace("\n", System.lineSeparator()), "");
	}

	@Test
	void packagedHelp() throws Exception {
		String help = """
			Usage: LinguaBGInterchange --help | formats | (inspect | list) --input PATH [options]
			       extract --profile PROFILE --input INPUT --output DATA --report REPORT [--records]
			extract  Project a local resource to JSON Lines with a separate report.
			formats  List format identifiers and supported directions (read,write).
			Packaged Java readers and writers support conllu, csv, hunspell-aff, \
			hunspell-dic, json, jsonl, nq, nt, text, tsv, ttl and xml.
			inspect  Show outer layers through the first archive or payload only.
			list     List payloads in order. Repeat --member NAME for exact nested selection.
			Options  --outer auto|plain|gzip|bzip2|xz|zip|tar
			         --max-depth N (8, maximum 64) --max-entries N (100000)
			         --max-bytes N (8589934592). Limits are positive and shared.
			""";
		check("--help", 0, help.replace("\n", System.lineSeparator()), "");
	}

	@ParameterizedTest
	@ValueSource(strings = {
		"", "--unknown", "--hel", "-help", "--help=value", "convert", "formats extra",
		"--help formats", "--help --help", "formats --help", "--",
		"inspect", "list --input", "list --input --outer gzip", "inspect --input x --member a",
		"list --input x --outer rar", "list --input x --outer ZIP", "list --input x --unknown y",
		"list --input x --input y", "list --input x --max-depth 1 --max-depth 2",
		"list --input x --max-depth 65", "list --input x --max-entries -1",
		"list --input x --max-bytes 0", "list --input x --max-entries 9223372036854775808",
		"list --input x --max-depth 4294967297", "list --input x --max-bytes +1",
		"list --input x extra", "list --input x --member"
	})
	void invalidInvocationPrintsOnlyUsageOnStandardError(String arguments) throws Exception {
		String usage = "Usage: LinguaBGInterchange --help | formats"
			+ " | (inspect | list) --input PATH [options]" + System.lineSeparator()
			+ "       extract --profile PROFILE --input INPUT --output DATA"
			+ " --report REPORT [--records]";
		check(arguments, 2, "", usage + System.lineSeparator());
	}

	private void check(
		String arguments, int status, String stdout, String stderr
	) throws Exception {
		var java = Path.of(System.getProperty("java.home"), "bin", "java");
		var main = LinguaBGInterchange.class;
		String path = ModuleLayer.boot().configuration().modules().stream()
			.map(ResolvedModule::reference)
			.flatMap(ref -> ref.location().stream())
			.filter(uri -> uri.getScheme().equals("file"))
			.map(uri -> Path.of(uri).toString())
			.collect(Collectors.joining(File.pathSeparator));
		if(!main.getModule().isNamed()) path = System.getProperty("java.class.path");
		var builder = new ProcessBuilder(java.toString(), "-cp", path, main.getName());
		if(!arguments.isEmpty()) builder.command().addAll(List.of(arguments.split(" ")));

		Process process = builder.start();
		String output = new String(process.getInputStream().readAllBytes(), UTF_8);
		String error = new String(process.getErrorStream().readAllBytes(), UTF_8);
		assertEquals(status, process.waitFor(), error);
		assertEquals(stdout, output);
		assertEquals(stderr, error);
	}

	@Test
	void repeatedSelections(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("input");
		Files.write(file, ArchiveTest.nested());
		String list = "list --input " + file;
		check(list, 0, "zip+gzip\t2\tdata/a.gz\nzip+tar\t3\tmore.tar\t1\tb\n", "");
		check(list + " --member more.tar --member b", 0, "zip+tar\t3\tmore.tar\t1\tb\n", "");
	}

	@Test
	void inventoryAndFailure(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("input");
		String list = "list --input " + file;
		String inspect = "inspect --input " + file;
		check(list, 1, "", "Expected a regular file\n");
		Files.write(file, ArchiveTest.zip());
		check(list, 0, "", "");
		check(list + " --member missing", 1, "", "No matching member\n");
		Files.write(file, ArchiveTest.zip(new Item("данни/a"), new Item("../bad")));
		check(inspect, 0, "zip\n", "");
		check(list, 1, "zip\t1\tданни/a\n", "Unsafe archive member name\n");
		byte[] bad = ArchiveTest.zip(new Item("a", new byte[] {42}));
		bad[32] ^= 1;
		Files.write(file, bad);
		check(inspect, 0, "zip\n", "");
		check(list, 1, "zip\t1\ta\n", "ZIP size or CRC mismatch\n");
	}
}
