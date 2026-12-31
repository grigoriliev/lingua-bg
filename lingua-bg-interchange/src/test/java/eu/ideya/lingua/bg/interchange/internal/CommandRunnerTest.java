package eu.ideya.lingua.bg.interchange.internal;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.BuiltInFormats;
import eu.ideya.lingua.bg.interchange.ResourceFormat;
import eu.ideya.lingua.bg.interchange.ResourceReader;
import eu.ideya.lingua.bg.interchange.ResourceRegistry;
import eu.ideya.lingua.bg.interchange.ResourceWriter;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;

class CommandRunnerTest {
	@Test
	void helpDescribesPackagedFormats() {
		assertSuccess(ResourceRegistry.builder().build(), "--help", """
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
			""");
	}

	@Test
	void builtInRegistry() {
		assertSuccess(BuiltInFormats.registry(), "formats", """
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
			""");
	}

	@Test
	void emptyRegistryPrintsNothing() {
		assertSuccess(ResourceRegistry.builder().build(), "formats", "");
	}

	@Test
	void listsEachCapabilityInIdentifierOrder() {
		ResourceReader<String> reader = (input, sink) -> fail();
		ResourceWriter<String> writer = (records, output) -> fail();
		var alpha = new ResourceFormat<>("alpha", String.class);
		var registry = ResourceRegistry.builder()
			.registerWriter(new ResourceFormat<>("zeta", String.class), writer)
			.registerReader(new ResourceFormat<>("beta", String.class), reader)
			.registerReader(alpha, reader)
			.registerWriter(alpha, writer)
			.build();

		assertSuccess(registry, "formats", "alpha read,write\nbeta read\nzeta write\n");
	}

	private void assertSuccess(ResourceRegistry registry, String arg, String expected) {
		var out = new ByteArrayOutputStream();
		var err = new ByteArrayOutputStream();
		int status = CommandRunner.run(
			new String[] {arg},
			registry,
			new PrintStream(out, true, UTF_8),
			new PrintStream(err, true, UTF_8)
		);
		assertEquals(0, status);
		assertEquals(expected.replace("\n", System.lineSeparator()), out.toString(UTF_8));
		assertEquals("", err.toString(UTF_8));
	}
}
