package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.SourceManifest.LoadException.Reason.INVALID_MANIFEST;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.SourceManifest.LoadException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SourceManifestTest {
	static String example(String name) throws IOException {
		return Files.readString(Path.of("src/main/resources/source", name + ".json"));
	}

	static SourceManifest load(String text) throws LoadException {
		var input = new Borrowed(text.getBytes(UTF_8));
		try {
			return SourceManifest.load(input);
		} finally {
			assertFalse(input.closed);
		}
	}

	private static class Borrowed extends ByteArrayInputStream {
		boolean closed;

		Borrowed(byte[] bytes) {
			super(bytes);
		}

		@Override
		public void close() {
			closed = true;
		}
	}

	private void invalid(String text) {
		var error = assertThrows(LoadException.class, () -> load(text));
		assertEquals(INVALID_MANIFEST, error.reason());
	}

	@Test
	void examples() throws Exception {
		var reviewed = load(example("reviewed"));
		var links = reviewed.family().derivations();
		assertEquals(2, links.size());
		assertEquals(SourceDerivation.Certainty.UNCERTAIN, links.getLast().certainty());
		assertEquals("merge", links.getLast().method());
		assertEquals(List.of("Keep this notice"), reviewed.rights().notices());
		var restricted = load(example("restricted"));
		assertEquals(SourceFamily.Ancestry.UNKNOWN, restricted.family().ancestry());
		assertEquals(reviewed.identity().artifactSha256(), restricted.identity().artifactSha256());
		assertTrue(load(example("unresolved")).rights().reviewReference().isEmpty());
		invalid(example("invalid"));
	}

	@Test
	void strictTypesNamesAndUnicode() throws Exception {
		var json = example("restricted");
		for (String replacement : List.of(
			"\"true\"", "null", "1", "TRUE", "true,\"pro\\u0063ess\":false", "true,\"extra\":true"
		)) {
			var literal = java.util.regex.Matcher.quoteReplacement(replacement);
			invalid(json.replaceFirst("true", literal));
		}
		invalid(json.replace("retainRecordOrder", "other"));
		invalid(json.replace("unknown", "derived"));
		invalid(json.replace("reviewed", "REVIEWED"));
		invalid(json.replace("demo-001", "*"));
		invalid(json.replace("aaa", "AAA"));
		invalid(json.replace("demo-001", "x".repeat(129)));
		invalid(json.replace("Synthetic", "\\ud800"));
		invalid(json.replace("Synthetic", "\\u0000"));
		invalid(json.replace("Synthetic example", "  "));
		invalid(json.replaceFirst("1", "1.0"));
		invalid(json.replaceFirst("1", "\"1\""));
		invalid(json.replaceFirst("\"lemma\"", "\"other\""));
		invalid("\ufeff" + json);
		invalid(json + "{}");
		invalid(json + " // trailing");
		var valid = json.replace("demo-001", "x".repeat(128)).replace("Synthetic", "📚 бг");
		assertEquals("📚 бг example", load(valid).rights().credit());
		var bytes = json.getBytes(UTF_8);
		bytes[json.indexOf("Synthetic")] = (byte) 0xff;
		var input = new Borrowed(bytes);
		var failure = assertThrows(LoadException.class, () -> SourceManifest.load(input));
		assertEquals(INVALID_MANIFEST, failure.reason());
		assertFalse(input.closed);
		var version = assertThrows(LoadException.class, () -> load(json.replaceFirst("1", "2")));
		assertEquals(LoadException.Reason.UNSUPPORTED_VERSION, version.reason());
	}

	@Test
	void boundsAndIo() throws Exception {
		var json = example("restricted");
		var padded = json + " ".repeat((1 << 20) - json.getBytes(UTF_8).length);
		load(padded);
		invalid(padded + " ");
		var nested = "[".repeat(32) + "]".repeat(32);
		ManifestLoader.parse(nested);
		assertThrows(IOException.class, () -> ManifestLoader.parse("[" + nested + "]"));
		invalid("[" + nested + "]");
		var input = new InputStream() {
			public int read() throws IOException {
				throw new IOException("private");
			}

			public void close() {
				throw new AssertionError();
			}
		};
		var failure = assertThrows(LoadException.class, () -> SourceManifest.load(input));
		assertEquals(LoadException.Reason.MANIFEST_IO, failure.reason());
	}

	@Test
	void constructionAndCrossFieldChecks() throws Exception {
		var m = load(example("reviewed"));
		var id = m.identity();
		var self = new SourceDerivation(
			id.id(),
			id.release(),
			id.distribution(),
			id.layer().id(),
			"x",
			SourceDerivation.Certainty.CONFIRMED
		);
		var family = new SourceFamily("f", SourceFamily.Ancestry.DERIVED, List.of(self));
		assertThrows(IllegalArgumentException.class, () ->
			new SourceManifest(id, m.name(), family, m.rights(), m.policy())
		);
		assertThrows(IllegalArgumentException.class, () ->
			new SourceFamily("f", SourceFamily.Ancestry.UNKNOWN, List.of(self))
		);
		assertThrows(IllegalArgumentException.class, () ->
			new UsagePolicy(
				Map.of(),
				"bg",
				Set.of("lemma"),
				Map.of(UsagePolicy.Operation.RETAIN, Set.of("x")),
				UsagePolicy.Evidence.NONE
			)
		);
		assertThrows(IllegalArgumentException.class, () ->
			new SourceIdentity("s", "1", "d", "abc", id.layer())
		);
	}
}
