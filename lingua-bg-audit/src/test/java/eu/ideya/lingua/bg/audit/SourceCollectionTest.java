package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.audit.SourceCollection.Input;
import eu.ideya.lingua.bg.audit.SourceCollection.LoadException;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SourceCollectionTest {
	private SourceCollection load(byte[] bytes) throws LoadException {
		return SourceCollection.load(new ByteArrayInputStream(bytes) {
			@Override public void close() { throw new AssertionError(); }
		});
	}

	private void invalid(byte[] bytes) {
		var failure = assertThrows(LoadException.class, () -> load(bytes));
		assertEquals(LoadException.Reason.INVALID_COLLECTION, failure.reason());
	}

	@Test
	void independentSides(@TempDir Path work) throws Exception {
		var f = new CollectionFixture(work.resolve("left"));
		f.add("z", new byte[0]);
		f.add("a", new byte[1]);
		String text = f.collection.toString();
		var left = load(text.getBytes(UTF_8));
		var right = load(text.replace("r1", "r2").getBytes(UTF_8));
		assertEquals("r1", left.revision());
		assertEquals("r2", right.revision());
		assertEquals(CollectionFixture.hash(text.getBytes(UTF_8)), left.sha256());
		assertEquals(List.of("z", "a"), left.inputs().stream().map(Input::id).toList());
		assertThrows(UnsupportedOperationException.class, left.inputs()::clear);
		assertThrows(UnsupportedOperationException.class, left.inputs().getFirst().fields()::clear);
	}

	@Test
	void invalidCollections(@TempDir Path work) throws Exception {
		var f = new CollectionFixture(work.resolve("side"));
		f.add("one", new byte[0]);
		f.add("two", new byte[0]);
		String text = f.collection.toString();
		String hash = CollectionFixture.hash(new byte[0]);
		for (String value : List.of(
			"\ufeff" + text, text + "{}", text.replace("two", "one"),
			text.replace("UTF-8", "utf8"), text.replace("one.private", "\\ud800"),
			text.replace(hash, hash.toUpperCase()), text.replace(hash, hash.substring(1)),
			text.replace("lemma", "lemma\",\"lemma"), text.replace("sha256", "pin"),
			text.replaceFirst("1", "1.0"), text.replaceFirst("1", "true"),
			"{\"id\":\"side\"," + text.substring(1), "[".repeat(33) + "]".repeat(33),
			text + " ".repeat(1 << 20)
		)) invalid(value.getBytes(UTF_8));
		byte[] bad = text.getBytes(UTF_8);
		bad[text.indexOf("one.private")] = -1;
		invalid(bad);
		var version = text.replaceFirst("1", "2").getBytes(UTF_8);
		var error = assertThrows(LoadException.class, () -> load(version));
		assertEquals(LoadException.Reason.UNSUPPORTED_VERSION, error.reason());
	}

	@Test
	void unsafeReferences(@TempDir Path work) throws Exception {
		var f = new CollectionFixture(work.resolve("side"));
		var entry = f.add("one", new byte[0]);
		var other = f.add("two", new byte[0]);
		other.getAsJsonObject("profile").addProperty("path", "one.private/map.json");
		invalid(f.collection.toString().getBytes(UTF_8));
		other.getAsJsonObject("profile").addProperty("path", "one.private-dir/map.json");
		f.load();
		for (String path : List.of(
			"/tmp/x", "C:x", "a\\b", "a//b", "a/", ".", "a/..", "./x", "a\nx",
			"file:x", "https://private", "onemanifest", "oneprofile"
		)) {
			entry.addProperty("artifact", path);
			invalid(f.collection.toString().getBytes(UTF_8));
		}
	}
}
