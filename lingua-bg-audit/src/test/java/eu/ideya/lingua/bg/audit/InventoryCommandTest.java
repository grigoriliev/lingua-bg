package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class InventoryCommandTest {
	@ParameterizedTest
	@EnumSource
	void golden(Launch launch, @TempDir Path work) throws Exception {
		var f = new CollectionFixture(work.resolve("tree"));
		f.words("a", "дом\nДом", "unknown");
		Files.writeString(work.resolve("c"), f.collection.toString());
		var hash = CollectionFixture.hash("дом\nДом".getBytes(UTF_8));
		var row = """
			{"schemaVersion":1,"collectionId":"side","inputs":[{"inputId":"a",\
			"source":{"id":"demo-001","release":"1.0","distribution":"demo-tsv",\
			"artifactSha256":"%s","layer":{"id":"lexical-annotations","status":"RESOLVED"}},\
			"familyId":"unknown","credit":"Credit a","notices":["Local use"],\
			"introducesFamily":false,"headers":0,"roles":[{"role":"form","counts":\
			{"marked":0,"unmarked":2,"multiple":0,"layout":0,"phrases":0,"standaloneGraveI":0,\
			"malformed":0,"other":0},"rules":[{"rule":"EXACT","size":2,"addedKeys":2},\
			{"rule":"CORE","size":2,"addedKeys":2}]}]}],"families":[],"knownFamilies":0,\
			"unresolvedInputs":1,"sourcePairs":[],"familyPairs":[],"diagnostics":[\
			{"role":"form","category":"WHITESPACE","groups":0},\
			{"role":"form","category":"CASE","groups":1},\
			{"role":"form","category":"STRESS","groups":0},\
			{"role":"form","category":"BOUNDARY","groups":0},\
			{"role":"form","category":"MIXED_SCRIPT","groups":0}]}
			""".formatted(hash);
		var example = """
			,"examples":[{"first":{"value":"Дом","inputs":["a"]},\
			"second":{"value":"дом","inputs":["a"]}}]""";
		var full = row.replace("\"groups\":0}", "\"groups\":0,\"examples\":[]}")
			.replace("\"groups\":1}", "\"groups\":1" + example + "}");
		var aggregate = launch.cli(work, "inventory", "--collection", "c", "--root", "tree");
		assertEquals(new Launch.Result(0, row, ""), aggregate);
		var examples = launch.cli(
			work, "inventory", "--collection", "c", "--root", "tree", "--examples"
		);
		assertEquals(new Launch.Result(0, full, ""), examples);
	}

	@ParameterizedTest
	@EnumSource
	void errors(Launch launch, @TempDir Path work) throws Exception {
		var usage = "Usage: lingua-bg-audit inventory --collection FILE --root DIR [--examples]\n";
		for (var suffix : List.of("--examples --examples", "--foo", "--root tree")) {
			var args = "inventory --collection c --root tree " + suffix;
			assertEquals(new Launch.Result(2, "", usage), launch.cli(work, args.split(" ")));
		}
		var f = new CollectionFixture(work.resolve("tree"));
		f.words("a", "град", "first");
		f.authorize(f.form("b", new byte[] {-1}, false), "second");
		Files.writeString(work.resolve("c"), f.collection.toString());
		var result = launch.cli(work, "inventory", "--collection", "c", "--root", "tree");
		assertEquals(new Launch.Result(1, "", """
			{"schemaVersion":1,"code":"RECORD_FAILED"}
			"""), result);
	}
}
