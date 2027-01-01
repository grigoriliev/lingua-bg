package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import eu.ideya.lingua.bg.interchange.ResourceProfiles;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.IOException;
import java.security.DigestOutputStream;

record ProjectedInput(
	ResourceProfile profile, ContainerOptions container, String target, boolean xml, boolean header
) implements WordInput {
	@Override
	public String visit(ArtifactPass file, StressCounts counts) throws StressException {
		var source = new ResourceSource(file.path());
		// With no names Interchange would otherwise select every leaf of an archive.
		if (container.members().isEmpty()) {
			try {
				var chain = source.inspect(container);
				if (chain.matches("(.*[+])?(zip|tar)")) throw new IOException();
			} catch (IOException | RuntimeException e) {
				throw new StressException("SELECTION_FAILED");
			}
		}

		var mode = counts.tracing() ? Mode.RECORDS : Mode.SUMMARY;
		var run = new ProjectionRun(this, file, counts, mode);
		var frames = new ProjectionSink(run::data);
		try (var report = new ProjectionSink(run::event);
			 var data = new DigestOutputStream(frames, run.digest)) {
			var summary = ResourceProfiles.run(profile, source, data, report, mode, null);
			run.verify(summary, frames.bytesWritten);
			return summary.configSha256();
		} catch (ArithmeticException e) {
			throw new StressException("LIMIT");
		} catch (IOException | RuntimeException e) {
			throw new StressException(run.failure);
		}
	}
}
