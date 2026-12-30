package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import org.junit.jupiter.api.Test;

class RecordSessionTest {
	static class Trailer extends RecordSession<String> {
		private final OutputStream output;
		int finishes;
		int releases;
		IOException writeFailure;
		IOException finishFailure;
		IOException releaseFailure;

		Trailer(OutputStream output) {
			this.output = output;
		}

		@Override
		protected void writeRecord(String record) throws IOException {
			if(writeFailure != null) throw writeFailure;
			output.write(record.getBytes(UTF_8));
		}

		@Override
		protected void finishEncoding() throws IOException {
			finishes++;
			if(finishFailure != null) throw finishFailure;
			output.write('!');
		}

		@Override
		protected void release() throws IOException {
			releases++;
			if(releaseFailure != null) throw releaseFailure;
		}
	}

	private final ByteArrayOutputStream output = new ByteArrayOutputStream();
	private final Trailer session = new Trailer(output);
	private final IOException failure = new IOException();

	private void assertTerminal(String expected) throws IOException {
		assertThrows(IllegalStateException.class, () -> session.accept("x"));
		assertThrows(IllegalStateException.class, session::finish);
		session.close();
		session.close();
		assertEquals(1, session.releases);
		assertEquals(expected, output.toString(UTF_8));
	}

	@Test
	void explicitFinish() throws IOException {
		session.accept("а");
		session.finish();
		assertTerminal("а!");
	}

	@Test
	void abandon() throws IOException {
		session.accept("а");
		session.close();
		assertTerminal("а");
	}

	@Test
	void failedWrite() throws IOException {
		session.writeFailure = failure;
		assertSame(failure, assertThrows(IOException.class, () -> session.accept("x")));
		assertTerminal("");
	}

	@Test
	void failedFinish() throws IOException {
		session.finishFailure = failure;
		assertSame(failure, assertThrows(IOException.class, session::finish));
		assertTerminal("");
		assertEquals(1, session.finishes);
	}

	@Test
	void failedCleanup() throws IOException {
		session.releaseFailure = failure;
		assertSame(failure, assertThrows(IOException.class, session::close));
		assertTerminal("");
	}
}
