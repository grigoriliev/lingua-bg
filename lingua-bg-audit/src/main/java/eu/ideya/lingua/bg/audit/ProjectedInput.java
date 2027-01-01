package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import java.io.IOException;

record ProjectedInput(
	ResourceProfile profile, ContainerOptions container, String target, boolean xml, boolean header
) implements WordInput {
	@Override
	public String visit(ArtifactPass file, StressCounts counts) throws StressException {
		var mode = counts.tracing() ? Mode.RECORDS : Mode.SUMMARY;
		var run = new ProjectionRun(this, file, counts, mode);
		try {
			return run.extract(profile, container).configSha256();
		} catch (ArithmeticException e) {
			throw new StressException("LIMIT");
		} catch (IOException | RuntimeException e) {
			throw new StressException(run.failure);
		}
	}
}
