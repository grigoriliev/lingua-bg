package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Limits;
import java.util.HashSet;
import java.util.Set;

final class InventoryBudget {
	private final Limits limits;
	private long memberships;
	private long bytes;
	private long pairs;

	InventoryBudget(Limits limits) {
		this.limits = limits;
	}

	void pairs(long count) {
		pairs = Comparison.charge(pairs, count, limits.pairRows());
	}

	void membership() {
		memberships = Comparison.charge(memberships, 1, limits.memberships());
	}

	void store(String value) {
		membership();
		bytes = Comparison.charge(bytes, value.getBytes(UTF_8).length, limits.textBytes());
	}

	final class Keys {
		final Set<String> exact = new HashSet<>();
		final Set<String> core = new HashSet<>();

		void accept(Candidate candidate) {
			if (!candidate.eligible()) return;
			add(exact, candidate.raw());
			add(core, candidate.core());
		}

		private void add(Set<String> set, String key) {
			if (set.add(key)) store(key);
		}

		void merge(Keys input) {
			for (var key : input.exact) add(exact, key);
			for (var key : input.core) add(core, key);
		}
	}
}
