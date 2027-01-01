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

class ProfileCommandTest {
	@TempDir Path work;

	private void check(Launch launch, Result expected, String command) throws Exception {
		assertEquals(expected, launch.cli(work, command.split(" ", -1)));
		assertEquals(expected.out(), Files.readString(work.resolve("stdout")));
		assertEquals(expected.err(), Files.readString(work.resolve("stderr")));
	}

	@ParameterizedTest
	@EnumSource
	void profile(Launch launch) throws Exception {
		var f = new CollectionFixture(work.resolve("root"));
		f.features("rows", "form\nград".getBytes(UTF_8), false, "form");
		var file = Files.writeString(work.resolve("side"), f.collection.toString());
		var command = "profile --collection side --root root";
		var line = """
			{"schemaVersion":1,"collectionId":"side","inputs":[{"inputId":"rows",\
			"progress":{"payloads":1,"decoded":2,"completed":2,"filtered":1,"accepted":1},\
			"units":{"analysis":1,"entry":null,"lemma":null,"form":1,"spelling":1,"paradigm":null,\
			"multiword":null,"title":null,"subword":null},"blanks":{"lemma":null,"form":0},\
			"features":{"pos":null,"tag":null,"stress":{"unit":"form","eligible":1,"observed":0,\
			"missing":1,"unverified":0,"conflicting":0,"excluded":{"layout":0,"phrases":0,\
			"standaloneGraveI":0,"malformed":0,"other":0}},"pronunciation":null,"notation":null,\
			"syllabification":null,"sense":null,"translation":null,"identifier":null,\
			"frequency":null,"scale":null}}]}
			""";
		var result = LexicalFeatureCoverage.profile(f.load(), f.root);
		assertEquals(line, ProfileCommand.json(result) + "\n");
		check(launch, new Result(0, line, ""), command);
		var bad = "form\ttag\nprivate\tx\nsecret";
		f.features("later", bad.getBytes(UTF_8), false, "form", "tag");
		Files.writeString(file, f.collection.toString());
		check(launch, new Result(1, "", """
			{"schemaVersion":1,"code":"RECORD_FAILED","progress":{"payloads":1,"decoded":3,\
			"completed":2,"filtered":1,"accepted":1},"unread":null}
			"""), command);
		Files.writeString(file, "{}");
		check(launch, new Result(1, "", """
			{"schemaVersion":1,"code":"INVALID_COLLECTION","progress":null,"unread":null}
			"""), command);
	}

	@ParameterizedTest
	@EnumSource
	void usage(Launch launch) throws Exception {
		var usage = "Usage: lingua-bg-audit profile --collection FILE --root DIR\n";
		for (var args : List.of(
			"--collection a", "--root b --collection a", "--collection a --collection a",
			"--collection a --root b extra", "--collection - --root b",
			"--collection a --root https://private"
		)) {
			check(launch, new Result(2, "", usage), "profile " + args);
		}
	}
}
