package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ResourceRegistry;
import java.io.PrintStream;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;

public final class CommandRunner {
	private static final String USAGE = "Usage: LinguaBGInterchange --help | formats";

	private CommandRunner() {}

	public static int run(
		String[] args, ResourceRegistry registry, PrintStream out, PrintStream err
	) {
		if(args.length == 1 && args[0].equals("formats")) {
			for(var format : registry.formats()) {
				String directions = format.canRead() ? "read" : "write";
				if(format.canRead() && format.canWrite()) directions = "read,write";
				out.println(format.id() + " " + directions);
			}
			return 0;
		}
		if(args.length == 1 && args[0].startsWith("--") && isHelp(args)) {
			out.println(USAGE);
			out.println("formats  List format identifiers and supported directions (read,write).");
			out.println("This release includes no built-in formats.");
			return 0;
		}
		err.println(USAGE);
		return 2;
	}

	private static boolean isHelp(String[] args) {
		var options = new Options().addOption(null, "help", false, "Show usage");
		var parser = DefaultParser.builder().setAllowPartialMatching(false).get();
		try {
			return parser.parse(options, args).hasOption("help");
		} catch(ParseException e) {
			return false;
		}
	}
}
