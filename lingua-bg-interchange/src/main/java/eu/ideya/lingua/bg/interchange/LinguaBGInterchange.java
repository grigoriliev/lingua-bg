package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.internal.CommandRunner;

/** Command-line format discovery and local container inventory. */
public final class LinguaBGInterchange {
	private LinguaBGInterchange() {}

	/** Run help, formats, inspect or list. See {@code --help} for options. */
	public static void main(String[] args) {
		var registry = ResourceRegistry.builder().build();
		System.exit(CommandRunner.run(args, registry, System.out, System.err));
	}
}
