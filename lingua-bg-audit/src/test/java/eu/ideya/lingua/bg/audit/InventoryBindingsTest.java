package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryBindingsTest {
	@TempDir Path work;
	CollectionFixture fixture;

	@BeforeEach
	void setup() throws Exception {
		fixture = new CollectionFixture(work.resolve("tree"));
	}

	private List<ReviewBindings.Credit> admit(boolean examples) throws Exception {
		return new ReviewBindings(UUID.randomUUID(), fixture.root)
			.inventory(fixture.load(), examples);
	}

	private void fails(String code) {
		assertEquals(code, assertThrows(VerificationException.class, () -> admit(true)).code());
	}

	@Test
	void independentRolesAndFieldGrants() throws Exception {
		fixture.roles();
		assertEquals(admit(false), admit(true));
		assertEquals("Credit xml", admit(true).get(1).credit());
		var entry = fixture.collection.getAsJsonArray("inputs").get(1).getAsJsonObject();
		var m = fixture.metadata(entry, "manifest");
		var fields = m.getAsJsonObject("scope").getAsJsonObject("operationFields");
		fields.add("transform", fields.get("compare"));
		fixture.pin(entry, "manifest", m);
		fails("FIELD_FORBIDDEN");
	}

	@Test
	void separateReviewsBeforeAccess() throws Exception {
		fixture.words("a", "град", "first");
		var entry = fixture.words("b", "град", "second");
		Files.delete(fixture.root.resolve("a.private"));
		var m = fixture.metadata(entry, "manifest");
		for (var op : List.of("retain", "trace", "compare")) {
			m.getAsJsonObject("permissions").addProperty(op, false);
			fixture.pin(entry, "manifest", m);
			fails("PERMISSION_DENIED");
			if (!op.equals("compare")) assertEquals(2, admit(false).size());
			m.getAsJsonObject("permissions").addProperty(op, true);
		}
	}

	@Test
	void binding() throws Exception {
		var entry = fixture.features("a", new byte[0], false, "form", "tag");
		fixture.authorize(entry, "first");
		admit(true);
		entry.addProperty("language", "en");
		fails("BINDING_MISMATCH");
		entry.addProperty("language", "bg");
		var p = fixture.metadata(entry, "profile");
		p.getAsJsonObject("input").addProperty("maxFields", 3);
		fixture.pin(entry, "profile", p);
		fails("BINDING_MISMATCH");
		entry.getAsJsonObject("source").addProperty("id", "wrong");
		fails("SOURCE_MISMATCH");
		Files.writeString(fixture.root.resolve("amanifest"), "bad");
		fails("BINDING_MISMATCH");
		Files.delete(fixture.root.resolve("amanifest"));
		Files.createSymbolicLink(fixture.root.resolve("amanifest"), Path.of("aprofile"));
		fails("INPUT_IO");
	}

	@Test
	void invalidSelectors() throws Exception {
		var entry = fixture.words("a", "", "first");
		for (var format : List.of("xml", "hunspell-dic", "json")) {
			var p = fixture.metadata(entry, "profile");
			p.getAsJsonObject("input").addProperty("format", format);
			p.getAsJsonArray("fields").set(0, CollectionFixture.json("""
				{"target":"form","path":["flags"]}
				"""));
			fixture.pin(entry, "profile", p);
			fails("BINDING_MISMATCH");
		}
	}
}
