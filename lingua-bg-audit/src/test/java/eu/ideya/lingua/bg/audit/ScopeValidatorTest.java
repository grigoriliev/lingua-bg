package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.SourceManifestTest.example;
import static eu.ideya.lingua.bg.audit.SourceManifestTest.load;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.COMPARE;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.EXPORT;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.PROCESS;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.REDISTRIBUTE;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.RETAIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.audit.ScopeValidator.Destination;
import eu.ideya.lingua.bg.audit.ScopeValidator.Request;
import eu.ideya.lingua.bg.audit.ScopeViolation.Reason;
import eu.ideya.lingua.bg.audit.UsagePolicy.Evidence;
import eu.ideya.lingua.bg.audit.UsagePolicy.Operation;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ScopeValidatorTest {
	private static final Destination CHANNEL =
		new Destination("local", false, false, false, true, true);
	private static final Set<String> LEMMA = Set.of("lemma");

	private Request request(SourceManifest m, Operation op, Destination sink) {
		return new Request(m.identity(), "bg", Map.of(op, LEMMA), Evidence.NONE, sink);
	}

	private SourceManifest grants(SourceManifest m, Map<Operation, Boolean> grants) {
		var p = m.policy();
		var policy = new UsagePolicy(
			grants, p.language(), p.allowedFields(), p.operationFields(), p.evidence()
		);
		return new SourceManifest(m.identity(), m.name(), m.family(), m.rights(), policy);
	}

	private void refused(Reason reason, SourceManifest m, Request request) {
		var error = assertThrows(ScopeViolation.class, () -> ScopeValidator.check(m, request));
		assertEquals(reason, error.reason());
	}

	@ParameterizedTest
	@EnumSource
	void independentDecisions(Operation op) throws Exception {
		var m = load(example("reviewed"));
		var request = request(m, op, CHANNEL);
		ScopeValidator.check(m, request);
		var decisions = new EnumMap<>(m.policy().permissions());
		decisions.put(op, false);
		refused(Reason.PERMISSION_DENIED, grants(m, decisions), request);
		decisions.remove(op);
		refused(Reason.PERMISSION_UNRESOLVED, grants(m, decisions), request);
		if (op != PROCESS) {
			refused(Reason.PERMISSION_UNRESOLVED, grants(m, Map.of(PROCESS, true)), request);
		}
	}

	@Test
	void baselineAndFields() throws Exception {
		var json = example("restricted");
		var m = load(json);
		var read = request(m, PROCESS, CHANNEL);
		for (var blocked : new String[] {
			json.replace("reviewed", "unresolved"),
			json.replace("demo-review-001", "  "),
			json.replace("\"reviewReference\": \"demo-review-001\",", "")
		}) {
			refused(Reason.REVIEW_REQUIRED, load(blocked), read);
		}
		var pending = load(json.replace("\"resolved\"", "\"unresolved\""));
		refused(Reason.LAYER_UNRESOLVED, pending, request(pending, PROCESS, CHANNEL));
		refused(Reason.SOURCE_MISMATCH, load(example("reviewed")), read);
		refused(Reason.LANGUAGE_FORBIDDEN, m,
			new Request(m.identity(), "BG", read.uses(), Evidence.NONE, CHANNEL));
		var mixed = Map.of(PROCESS, Set.of("upos"), RETAIN, LEMMA);
		ScopeValidator.check(m, new Request(m.identity(), "bg", mixed, Evidence.NONE, CHANNEL));
		for (String field : Set.of("upos", "sentence")) {
			var uses = Map.of(RETAIN, Set.of(field, "lemma"));
			refused(Reason.FIELD_FORBIDDEN, m,
				new Request(m.identity(), "bg", uses, Evidence.NONE, CHANNEL));
		}
	}

	@Test
	void obligationsAndSinks() throws Exception {
		var m = load(example("reviewed"));
		for (boolean credit : new boolean[] {true, false}) {
			var sink = new Destination("share", true, true, true, credit, !credit);
			refused(Reason.OBLIGATIONS_UNMET, m, request(m, PROCESS, sink));
		}
		var sink = new Destination("share", true, true, true, true, true);
		var req = request(m, COMPARE, sink);
		var result = ScopeValidator.check(m, req);
		assertEquals(req, result.request());
		assertEquals(1, result.policyVersion());
		assertEquals(m, result.manifest());
		var expected = Set.of(PROCESS, COMPARE, RETAIN, EXPORT, REDISTRIBUTE);
		assertEquals(expected, result.operations().get("lemma"));
		assertThrows(UnsupportedOperationException.class, result.operations().get("lemma")::clear);
		for (var op : Set.of(RETAIN, EXPORT, REDISTRIBUTE)) {
			var decisions = new EnumMap<>(m.policy().permissions());
			decisions.remove(op);
			refused(Reason.PERMISSION_UNRESOLVED, grants(m, decisions), req);
		}
	}

	@Test
	void concurrentSameBytes() throws Exception {
		var restricted = load(example("restricted").replace("\"compare\": true,", ""));
		var reviewed = load(example("reviewed"));
		var local = new Destination("out", false, true, false, true, true);
		var shared = new Destination("out", false, true, true, true, true);
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var allowed = pool.submit(() ->
				ScopeValidator.check(reviewed, request(reviewed, PROCESS, shared))
			);
			var blocked = pool.submit(() -> {
				refused(Reason.PERMISSION_DENIED, restricted, request(restricted, PROCESS, shared));
				var compare = request(restricted, COMPARE, local);
				refused(Reason.PERMISSION_UNRESOLVED, restricted, compare);
				return ScopeValidator.check(restricted, request(restricted, PROCESS, local));
			});
			assertEquals(restricted.rights(), blocked.get().manifest().rights());
			assertEquals(reviewed.rights(), allowed.get().manifest().rights());
		}
	}
}
