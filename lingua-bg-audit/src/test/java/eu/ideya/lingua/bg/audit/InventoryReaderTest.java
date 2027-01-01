package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryReaderTest {
	@TempDir Path work;

	@Test
	void duplicateDictionariesAndDrift() throws Exception {
		var f = new CollectionFixture(work.resolve("tree"));
		var dic = "1\nкнига/A st:кни́га\n".getBytes(UTF_8);
		var bytes = StressInputTest.nested(dic, dic);
		var entry = f.form("a", bytes, true);
		f.authorize(entry, "one");
		var profile = f.metadata(entry, "profile");
		var names = profile.getAsJsonObject("container").getAsJsonArray("members");
		var counts = new StressCounts();
		var roles = Map.of("form", counts);
		var missing = new InventoryReader(f.load(), f.root, false);
		var e = assertThrows(StressException.class, () -> missing.read(0, roles));
		assertEquals("SELECTION_FAILED", e.code());
		names.set(0, new com.google.gson.JsonPrimitive("data.tar"));
		names.add("bg.dic");
		f.pin(entry, "profile", profile);
		var reader = new InventoryReader(f.load(), f.root, false);
		assertEquals(2, reader.read(0, roles));
		assertEquals(2, counts.summary().unmarked());
		var path = f.root.resolve("a.private");
		var stamp = Files.getLastModifiedTime(path);
		bytes[bytes.length - 1]++;
		Files.write(path, bytes);
		Files.setLastModifiedTime(path, stamp);
		assertEquals("DIGEST_MISMATCH", assertThrows(
			VerificationException.class, reader::recheck
		).code());
	}

	@Test
	void separateArraysAndLateFailure() throws Exception {
		var f = new CollectionFixture(work.resolve("tree"));
		f.roles();
		var bad = "<words><entry><form>град</form></entry>";
		var entry = f.features("bad", bad.getBytes(UTF_8), true, "form", "lemma");
		f.authorize(entry, "third");
		var reader = new InventoryReader(f.load(), f.root, false);
		var forms = new StressCounts();
		var lemmas = new StressCounts();
		assertEquals(1, reader.read(0, Map.of("form", forms)));
		var roles = Map.of("form", forms, "lemma", lemmas);
		assertEquals(0, reader.read(1, roles));
		assertEquals(4, forms.summary().unmarked());
		assertEquals(1, lemmas.summary().unmarked());
		assertEquals("RECORD_FAILED", assertThrows(
			StressException.class, () -> reader.read(3, roles)
		).code());
	}
}
