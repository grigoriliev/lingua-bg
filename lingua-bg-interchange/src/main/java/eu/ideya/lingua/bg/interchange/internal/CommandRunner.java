package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ResourceRegistry;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.AccessDeniedException;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;
import org.tukaani.xz.MemoryLimitException;

public final class CommandRunner {
	private static final String USAGE = "Usage: LinguaBGInterchange --help | formats"
		+ " | (inspect | list) --input PATH [options]" + System.lineSeparator()
		+ "       " + ExtractCommand.SYNTAX;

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
			out.println("extract  Project a local resource to JSON Lines with a separate report.");
			out.println("formats  List format identifiers and supported directions (read,write).");
			out.println(
				"Packaged Java readers and writers support conllu, csv, hunspell-aff,"
					+ " hunspell-dic, json, jsonl, nq, nt, text, tsv, ttl and xml."
			);
			out.println("inspect  Show outer layers through the first archive or payload only.");
			out.println(
				"list     List payloads in order. Repeat --member NAME for exact nested selection."
			);
			out.println("Options  --outer auto|plain|gzip|bzip2|xz|zip|tar");
			out.println("         --max-depth N (8, maximum 64) --max-entries N (100000)");
			out.println("         --max-bytes N (8589934592). Limits are positive and shared.");
			return 0;
		}
		if(args.length > 0 && args[0].equals("extract")) {
			return new ExtractCommand().run(args, err);
		}
		ContainerCommand command;
		try {
			command = ContainerCommand.parse(args);
		} catch(IllegalArgumentException invalid) {
			err.println(USAGE);
			return 2;
		}
		try {
			command.run(out);
			return 0;
		} catch(IOException e) {
			String reason = switch(e) {
				case ContainerFailure failure -> failure.getMessage();
				case AccessDeniedException denied -> "Access denied";
				case EOFException truncated -> "Truncated input";
				case MemoryLimitException limit -> "XZ memory limit exceeded";
				default -> "Input, decoding or integrity failure";
			};
			err.println(reason);
			return 1;
		}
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
