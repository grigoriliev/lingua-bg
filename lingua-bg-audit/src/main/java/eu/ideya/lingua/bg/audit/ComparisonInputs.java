package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.ReviewBindings.Use;
import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import eu.ideya.lingua.bg.audit.StressComparison.Reviewed;
import eu.ideya.lingua.bg.audit.StressComparison.Side;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.TextFormatOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

/** Complete both reviews, then both measurements, before the first traversal. */
final class ComparisonInputs {
	final UUID attempt = UUID.randomUUID();
	final List<ReviewBindings> controls = new ArrayList<>();
	final Selection a;
	final Selection b;

	ComparisonInputs(Request request) throws VerificationException, ComparisonException {
		var use = switch (request.format()) {
			case null -> Use.AGGREGATE;
			case JSONL -> Use.JSONL;
			case TSV -> Use.TSV;
		};
		a = new Selection(request.a(), use);
		b = new Selection(request.b(), use);
		request.checkRoles(a.role, b.role);
		a.measure();
		b.measure();
	}

	final class Selection {
		final Side side;
		final String role;
		final ReviewBindings reviews;
		final List<String> extractionHashes = new ArrayList<>();
		final List<ArtifactPass> files = new ArrayList<>();

		Selection(Side side, Use use) throws VerificationException {
			this.side = side;
			if (side instanceof Reviewed r) {
				reviews = new ReviewBindings(attempt, r.root());
				controls.add(reviews);
				role = reviews.preflight(r.collection(), use);
			} else {
				reviews = null;
				role = ((Direct) side).role();
			}
		}

		void measure() throws VerificationException {
			if (side instanceof Direct d) {
				files.add(ArtifactPass.measure(attempt, d.input(), null, controls));
			} else {
				for (var entry : ((Reviewed) side).collection().inputs()) {
					var path = reviews.root().resolve(entry.artifact());
					var pin = entry.source().artifactSha256();
					files.add(ArtifactPass.measure(attempt, path, pin, controls));
				}
			}
		}

		WordInput settings(int index) throws VerificationException {
			if (side instanceof Reviewed r) {
				return reviews.forms(r.collection().inputs().get(index));
			}
			var direct = (Direct) side;
			var d = ContainerOptions.DEFAULT;
			var options = new ContainerOptions(
				d.outer(), d.maxDepth(), d.maxEntries(), d.maxBytes(), direct.members()
			);
			return new StressInput(direct.format(), options, TextFormatOptions.DEFAULT);
		}

		void visit(
			StressCounts counts, IntConsumer start
		) throws VerificationException, StressException {
			for (int i = 0; i < files.size(); i++) {
				var file = files.get(i);
				start.accept(i + 1);
				file.stable(attempt);
				try {
					extractionHashes.add(settings(i).visit(file, counts));
				} finally {
					file.stable(attempt);
				}
			}
		}
	}

	void recheck() throws VerificationException {
		for (var side : List.of(a, b)) {
			for (var file : side.files) {
				ArtifactPass.measure(attempt, file.path(), file.fingerprint().sha256(), controls);
			}
		}
		for (var side : List.of(a, b)) {
			for (var file : side.files) file.stable(attempt);
		}
	}
}
