package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** All reviews precede measurement, and all measurements precede the first visit. */
final class InventoryReader {
	private final UUID attempt = UUID.randomUUID();
	private final ReviewBindings reviews;
	private final SourceCollection collection;
	private final List<ArtifactPass> files = new ArrayList<>();
	final List<ReviewBindings.Credit> credits;

	InventoryReader(
		SourceCollection collection, Path root, boolean examples
	) throws VerificationException {
		this.collection = collection;
		reviews = new ReviewBindings(attempt, root);
		credits = reviews.inventory(collection, examples);
		for (var entry : collection.inputs()) {
			files.add(ArtifactPass.measure(attempt, reviews, entry));
		}
	}

	long read(
		int index, Map<String, StressCounts> roles
	) throws VerificationException, StressException {
		var entry = collection.inputs().get(index);
		var file = files.get(index);
		file.stable(attempt);
		try {
			if (entry.fields().size() == 1) {
				var counts = roles.get(entry.fields().getFirst());
				reviews.forms(entry).visit(file, counts);
				return counts.summary().headers();
			}
			var input = reviews.features(entry);
			var run = new Rows(file, input, Set.copyOf(entry.fields()), roles);
			try {
				return run.extract(input.profile(), input.container()).filtered();
			} catch (IOException | RuntimeException e) {
				throw new StressException(run.failure);
			}
		} catch (StressException e) {
			if (roles.values().stream().anyMatch(StressCounts::exceededLimit)) {
				throw new StressException("LIMIT");
			}
			throw e;
		} finally {
			file.stable(attempt);
		}
	}

	void recheck() throws VerificationException {
		StressCoverage.recheck(attempt, reviews, collection, files);
	}

	private static final class Rows extends ProjectionEvidence {
		private final boolean xml;
		private final Set<String> fields;
		private final Map<String, StressCounts> roles;

		Rows(
			ArtifactPass file,
			ReviewBindings.Features input,
			Set<String> fields,
			Map<String, StressCounts> roles
		) {
			super(file, Mode.SUMMARY, input.header());
			xml = input.xml();
			this.fields = fields;
			this.roles = roles;
		}

		@Override
		void accept(Map<String, JsonValue> row) {
			check(row.keySet().equals(fields));
			roles.forEach((role, counts) -> {
				var value = row.get(role);
				if (xml) {
					for (var item : ((ArrayValue) value).elements()) counts.accept(text(item));
				} else counts.accept(text(value));
			});
		}
	}
}
