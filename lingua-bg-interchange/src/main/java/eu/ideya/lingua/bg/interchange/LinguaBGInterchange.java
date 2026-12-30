package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.internal.CommandRunner;

/** Command-line format discovery, inventory and profile extraction. */
public final class LinguaBGInterchange {
	private LinguaBGInterchange() {}

	/** Run help, formats, inspect, list or extract. See {@code --help} for options. */
	public static void main(String[] args) {
		var registry = BuiltInFormats.registry();
		System.exit(CommandRunner.run(args, registry, System.out, System.err));
	}
}
