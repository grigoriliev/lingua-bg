package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ideya.lingua.bg.audit.Launch.Result;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ComparisonCommandTest {
	@TempDir Path work;

	private static final String COMMAND = "compare --a --input A.zip --format text " +
		"--member words.txt --language bg --role form --b --input B.zip --format hunspell-dic " +
		"--member bg.dic --language bg --role form --from A";

	private static final String JSON = """
		{"schemaVersion":1,"from":"A","a":{"schemaVersion":1,"payloads":1,"records":6,\
		"eligible":6,"marked":5,"unmarked":1,"multiple":0,"headers":0,"layout":0,"phrases":0,\
		"standaloneGraveI":0,"malformed":0,"other":0,"coverage":"5/6","keys":5,"markedKeys":4},\
		"b":{"schemaVersion":1,"payloads":1,"records":6,"eligible":5,"marked":3,"unmarked":2,\
		"multiple":0,"headers":1,"layout":0,"phrases":0,"standaloneGraveI":0,"malformed":0,\
		"other":0,"coverage":"3/5","keys":5,"markedKeys":3},"decisions":{"ABSENT":1,\
		"UNMARKED_ONLY":1,"DISJOINT":1,"PARTIAL":0,"COVERED":1}}
		""";

	void check(Launch launch, String command, Result expected) throws Exception {
		assertEquals(expected, launch.cli(work, command.split(" ")));
		assertEquals(expected.out(), Files.readString(work.resolve("stdout")));
		assertEquals(expected.err(), Files.readString(work.resolve("stderr")));
	}

	@ParameterizedTest
	@EnumSource
	void compare(Launch launch) throws Exception {
		StressFixture.write(work);
		for (var mode : List.of("", " --findings tsv --run t", " --findings jsonl --run j")) {
			check(launch, COMMAND + mode, new Result(0, JSON, ""));
		}
		var b = new CollectionFixture(work.resolve("b"));
		b.add("words", "книга\nвода́\nвълна́\nград\nрека́".getBytes(UTF_8));
		Files.writeString(work.resolve("side"), b.collection.toString());
		var mixed = COMMAND.substring(0, COMMAND.indexOf("--b")) +
			"--b --collection side --root b ";
		check(launch, mixed + "--from A", new Result(1, "", "INCOMPATIBLE_ROLE\n"));
		var mapped = JSON.replace("6,\"eligible\":5", "5,\"eligible\":5")
			.replace("headers\":1", "headers\":0");
		check(launch, mixed + "--map form=lemma --from A", new Result(0, mapped, ""));
	}

	@ParameterizedTest
	@EnumSource
	void syntaxBeforeAccess(Launch launch) throws Exception {
		String usage = "Usage: lingua-bg-audit compare --a SIDE --b SIDE " +
			"[--map ROLE=ROLE] --from A|B [--findings jsonl|tsv --run DIR]\n";
		for (var invalid : List.of(
			COMMAND.replace("--language bg ", ""), COMMAND.replace("A.zip", "https://private"),
			COMMAND.replace("--role form", "--role form --role form"),
			COMMAND.replace("--from A", "--unknown A"), COMMAND + " --findings tsv",
			COMMAND + " --run private", "compare --a --collection missing --root tree --from A"
		)) {
			check(launch, invalid, new Result(2, "", usage));
		}
	}
}
