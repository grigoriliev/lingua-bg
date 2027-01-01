package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ManifestChecks.require;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.PROCESS;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.TRACE;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.ideya.lingua.bg.audit.SourceCollection.Input;
import eu.ideya.lingua.bg.audit.SourceCollection.Pin;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Attempt-local metadata only. Reload the current profile against its pin during traversal. */
final class ReviewBindings {
	static final ScopeValidator.Destination LOCAL =
		new ScopeValidator.Destination("local", true, false, false, false, false);

	record Mapping(String id, String version, ContainerOptions options) {}

	private final UUID attempt;
	private final Path root;
	private final Set<Object> controls = new HashSet<>();

	ReviewBindings(UUID attempt, Path root) throws VerificationException {
		this.attempt = attempt;
		try {
			this.root = LocalFiles.directory(root);
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "INPUT_IO");
		}
	}

	Path root() { return root; }

	boolean isControl(Object key) {
		return key != null && controls.contains(key);
	}

	private byte[] read(Pin pin) throws VerificationException {
		byte[] bytes;
		try {
			var file = root.resolve(pin.path());
			var key = LocalFiles.regular(file).fileKey();
			if (key != null) controls.add(key);
			try (var stream = Files.newInputStream(file)) {
				bytes = stream.readNBytes(ManifestLoader.MAX_BYTES + 1);
			}
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "INPUT_IO");
		}
		if (
			bytes.length > ManifestLoader.MAX_BYTES ||
			!Fingerprint.hash(bytes).equals(pin.sha256())
		) {
			throw new VerificationException(attempt, "BINDING_MISMATCH");
		}
		return bytes;
	}

	void preflight(SourceCollection collection) throws VerificationException {
		for (var entry : collection.inputs()) {
			try {
				var bytes = read(entry.manifest());
				var manifest = SourceManifest.load(new ByteArrayInputStream(bytes));
				var identity = entry.source().identity(manifest.identity().layer().status());
				if (!identity.equals(manifest.identity())) {
					throw new VerificationException(attempt, "SOURCE_MISMATCH");
				}
				var profile = profile(entry);
				var resource = profile.getAsJsonObject("resource");
				require(resource.get("id").getAsString().equals(identity.id()));
				require(resource.get("release").getAsString().equals(identity.release()));
				if (resource.has("rightsRef")) {
					var reference = manifest.rights().reviewReference().orElse("");
					require(resource.get("rightsRef").getAsString().equals(reference));
				}
				var targets = new ArrayList<String>();
				for (var field : profile.getAsJsonArray("fields")) {
					targets.add(field.getAsJsonObject().get("target").getAsString());
				}
				require(targets.equals(entry.fields()));
				var fields = Set.copyOf(targets);
				var request = new ScopeValidator.Request(
					identity,
					entry.language(),
					Map.of(PROCESS, fields, TRACE, fields),
					UsagePolicy.Evidence.NONE,
					LOCAL
				);
				ScopeValidator.check(manifest, request);
			} catch (ScopeViolation e) {
				throw new VerificationException(attempt, e.reason().name());
			} catch (SourceManifest.LoadException | RuntimeException e) {
				throw new VerificationException(attempt, "BINDING_MISMATCH");
			}
		}
	}

	private JsonObject profile(Input entry) throws VerificationException {
		byte[] bytes = read(entry.profile());
		try {
			ResourceProfile.load(new ByteArrayInputStream(bytes));
			return JsonParser.parseString(new String(bytes, UTF_8)).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "BINDING_MISMATCH");
		}
	}

	Mapping mapping(Input entry) throws VerificationException {
		var profile = profile(entry);
		return new Mapping(
			profile.get("id").getAsString(),
			profile.get("version").getAsString(),
			options(profile.getAsJsonObject("container"))
		);
	}

	private static ContainerOptions options(JsonObject c) {
		var d = ContainerOptions.DEFAULT;
		if (c == null) return d;
		var members = new ArrayList<String>();
		if (c.has("members")) {
			for (var member : c.getAsJsonArray("members")) members.add(member.getAsString());
		}
		var outer = c.has("outer")
			? ContainerOptions.Mode.valueOf(c.get("outer").getAsString()) : d.outer();
		return new ContainerOptions(
			outer,
			c.has("maxDepth") ? c.get("maxDepth").getAsInt() : d.maxDepth(),
			c.has("maxEntries") ? c.get("maxEntries").getAsLong() : d.maxEntries(),
			c.has("maxBytes") ? c.get("maxBytes").getAsLong() : d.maxBytes(),
			members
		);
	}
}
