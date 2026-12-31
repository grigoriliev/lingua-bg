package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.RETAIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SourceModelTest {
	@Test
	void independentReviews() {
		var parents = new ArrayList<>(List.of(
			new SourceDerivation("x", "1", "d", "l", "copy", SourceDerivation.Certainty.CONFIRMED),
			new SourceDerivation("y", "2", "d", "l", "merge", SourceDerivation.Certainty.UNCERTAIN)
		));
		var family = new SourceFamily("f", SourceFamily.Ancestry.DERIVED, parents);
		parents.clear();
		assertEquals(2, family.derivations().size());
		var link = family.derivations().getLast();
		assertEquals(SourceDerivation.Certainty.UNCERTAIN, link.certainty());
		var other = new SourceFamily("f", SourceFamily.Ancestry.UNKNOWN, List.of());
		assertTrue(other.sharesFamily(family));
		var unknown = new SourceFamily("unknown", SourceFamily.Ancestry.UNKNOWN, List.of());
		assertFalse(unknown.sharesFamily(unknown));
		var a = manifest("1", family);
		var b = manifest("2", other);
		assertEquals(a.identity().artifactSha256(), b.identity().artifactSha256());
		assertNotEquals(a.identity(), b.identity());
		assertNotEquals(a.rights(), b.rights());
		assertThrows(UnsupportedOperationException.class, family.derivations()::clear);
	}

	private SourceManifest manifest(String release, SourceFamily family) {
		var layer = new SourceLayer("l", SourceLayer.Status.RESOLVED);
		var identity = new SourceIdentity("s", release, "d", "a".repeat(64), layer);
		var notices = new ArrayList<>(List.of("notice"));
		var rights = new SourceManifest.Rights(
			Optional.empty(),
			Optional.of(release),
			SourceManifest.Rights.Status.REVIEWED,
			"c",
			notices
		);
		notices.clear();
		assertEquals(List.of("notice"), rights.notices());
		var fields = new HashSet<>(Set.of("lemma"));
		var limits = new HashMap<UsagePolicy.Operation, Set<String>>();
		limits.put(RETAIN, fields);
		var policy = new UsagePolicy(
			Map.of(), "bg", fields, limits, UsagePolicy.Evidence.NONE
		);
		fields.clear();
		limits.clear();
		assertEquals(Set.of("lemma"), policy.allowedFields());
		assertEquals(Set.of("lemma"), policy.operationFields().get(RETAIN));
		assertThrows(
			UnsupportedOperationException.class, policy.operationFields().get(RETAIN)::clear
		);
		return new SourceManifest(identity, "name", family, rights, policy);
	}
}
