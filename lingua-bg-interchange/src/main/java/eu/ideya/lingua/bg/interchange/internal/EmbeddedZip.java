package eu.ideya.lingua.bg.interchange.internal;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.SeekableByteChannel;
import java.util.ArrayList;
import org.apache.commons.compress.utils.MultiReadOnlySeekableByteChannel;
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel;

final class EmbeddedZip {
	private int available = 64 << 20;

	void read(InputStream input, Budget budget, ArchiveMember member) throws IOException {
		int previous = available;
		try(var channel = buffer(input)) {
			new ZipReader(channel, budget).read(member);
		} finally {
			available = previous;
		}
	}

	private SeekableByteChannel buffer(InputStream input) throws IOException {
		var chunks = new ArrayList<SeekableByteChannel>();
		while(available > 0) {
			int requested = Math.min(1 << 20, available);
			byte[] chunk = input.readNBytes(requested);
			if(chunk.length > 0) chunks.add(new SeekableInMemoryByteChannel(chunk));
			available -= chunk.length;
			if(chunk.length < requested) break;
		}
		if(available == 0 && input.read() != -1) {
			throw new ContainerFailure("Embedded ZIP buffer limit exceeded");
		}
		return new MultiReadOnlySeekableByteChannel(chunks);
	}
}
