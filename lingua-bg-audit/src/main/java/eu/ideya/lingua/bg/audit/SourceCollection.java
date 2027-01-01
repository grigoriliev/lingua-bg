package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ManifestChecks.require;
import static eu.ideya.lingua.bg.audit.ManifestChecks.token;
import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.ManifestLoader.Members;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.TreeSet;

/**
 * One immutable side of a local audit. Loading verifies syntax only. Supply trusted immutable
 * revision labels and public identifiers. Paths and pins are resolved only during verification.
 */
public final class SourceCollection {
	public record Pin(String path, String sha256) {}

	/** Layer resolution is obtained separately from the pinned review. */
	public record Source(
		String id, String release, String distribution, String layer, String artifactSha256
	) {
		SourceIdentity identity(SourceLayer.Status status) {
			return new SourceIdentity(
				id, release, distribution, artifactSha256, new SourceLayer(layer, status)
			);
		}
	}

	public record Input(
		String id,
		String artifact,
		Source source,
		Pin manifest,
		Pin profile,
		String language,
		List<String> fields,
		String encoding
	) {
		public Input {
			fields = List.copyOf(fields);
		}
	}

	public static final class LoadException extends Exception {
		public enum Reason { INPUT_IO, INVALID_COLLECTION, UNSUPPORTED_VERSION }

		private final Reason reason;

		LoadException(Reason reason) {
			super(reason.name(), null, false, false);
			this.reason = reason;
		}

		public Reason reason() {
			return reason;
		}
	}

	private final String id;
	private final String revision;
	private final String toolRevision;
	private final String sha256;
	private final List<Input> inputs;

	public String id() { return id; }
	public String revision() { return revision; }
	public String toolRevision() { return toolRevision; }
	public String sha256() { return sha256; }
	public List<Input> inputs() { return inputs; }

	/** Borrows one strict UTF-8 stream, reading at most 1 MiB plus one overflow byte. */
	public static SourceCollection load(InputStream input) throws LoadException {
		byte[] bytes;
		try {
			bytes = input.readNBytes(ManifestLoader.MAX_BYTES + 1);
		} catch (IOException | RuntimeException e) {
			throw new LoadException(LoadException.Reason.INPUT_IO);
		}
		try {
			require(bytes.length <= ManifestLoader.MAX_BYTES);
			var text = UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
			require(!text.isEmpty() && text.charAt(0) != '\ufeff');
			return new SourceCollection((Members) ManifestLoader.parse(text.toString()), bytes);
		} catch (IOException | RuntimeException e) {
			throw new LoadException(LoadException.Reason.INVALID_COLLECTION);
		}
	}

	private SourceCollection(Members root, byte[] bytes) throws LoadException {
		String version = ((ManifestLoader.NumberToken) root.take("schemaVersion")).spelling();
		require(version.matches("-?[0-9]+"));
		if (!version.equals("1")) {
			throw new LoadException(LoadException.Reason.UNSUPPORTED_VERSION);
		}
		id = root.string("id");
		revision = root.string("revision");
		toolRevision = root.string("toolRevision");
		token(id);
		token(revision);
		token(toolRevision);
		sha256 = Fingerprint.hash(bytes);
		var entries = new ArrayList<Input>();
		var ids = new HashSet<String>();
		var artifacts = new HashSet<String>();
		var controls = new TreeSet<String>();
		for (Object item : (List<?>) root.take("inputs")) {
			var entry = input((Members) item);
			require(ids.add(entry.id()));
			entries.add(entry);
			artifacts.add(entry.artifact());
			controls.add(entry.manifest().path());
			controls.add(entry.profile().path());
		}
		root.finish();
		require(!entries.isEmpty());
		for (String artifact : artifacts) {
			require(!controls.contains(artifact));
			// Walking a control path must never probe an artifact as a directory.
			String prefix = artifact + "/";
			String next = controls.ceiling(prefix);
			require(next == null || !next.startsWith(prefix));
		}
		inputs = List.copyOf(entries);
	}

	private static Input input(Members m) {
		var s = (Members) m.take("source");
		var source = new Source(
			s.string("id"),
			s.string("release"),
			s.string("distribution"),
			s.string("layer"),
			s.string("artifactSha256")
		);
		s.finish();
		token(source.id());
		token(source.release());
		token(source.distribution());
		token(source.layer());
		require(source.artifactSha256().matches("[0-9a-f]{64}"));
		var entry = new Input(
			m.string("id"),
			path(m.string("artifact")),
			source,
			pin((Members) m.take("manifest")),
			pin((Members) m.take("profile")),
			m.string("language"),
			ManifestChecks.unique(m.strings("fields")),
			m.string("encoding")
		);
		m.finish();
		token(entry.id());
		token(entry.language());
		require(!entry.fields().isEmpty() && entry.encoding().equals("UTF-8"));
		entry.fields().forEach(ManifestChecks::token);
		return entry;
	}

	private static Pin pin(Members m) {
		var pin = new Pin(path(m.string("path")), m.string("sha256"));
		m.finish();
		require(pin.sha256().matches("[0-9a-f]{64}"));
		return pin;
	}

	private static String path(String path) {
		ManifestChecks.unicode(path);
		require(!path.contains(":") && !path.contains("\\"));
		for (String part : path.split("/", -1)) {
			require(!part.isEmpty() && !part.equals(".") && !part.equals(".."));
		}
		return path;
	}
}
