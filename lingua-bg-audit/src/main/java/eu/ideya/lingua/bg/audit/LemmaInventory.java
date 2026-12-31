package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.COMPARE;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.RETAIN;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.TRANSFORM;

import eu.ideya.lingua.bg.audit.ScopeValidator.Authorization;
import eu.ideya.lingua.bg.audit.ScopeValidator.Destination;
import eu.ideya.lingua.bg.audit.ScopeValidator.Request;
import eu.ideya.lingua.bg.audit.ScopeViolation.Reason;
import eu.ideya.lingua.bg.audit.UsagePolicy.Evidence;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/** Distinct lemmas for local comparison. No record-level evidence is supported. */
public final class LemmaInventory {
	/** Supply a lazy adapter. Unknown language may be null. */
	public interface Candidate {
		String language();
		String lemma();
	}

	private final Authorization authorization;
	private final SortedSet<String> lemmas;

	private LemmaInventory(Authorization authorization, TreeSet<String> lemmas) {
		this.authorization = authorization;
		// Rebuild in lexical order so spliterator partitions cannot reveal insertion order.
		this.lemmas = Collections.unmodifiableSortedSet(new TreeSet<>(lemmas));
	}

	public Authorization authorization() {
		return authorization;
	}

	public SortedSet<String> lemmas() {
		return lemmas;
	}

	/**
	 * Borrows candidates for one pass. Opens the iterator only after preflight.
	 * Requires processing, transformation, retention and comparison of lemma.
	 * A nonnegative limit counts distinct matching values only.
	 */
	public static LemmaInventory collect(
		SourceManifest manifest,
		SourceIdentity identity,
		String language,
		Evidence evidence,
		int limit,
		Iterable<? extends Candidate> candidates
	) throws ScopeViolation {
		var field = Set.of("lemma");
		var uses = Map.of(TRANSFORM, field, RETAIN, field, COMPARE, field);
		var request = new Request(identity, language, uses, evidence, Destination.MEMORY);
		var authorization = ScopeValidator.check(manifest, request);
		if (!evidence.equals(Evidence.NONE)) {
			throw new ScopeViolation(Reason.EVIDENCE_FORBIDDEN);
		}
		if (limit < 0) {
			throw new ScopeViolation(Reason.LIMIT);
		}
		var values = new TreeSet<String>();
		try {
			for (var candidate : candidates) {
				if (!language.equals(candidate.language())) {
					continue;
				}
				var lemma = candidate.lemma();
				ManifestChecks.text(lemma);
				if (values.size() == limit && !values.contains(lemma)) {
					throw new ScopeViolation(Reason.LIMIT);
				}
				values.add(lemma);
			}
		} catch (RuntimeException e) {
			throw new ScopeViolation(Reason.EXECUTION_FAILED);
		}
		return new LemmaInventory(authorization, values);
	}
}
