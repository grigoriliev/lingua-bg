package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.SourceManifestTest.example;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SourceCommandTest {
	private static final String HEADER = """
		Source demo-001
		Release 1.0
		Layer lexical-annotations
		Language bg
		""";
	private static final String EXCLUDED =
		"Excluded record-order record-identifiers source-positions\n";
	private static final String FILE = "private.json";

	@TempDir Path work;

	private void check(
		Launch launch, String verb, int status, String out, String err
	) throws Exception {
		var result = launch.cli(work, "source", verb, "--manifest", FILE);
		assertEquals(new Launch.Result(status, out, err), result);
	}

	@ParameterizedTest
	@EnumSource
	void restricted(Launch launch) throws Exception {
		Files.writeString(work.resolve(FILE), example("restricted"));
		check(launch, "validate", 0, "VALID\n", "");
		String summary = HEADER + """
			Process PERMITTED features lemma upos
			Transform PERMITTED features lemma upos
			Retain RESTRICTED lemma
			Compare RESTRICTED lemma
			Trace RESTRICTED lemma
			Export RESTRICTED lemma
			Redistribute PROHIBITED
			""" + EXCLUDED;
		check(launch, "explain", 0, summary, "");
	}

	@ParameterizedTest
	@EnumSource
	void blocked(Launch launch) throws Exception {
		String denied = example("restricted").replace("\"process\": true", "\"process\": false");
		for (boolean review : List.of(true, false)) {
			Files.writeString(work.resolve(FILE), review ? example("unresolved") : denied);
			String reason = review ? "REVIEW_REQUIRED\n" : "PERMISSION_DENIED\n";
			String status = review ? " UNRESOLVED\n" : " PROHIBITED\n";
			String summary = HEADER;
			for (String use : List.of(
				"Process", "Transform", "Retain", "Compare", "Trace", "Export", "Redistribute"
			)) {
				summary += use + status;
			}
			check(launch, "validate", 1, "", reason);
			check(launch, "explain", 0, summary + EXCLUDED + "Reason " + reason, "");
		}
	}

	@ParameterizedTest
	@EnumSource
	void invalidFiles(Launch launch) throws Exception {
		var path = work.resolve(FILE);
		for (String verb : List.of("validate", "explain")) {
			check(launch, verb, 1, "", "MANIFEST_IO\n");
			Files.writeString(path, "{private secret");
			check(launch, verb, 1, "", "INVALID_MANIFEST\n");
			Files.writeString(path, example("restricted").replaceFirst("1", "2"));
			check(launch, verb, 1, "", "UNSUPPORTED_VERSION\n");
			Files.delete(path);
		}
	}

	@ParameterizedTest
	@EnumSource
	void usageBeforeAccess(Launch launch) throws Exception {
		var usage = "Usage: lingua-bg-audit source (validate|explain) --manifest FILE\n";
		for (String args : List.of(
			"source", "source private", "source validate --manifest", "source explain --manifest -",
			"source validate --manifest file:private", "source explain --manifest https://private",
			"source validate --manifest private --manifest other", "source explain --manifest x y",
			"source validate --input private"
		)) {
			assertEquals(new Launch.Result(2, "", usage), launch.cli(work, args.split(" ")));
		}
	}

	@ParameterizedTest
	@EnumSource
	void verify(Launch launch) throws Exception {
		var fixture = new CollectionFixture(work.resolve("tree"));
		fixture.add("test", new byte[0]);
		var file = work.resolve(FILE);
		Files.writeString(file, fixture.collection.toString());
		var args = "source verify --collection private.json --root tree --run run".split(" ");
		assertEquals(new Launch.Result(0, "VERIFIED\n", ""), launch.cli(work, args));
		var log = Files.readString(work.resolve("run/report.jsonl"));
		assertTrue(log.contains("\"kind\":\"UNPACKAGED\""));
		assertEquals(new Launch.Result(1, "", "OUTPUT_IO\n"), launch.cli(work, args));
		Files.writeString(fixture.root.resolve("test.private"), "private");
		args[7] = "changed";
		assertEquals(new Launch.Result(1, "", "DIGEST_MISMATCH\n"), launch.cli(work, args));
		Files.writeString(file, "{}");
		assertEquals(new Launch.Result(1, "", "INVALID_COLLECTION\n"), launch.cli(work, args));
		Files.delete(file);
		assertEquals(new Launch.Result(1, "", "INPUT_IO\n"), launch.cli(work, args));
	}

	@ParameterizedTest
	@EnumSource
	void verifyUsage(Launch launch) throws Exception {
		String usage =
			"Usage: lingua-bg-audit source verify --collection FILE --root DIR --run DIR\n";
		for (String options : List.of(
			"", "--collection file --root tree", "--collection x --root y --root z",
			"--root x --collection y --run z", "--collection x --root y --run z extra",
			"--collection - --root y --run z", "--collection x --root https://x --run z",
			"--collection x --root y --run file:x"
		)) {
			var args = ("source verify " + options).split(" ");
			assertEquals(new Launch.Result(2, "", usage), launch.cli(work, args));
		}
	}
}
