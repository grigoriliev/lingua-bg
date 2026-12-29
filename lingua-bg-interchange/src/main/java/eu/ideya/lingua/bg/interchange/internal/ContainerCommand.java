package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

record ContainerCommand(ResourceSource source, ContainerOptions options, boolean list) {
	static ContainerCommand parse(String[] args) {
		if(args.length < 3 || args.length % 2 == 0) throw new IllegalArgumentException();
		boolean list = args[0].equals("list");
		if(!list && !args[0].equals("inspect")) throw new IllegalArgumentException();

		Path input = null;
		Mode mode = Mode.AUTO;
		int depth = ContainerOptions.DEFAULT.maxDepth();
		long entries = ContainerOptions.DEFAULT.maxEntries();
		long bytes = ContainerOptions.DEFAULT.maxBytes();
		var members = new ArrayList<String>();
		var seen = new HashSet<String>();
		for(int i = 1; i < args.length; i += 2) {
			String option = args[i];
			String value = args[i + 1];
			if(value.isEmpty() || value.startsWith("--")) throw new IllegalArgumentException();
			if(!seen.add(option) && !option.equals("--member")) {
				throw new IllegalArgumentException();
			}
			switch(option) {
				case "--input" -> input = Path.of(value);
				case "--outer" -> {
					if(!value.matches("[a-z0-9]+")) throw new IllegalArgumentException();
					mode = Mode.valueOf(value.toUpperCase(Locale.ROOT));
				}
				case "--max-depth" -> {
					long number = number(value);
					if(number > 64) throw new IllegalArgumentException();
					depth = (int) number;
				}
				case "--max-entries" -> entries = number(value);
				case "--max-bytes" -> bytes = number(value);
				case "--member" -> {
					if(!list) throw new IllegalArgumentException();
					members.add(value);
				}
				default -> throw new IllegalArgumentException();
			}
		}
		if(input == null) throw new IllegalArgumentException();
		var options = new ContainerOptions(mode, depth, entries, bytes, members);
		return new ContainerCommand(new ResourceSource(input), options, list);
	}

	private static long number(String value) {
		if(!value.matches("[0-9]+")) throw new IllegalArgumentException();
		return Long.parseLong(value);
	}

	void run(PrintStream output) throws IOException {
		if(list) source.visit(options, (where, bytes) -> line(output, inventory(where)));
		else line(output, source.inspect(options));
	}

	private static String inventory(ResourceLocation location) {
		var text = new StringBuilder(location.chain());
		for(var step : location.steps()) {
			if(step.name() != null) text.append('\t').append(step.position()).append('\t')
				.append(step.name());
		}
		return text.toString();
	}

	private static void line(PrintStream output, String text) throws IOException {
		output.writeBytes((text + "\n").getBytes(StandardCharsets.UTF_8));
		if(output.checkError()) throw new ContainerFailure("Output failure");
	}
}
