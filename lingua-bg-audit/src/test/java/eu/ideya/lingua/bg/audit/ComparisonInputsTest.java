package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.StressComparison.Direction.A;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.JSONL;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.TSV;
import static eu.ideya.lingua.bg.audit.StressCoverage.Format.TEXT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Format;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Mapping;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import eu.ideya.lingua.bg.audit.StressComparison.Reviewed;
import eu.ideya.lingua.bg.audit.StressComparison.Side;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComparisonInputsTest {
	@TempDir Path work;

	static JsonObject allow(CollectionFixture fixture, JsonObject entry) throws Exception {
		var m = fixture.metadata(entry, "manifest");
		for (var op : List.of("retain", "compare", "trace")) {
			m.getAsJsonObject("permissions").addProperty(op, true);
		}
		var scope = m.getAsJsonObject("scope");
		scope.add("operationFields", new JsonObject());
		scope.addProperty("retainRecordOrder", true);
		scope.addProperty("retainRecordIdentifiers", true);
		scope.addProperty("retainSourcePositions", true);
		fixture.pin(entry, "manifest", m);
		return m;
	}

	static Reviewed side(CollectionFixture f) throws Exception {
		return new Reviewed(f.load(), f.root);
	}

	Request request(Side a, Side b, Mapping map, Format format) {
		var out = format == null ? null : new Findings(format, work.resolve("run"));
		return new Request(a, b, map, A, Limits.DEFAULT, out);
	}

	void fails(String code, Request request) {
		var e = assertThrows(VerificationException.class, () -> new ComparisonInputs(request));
		assertEquals(code, e.code());
	}

	@Test
	void options() throws Exception {
		var names = new ArrayList<>(List.of("leaf"));
		var d = new Direct(work, TEXT, names, "bg", "form");
		names.clear();
		assertEquals(List.of("leaf"), d.members());
		assertThrows(UnsupportedOperationException.class, () -> d.members().clear());
		assertThrows(
			IllegalArgumentException.class, () -> new Direct(work, TEXT, names, "", "form")
		);
		assertThrows(IllegalArgumentException.class, () -> new Limits(1, 1, 1, 1, 0, 1, 1));
		assertThrows(IllegalArgumentException.class, () -> new Limits(1, 1, 1, 1, 1, 1, -1));
		var f = new CollectionFixture(work.resolve("b"));
		var entry = f.add("same", StressFixture.B);
		var e = assertThrows(ComparisonException.class, () ->
			new ComparisonInputs(request(d, side(f), null, null))
		);
		assertEquals("INCOMPATIBLE_ROLE", e.code());
		var profile = f.metadata(entry, "profile");
		profile.getAsJsonObject("input").addProperty("format", "jsonl");
		f.pin(entry, "profile", profile);
		fails("BINDING_MISMATCH", request(d, side(f), null, null));
	}

	@Test
	void oneOriginalRoleAcrossInputs() throws Exception {
		var d = new Direct(work, TEXT, List.of(), "bg", "form");
		var f = new CollectionFixture(work.resolve("b"));
		allow(f, f.form("one", StressFixture.A, false));
		var entry = f.add("two", StressFixture.A);
		fails("BINDING_MISMATCH", request(d, side(f), null, null));
		entry.addProperty("language", "en");
		fails("BINDING_MISMATCH", request(d, side(f), null, null));
		entry.addProperty("language", "bg");
		entry.getAsJsonArray("fields").add("form");
		var profile = f.metadata(entry, "profile");
		profile.getAsJsonArray("fields").add(CollectionFixture.json("""
			{"target":"form","line":true}
			"""));
		f.pin(entry, "profile", profile);
		fails("BINDING_MISMATCH", request(d, side(f), null, null));
	}

	@Test
	void grants() throws Exception {
		var a = new CollectionFixture(work.resolve("a"));
		var b = new CollectionFixture(work.resolve("b"));
		allow(a, a.form("same", StressFixture.A, false));
		var entry = b.form("same", StressFixture.B, false);
		var file = a.root.resolve("same.private");
		Files.delete(file);
		fails("PERMISSION_DENIED", request(side(a), side(b), null, null));
		var review = allow(b, entry);
		for (var op : List.of("retain", "trace")) {
			var permissions = review.getAsJsonObject("permissions");
			permissions.addProperty(op, false);
			b.pin(entry, "manifest", review);
			fails("PERMISSION_DENIED", request(side(a), side(b), null, TSV));
			permissions.addProperty(op, true);
		}
		review.getAsJsonObject("scope").addProperty("retainSourcePositions", false);
		b.pin(entry, "manifest", review);
		fails("EVIDENCE_FORBIDDEN", request(side(a), side(b), null, JSONL));
		Files.write(file, StressFixture.A);
		new ComparisonInputs(request(side(a), side(b), null, TSV));
		new ComparisonInputs(request(side(a), side(b), null, null));
	}

	@Test
	void independentRolesAndDigests() throws Exception {
		var a = new Direct(work.resolve("A"), TEXT, List.of(), "bg", "form");
		Files.write(a.input(), new byte[] {-1});
		var b = new CollectionFixture(work.resolve("b"));
		var zip = StressFixture.zip("words", StressFixture.A);
		var entry = b.add("same", zip);
		var profile = b.metadata(entry, "profile");
		profile.add("container", CollectionFixture.json("{\"members\":[\"words\"]}"));
		b.pin(entry, "profile", profile);
		var request = request(a, side(b), new Mapping("form", "lemma"), null);
		var file = b.root.resolve("same.private");
		var inputs = new ComparisonInputs(request);
		zip[zip.length - 56] ^= 1;
		Files.write(file, zip);
		assertEquals("DIGEST_MISMATCH",
			assertThrows(VerificationException.class, inputs::recheck).code());
		fails("DIGEST_MISMATCH", request);
		Files.delete(file);
	}

	@Test
	void nestedAndRelocated() throws Exception {
		var b = new CollectionFixture(work.resolve("b"));
		var bytes = StressInputTest.nested(StressFixture.B, StressFixture.B);
		var entry = b.form("same", bytes, true);
		allow(b, entry);
		var profile = b.metadata(entry, "profile");
		profile.add("container", CollectionFixture.json("""
			{"members":["data.tar","bg.dic"]}
			"""));
		b.pin(entry, "profile", profile);
		var path = Files.write(work.resolve("A"), StressFixture.A);
		var a = new Direct(path, TEXT, List.of(), "bg", "form");
		var copy = Files.move(b.root, work.resolve("copy"));
		var r = new Reviewed(b.load(), copy);
		var inputs = new ComparisonInputs(request(a, r, null, null));
		var counts = new StressCounts();
		inputs.b.visit(counts, _ -> {});
		assertEquals(2, counts.payloads());
		inputs.recheck();
		var bad = new Direct(path, TEXT, List.of("absent"), "bg", "form");
		var invalid = new ComparisonInputs(request(bad, r, null, null));
		var e = assertThrows(StressException.class, () -> invalid.a.visit(counts, _ -> {}));
		assertEquals("SELECTION_FAILED", e.code());
		Files.delete(path);
		Files.delete(copy.resolve("same.private"));
	}
}
