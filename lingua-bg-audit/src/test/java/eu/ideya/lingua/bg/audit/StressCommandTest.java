package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.StressFixture.B;
import static eu.ideya.lingua.bg.audit.StressInputTest.nested;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ideya.lingua.bg.audit.Launch.Result;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class StressCommandTest {
	@TempDir Path work;

	private static final String JSON = """
		{"schemaVersion":1,"payloads":%d,"records":%d,"eligible":%d,"marked":%d,"unmarked":%d,\
		"multiple":0,"headers":%d,"layout":0,"phrases":0,"standaloneGraveI":0,"malformed":0,\
		"other":0,"coverage":%s}
		""";

	private void check(Launch launch, Result expected, String command) throws Exception {
		assertEquals(expected, launch.cli(work, command.split(" ", -1)));
		assertEquals(expected.out(), Files.readString(work.resolve("stdout")));
		assertEquals(expected.err(), Files.readString(work.resolve("stderr")));
	}

	@ParameterizedTest
	@EnumSource
	void direct(Launch launch) throws Exception {
		StressFixture.write(work);
		var text = "stress --input A.zip --format text --member ";
		var a = JSON.formatted(1, 6, 6, 5, 1, 0, "\"5/6\"");
		check(launch, new Result(0, a, ""), text + "words.txt");
		check(launch, new Result(1, "", "SELECTION_FAILED\n"), text + "missing");
		Files.createFile(work.resolve("empty"));
		var empty = JSON.formatted(1, 0, 0, 0, 0, 0, "null");
		check(launch, new Result(0, empty, ""), "stress --input empty --format text");
		var dic = "stress --input nested --format hunspell-dic --member data.tar --member bg.dic";
		var file = Files.write(work.resolve("nested"), nested(B, B));
		check(launch, new Result(0, JSON.formatted(2, 12, 10, 6, 4, 2, "\"6/10\""), ""), dic);
		Files.write(file, nested(B, new byte[] {-1}));
		check(launch, new Result(1, "", "RECORD_FAILED\n"), dic);
	}

	@ParameterizedTest
	@EnumSource
	void reviewed(Launch launch) throws Exception {
		var fixture = new CollectionFixture(work.resolve("root"));
		fixture.forms();
		var file = Files.writeString(work.resolve("side"), fixture.collection.toString());
		var command = "stress --collection side --root root";
		check(launch, new Result(0, JSON.formatted(2, 12, 11, 8, 3, 1, "\"8/11\""), ""), command);
		var entry = fixture.collection.getAsJsonArray("inputs").get(1).getAsJsonObject();
		var manifest = fixture.metadata(entry, "manifest");
		manifest.getAsJsonObject("permissions").addProperty("transform", false);
		fixture.pin(entry, "manifest", manifest);
		Files.writeString(file, fixture.collection.toString());
		check(launch, new Result(1, "", "PERMISSION_DENIED\n"), command);
		Files.writeString(file, "{}");
		check(launch, new Result(1, "", "INVALID_COLLECTION\n"), command);
	}

	@ParameterizedTest
	@EnumSource
	void projected(Launch launch) throws Exception {
		var fixture = new CollectionFixture(work.resolve("root"));
		fixture.projections();
		var file = Files.writeString(work.resolve("side"), fixture.collection.toString());
		var command = "stress --collection side --root root";
		check(launch, new Result(0, JSON.formatted(2, 5, 4, 3, 1, 1, "\"3/4\""), ""), command);
		fixture.projection("bad", new byte[] {-1}, CollectionFixture.XML, CollectionFixture.TEXTS);
		Files.writeString(file, fixture.collection.toString());
		check(launch, new Result(1, "", "RECORD_FAILED\n"), command);
	}

	@ParameterizedTest
	@EnumSource
	void syntax(Launch launch) throws Exception {
		var usage = "Usage: lingua-bg-audit stress (--input FILE --format FORMAT " +
			"[--member NAME]... | --collection FILE --root DIR)\n";
		for (var args : List.of(
			"--input a --format tsv", "--input a --format xml", "--input a",
			"--input - --format text", "--collection https://a --root b",
			"--input a --format hunspell-aff", "--input a --format text --member ",
			"--format text --input a", "--collection a --root b --member c",
			"--input a --format text --format text", "--input a --format text --other x"
		)) {
			check(launch, new Result(2, "", usage), "stress " + args);
		}
	}
}
