package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.internal.CommandRunner;

/** Command-line discovery for the packaged formats. */
public final class LinguaBGInterchange {
	private LinguaBGInterchange() {}

	/** Accepts exactly one argument, {@code --help} or {@code formats}. */
	public static void main(String[] args) {
		var registry = ResourceRegistry.builder().build();
		System.exit(CommandRunner.run(args, registry, System.out, System.err));
	}
}
