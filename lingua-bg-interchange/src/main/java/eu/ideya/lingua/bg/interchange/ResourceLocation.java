package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/** Retainable location with outermost step first. A plain payload adds no step. */
public record ResourceLocation(Path root, List<Step> steps) {
	/** Archive positions start at one. Compressors have position zero and a null name. */
	public record Step(Mode layer, long position, String name) {}

	public ResourceLocation {
		Objects.requireNonNull(root);
		steps = List.copyOf(steps);
	}

	/** Lowercase layer names joined by '+', or "plain" for the root payload. */
	public String chain() {
		if(steps.isEmpty()) return "plain";
		return steps.stream().map(step -> step.layer().name().toLowerCase(Locale.ROOT))
			.collect(Collectors.joining("+"));
	}
}
