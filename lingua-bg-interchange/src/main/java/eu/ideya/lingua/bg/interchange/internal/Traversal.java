package eu.ideya.lingua.bg.interchange.internal;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import eu.ideya.lingua.bg.interchange.ResourceLocation.Step;
import eu.ideya.lingua.bg.interchange.ResourceVisitor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PushbackInputStream;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Traversal {
	private final Path path;
	private final ContainerOptions options;
	private final Budget budget;
	private final EmbeddedZip embedded = new EmbeddedZip();
	private final List<Step> steps = new ArrayList<>();
	private boolean matched;

	public Traversal(Path path, ContainerOptions options) {
		this.path = path;
		this.options = options;
		budget = new Budget(options);
	}

	private SeekableByteChannel open() throws IOException {
		if(!Files.isRegularFile(path)) throw new ContainerFailure("Expected a regular file");
		return Files.newByteChannel(path);
	}

	public String inspect() throws IOException {
		try(var input = open()) {
			walk(Channels.newInputStream(input), null, input);
			return new ResourceLocation(path, steps).chain();
		}
	}

	public void visit(ResourceVisitor visitor) throws IOException {
		try(var file = open()) {
			walk(Channels.newInputStream(file), visitor, file);
			if(!matched && !options.members().isEmpty()) {
				throw new ContainerFailure("No matching member");
			}
		}
	}

	// A null visitor requests inspection only. Nested probes replay above the counter.
	private void walk(
		InputStream source, ResourceVisitor visitor, SeekableByteChannel file
	) throws IOException {
		boolean root = file != null;
		var input = new PushbackInputStream(source, Signature.PREFIX);
		Mode mode = Signature.detect(input, root ? options.outer() : Mode.AUTO);
		if(mode == Mode.PLAIN) {
			if(visitor != null) payload(root ? budget.charge(input) : input, visitor);
			return;
		}
		budget.checkDepth(steps.size() + 1);
		if(visitor != null && mode == Mode.TAR) {
			new TarReader(input, budget).read(members(mode, visitor));
			return;
		}
		if(visitor != null && mode == Mode.ZIP) {
			if(root) new ZipReader(file, budget).read(members(mode, visitor));
			else embedded.read(input, budget, members(mode, visitor));
			return;
		}
		steps.add(new Step(mode, 0, null));
		if(mode != Mode.ZIP && mode != Mode.TAR) {
			try(var decoded = Compression.decode(mode, input)) {
				walk(budget.charge(decoded), visitor, null);
			}
			if(visitor != null) steps.removeLast();
		}
	}

	private ArchiveMember members(Mode mode, ResourceVisitor visitor) {
		return (position, name, bytes) -> {
			steps.add(new Step(mode, position, name));
			walk(budget.charge(bytes), visitor, null);
			steps.removeLast();
		};
	}

	private boolean matches() {
		if(options.members().isEmpty()) return true;
		var names = steps.stream().map(Step::name).filter(name -> name != null).toList();
		return options.members().equals(names);
	}

	private void payload(InputStream input, ResourceVisitor visitor) throws IOException {
		if(matches()) {
			matched = true;
			try(var view = new BorrowedStream(input)) {
				visitor.accept(new ResourceLocation(path, steps), view);
			}
		}
		input.transferTo(OutputStream.nullOutputStream());
	}
}
