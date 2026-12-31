package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AuditCliTest {
	private static final String HELP = """
		 usage:  lingua-bg-audit [-a <arg>] [-f <arg>] [-h] [-i <arg>] [-v]

		      Options           Since                  Description            \s
		 -i, --input <arg>       --       Input file, directory, or URL       \s
		 -f, --format <arg>      --       Input format (ttl/freedict)         \s
		 -a, --audit <arg>       --       Comma-separated list of audits to run
		 -h, --help              --       Show help                           \s
		 -v, --version           --       Show version                        \s

		""";

	private static final String HEADING = "Audit: rdf.labels\n\n";
	private static final String PREFIX =
		"@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n";
	private static final String LANGUAGES = HEADING + ": 1\nbg: 2\nen: 1\n";
	private static final String UNKNOWN = "Unknown audit: Optional.empty\n";

	@TempDir Path work;

	@ParameterizedTest
	@EnumSource
	void repeatedRoadmapTriple(Launch launch) throws Exception {
		expect(fixture(launch, "words.ttl"), 0, HEADING + "bg: 5\n", "");
	}

	@ParameterizedTest
	@EnumSource
	void sortedLanguagesIgnoreComment(Launch launch) throws Exception {
		expect(fixture(launch, "multilingual.ttl"), 0, LANGUAGES, "");
	}

	@ParameterizedTest
	@EnumSource
	void emptyGraph(Launch launch) throws Exception {
		Files.createFile(work.resolve("empty.ttl"));
		expect(launch.cli(work, "-i", "empty.ttl", "-f", "ttl/x"), 0, HEADING, "");
	}

	@ParameterizedTest
	@EnumSource
	void distinctSubjects(Launch launch) throws Exception {
		var result = graph(launch, """
			<one> rdfs:label "книга"@bg .
			<two> rdfs:label "книга"@bg .
			""");
		expect(result, 0, HEADING + "bg: 2\n", "");
	}

	@ParameterizedTest
	@EnumSource
	void languageTagCase(Launch launch) throws Exception {
		var result = graph(launch, """
			<one> rdfs:label "x"@BG, "x"@bg, "y"@Bg, "z"@EN-us .
			""");
		expect(result, 0, HEADING + "bg: 2\nen-US: 1\n", "");
	}

	@ParameterizedTest
	@EnumSource
	void implicitBaseIsWorkingDirectory(Launch launch) throws Exception {
		var absolute = work.resolve("thing").toUri().toASCIIString();
		var result = graph(launch, """
			<thing> rdfs:label "x"@bg .
			<%s> rdfs:label "x"@bg .
			""".formatted(absolute));
		expect(result, 0, HEADING + "bg: 1\n", "");
	}

	private Launch.Result graph(Launch launch, String statements) throws Exception {
		Files.createDirectory(work.resolve("input"));
		Files.writeString(work.resolve("input/graph.ttl"), PREFIX + statements);
		return launch.cli(work, "-i", "input/graph.ttl", "-f", "ttl");
	}

	private Launch.Result fixture(Launch launch, String name) throws Exception {
		Files.copy(Path.of("src/test/resources", name), work.resolve(name));
		return launch.cli(work, "-i", name, "-f", "ttl");
	}

	@ParameterizedTest
	@EnumSource
	void explicitAndMixedSelection(Launch launch) throws Exception {
		var name = "multilingual.ttl";
		Files.copy(Path.of("src/test/resources", name), work.resolve(name));
		var explicit = launch.cli(work, "-i", name, "-f", "ttl", "-a", "rdf.labels");
		expect(explicit, 0, LANGUAGES, "");
		var mixed = launch.cli(work, "-i", name, "-f", "ttl", "-a", "UNKNOWN,rdf.labels");
		expect(mixed, 0, LANGUAGES, UNKNOWN);
	}

	@ParameterizedTest
	@EnumSource
	void repeatedSelection(Launch launch) throws Exception {
		Files.createFile(work.resolve("empty.ttl"));
		var result = launch.cli(
			work, "-i", "empty.ttl", "-f", "ttl/", "-a", "UNKNOWN,rdf.labels,rdf.labels"
		);
		expect(result, 0, HEADING.repeat(2), UNKNOWN);
	}

	@ParameterizedTest
	@EnumSource
	void unknownSelectionSkipsMissingFile(Launch launch) throws Exception {
		var result = launch.cli(work, "-i", "absent.ttl", "-f", "ttl", "-a", "UNKNOWN");
		expect(result, 0, "", UNKNOWN);
	}

	@ParameterizedTest
	@EnumSource
	void missingAndUnsupportedFormat(Launch launch) throws Exception {
		Files.createFile(work.resolve("empty.ttl"));
		expect(launch.cli(work, "-i", "empty.ttl"), 3, "", "Unknown format\n");
		var result = launch.cli(work, "-i", "empty.ttl", "-f", "freedict");
		expect(result, 3, "", "Unknown format\n");
	}

	@ParameterizedTest
	@EnumSource
	void missingFile(Launch launch) throws Exception {
		expectFailure(launch.cli(work, "-i", "absent.ttl", "-f", "ttl"), "FileNotFoundException");
	}

	@ParameterizedTest
	@EnumSource
	void malformedTurtle(Launch launch) throws Exception {
		expectFailure(graph(launch, "bad turtle"), "RiotException");
	}

	@ParameterizedTest
	@EnumSource
	void nonliteralLabel(Launch launch) throws Exception {
		expectFailure(graph(launch, "<one> rdfs:label <two> ."), "LiteralRequiredException");
	}

	@ParameterizedTest
	@EnumSource
	void usage(Launch launch) throws Exception {
		expect(launch.cli(work, "--help"), 0, HELP, "");
		expect(launch.cli(work), 0, HELP, "");
		expect(
			launch.cli(work, "-f", "ttl"),
			0,
			HELP,
			"Missing input. Specify file, directory, or URL\n\n"
		);
	}

	@ParameterizedTest
	@EnumSource
	void version(Launch launch) throws Exception {
		expect(launch.cli(work, "--version"), 0, "lingua-bg-audit 0.1.0-SNAPSHOT\n", "");
	}

	@ParameterizedTest
	@EnumSource
	void invalidOption(Launch launch) throws Exception {
		expectFailure(launch.cli(work, "--bogus"), "Unrecognized option: --bogus");
	}

	private static void expect(Launch.Result result, int status, String out, String err) {
		result.expectStatus(status);
		assertEquals(out, result.out());
		assertEquals(err, result.err());
	}

	private static void expectFailure(Launch.Result result, String diagnostic) {
		result.expectStatus(1);
		assertTrue(result.err().contains(diagnostic), result::err);
		assertFalse(result.out().contains("Audit:"), result::out);
		assertFalse(result.out().lines().anyMatch(line -> line.matches(".*: [0-9]+")), result::out);
	}
}
