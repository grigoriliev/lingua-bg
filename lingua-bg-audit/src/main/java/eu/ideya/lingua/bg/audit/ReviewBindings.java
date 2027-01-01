package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ManifestChecks.require;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.COMPARE;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.PROCESS;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.RETAIN;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.TRACE;
import static eu.ideya.lingua.bg.audit.UsagePolicy.Operation.TRANSFORM;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.ideya.lingua.bg.audit.SourceCollection.Input;
import eu.ideya.lingua.bg.audit.SourceCollection.Pin;
import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import eu.ideya.lingua.bg.interchange.TextFormatOptions;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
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
		preflight(collection, Use.VERIFY);
	}

	void preflightForms(SourceCollection collection) throws VerificationException {
		preflight(collection, Use.COUNT);
	}

	private record Binding(SourceManifest manifest, Profile profile) {}

	private Binding bind(Input entry) throws VerificationException, SourceManifest.LoadException {
		var bytes = read(entry.manifest());
		var manifest = SourceManifest.load(new ByteArrayInputStream(bytes));
		var identity = entry.source().identity(manifest.identity().layer().status());
		if (!identity.equals(manifest.identity())) {
			throw new VerificationException(attempt, "SOURCE_MISMATCH");
		}
		var loaded = profile(entry);
		var profile = loaded.json();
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
		return new Binding(manifest, loaded);
	}

	record Credit(SourceIdentity source, String familyId, String credit, List<String> notices) {}

	List<Credit> inventory(
		SourceCollection collection, boolean examples
	) throws VerificationException {
		var credits = new ArrayList<Credit>();
		for (var entry : collection.inputs()) {
			try {
				var binding = bind(entry);
				var manifest = binding.manifest();
				require(entry.language().equals("bg"));
				var fields = Set.copyOf(entry.fields());
				var roles = new HashSet<>(fields);
				roles.retainAll(Set.of("form", "lemma"));
				require(!roles.isEmpty());
				if (fields.size() == 1) words(binding.profile(), entry.fields().getFirst());
				else features(binding.profile(), entry.fields());

				// Explicit RETAIN keeps annotations transient even when returning examples.
				var uses = new EnumMap<UsagePolicy.Operation, Set<String>>(
					UsagePolicy.Operation.class
				);
				uses.put(PROCESS, fields);
				uses.put(TRANSFORM, fields);
				uses.put(COMPARE, roles);
				if (examples) {
					uses.put(RETAIN, roles);
					uses.put(TRACE, roles);
				}
				ScopeValidator.check(manifest, new ScopeValidator.Request(
					manifest.identity(), "bg", uses, UsagePolicy.Evidence.NONE,
					ScopeValidator.Destination.MEMORY
				));
				var rights = manifest.rights();
				credits.add(new Credit(
					manifest.identity(), manifest.family().id(), rights.credit(), rights.notices()
				));
			} catch (ScopeViolation e) {
				throw new VerificationException(attempt, e.reason().name());
			} catch (SourceManifest.LoadException | RuntimeException e) {
				throw new VerificationException(attempt, "BINDING_MISMATCH");
			}
		}
		return credits;
	}

	enum Use { VERIFY, PROFILE, COUNT, AGGREGATE, TSV, JSONL }

	String preflight(SourceCollection collection, Use use) throws VerificationException {
		String role = null;
		for (var entry : collection.inputs()) {
			try {
				var binding = bind(entry);
				var manifest = binding.manifest();
				var identity = manifest.identity();
				var loaded = binding.profile();
				var targets = entry.fields();
				if (use == Use.PROFILE) {
					require(entry.language().equals("bg"));
					features(loaded, targets);
				} else if (use != Use.VERIFY) {
					require(entry.language().equals("bg") && targets.size() == 1);
					if (role == null) role = targets.getFirst();
					StressComparison.checkRole(role);
					require(role.equals(targets.getFirst()));
					if (use == Use.COUNT) require(role.equals("form"));
					words(loaded, role);
				}
				var fields = Set.copyOf(targets);
				// A persistent destination also requires RETAIN under ScopeValidator.
				var operations = switch (use) {
					case VERIFY -> Map.of(PROCESS, fields, TRACE, fields);
					case PROFILE, COUNT -> Map.of(PROCESS, fields, TRANSFORM, fields);
					case AGGREGATE -> Map.of(PROCESS, fields, TRANSFORM, fields, COMPARE, fields);
					case TSV, JSONL -> Map.of(
						PROCESS, fields, TRANSFORM, fields, COMPARE, fields, TRACE, fields
					);
				};
				var request = new ScopeValidator.Request(
					identity,
					entry.language(),
					operations,
					use == Use.JSONL ? UsagePolicy.Evidence.RECORD_LINKS : UsagePolicy.Evidence.NONE,
					use == Use.PROFILE || use == Use.COUNT || use == Use.AGGREGATE
						? ScopeValidator.Destination.MEMORY : LOCAL
				);
				ScopeValidator.check(manifest, request);
			} catch (ScopeViolation e) {
				throw new VerificationException(attempt, e.reason().name());
			} catch (SourceManifest.LoadException | RuntimeException e) {
				throw new VerificationException(attempt, "BINDING_MISMATCH");
			}
		}
		return role;
	}

	private record Profile(ResourceProfile validated, JsonObject json) {}

	private Profile profile(Input entry) throws VerificationException {
		byte[] bytes = read(entry.profile());
		try {
			var validated = ResourceProfile.load(new ByteArrayInputStream(bytes));
			var json = JsonParser.parseString(new String(bytes, UTF_8)).getAsJsonObject();
			return new Profile(validated, json);
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "BINDING_MISMATCH");
		}
	}

	Mapping mapping(Input entry) throws VerificationException {
		var profile = profile(entry).json();
		return new Mapping(
			profile.get("id").getAsString(),
			profile.get("version").getAsString(),
			options(profile.getAsJsonObject("container"))
		);
	}

	record Features(
		ResourceProfile profile, ContainerOptions container, boolean xml, boolean header
	) {}

	Features features(Input entry) throws VerificationException {
		return features(profile(entry), entry.fields());
	}

	private static Features features(Profile loaded, List<String> targets) {
		require(targets.contains("form"));
		require(Set.of(
			"form", "lemma", "pos", "tag", "pronunciation", "notation", "syllabification",
			"sense", "translation", "identifier", "frequency", "scale"
		).containsAll(targets));
		require(!targets.contains("notation") || targets.contains("pronunciation"));
		require(!targets.contains("scale") || targets.contains("frequency"));

		var profile = loaded.json();
		var input = profile.getAsJsonObject("input");
		var format = input.get("format").getAsString();
		boolean xml = format.equals("xml");
		boolean header = input.has("header") && input.get("header").getAsBoolean();
		if (!xml) {
			require(format.equals("tsv") && input.has("maxFields"));
			require(input.get("maxFields").getAsInt() == targets.size());
		}
		// ResourceProfile already bounds indices to 1..maxFields and checks selector kinds.
		var columns = new HashSet<String>();
		for (var field : profile.getAsJsonArray("fields")) {
			var selector = field.getAsJsonObject();
			if (xml) require(selector.has("texts"));
			else require(columns.add(selector.get(header ? "column" : "index").getAsString()));
		}
		return new Features(
			loaded.validated(), options(profile.getAsJsonObject("container")), xml, header
		);
	}

	WordInput forms(Input entry) throws VerificationException {
		return words(profile(entry), entry.fields().getFirst());
	}

	// ResourceProfile.load has already checked selector types and allowed settings.
	private static WordInput words(Profile loaded, String role) {
		var profile = loaded.json();
		var field = profile.getAsJsonArray("fields").get(0).getAsJsonObject();
		var input = profile.getAsJsonObject("input");
		var container = options(profile.getAsJsonObject("container"));
		return switch (input.get("format").getAsString()) {
			case "text" -> new StressInput(Format.TEXT, container, settings(input));
			case "hunspell-dic" -> {
				var path = field.getAsJsonArray("path");
				require(path.size() == 1 && path.get(0).getAsString().equals("word"));
				yield new StressInput(Format.HUNSPELL_DIC, container, settings(input));
			}
			case "tsv" -> {
				boolean header = input.has("header") && input.get("header").getAsBoolean();
				yield new ProjectedInput(loaded.validated(), container, role, false, header);
			}
			case "xml" -> {
				require(field.has("texts"));
				yield new ProjectedInput(loaded.validated(), container, role, true, false);
			}
			default -> throw new IllegalArgumentException();
		};
	}

	private static TextFormatOptions settings(JsonObject input) {
		var d = TextFormatOptions.DEFAULT;
		return new TextFormatOptions(
			input.has("stripInitialBom") && input.get("stripInitialBom").getAsBoolean(),
			input.has("maxRecordBytes")
				? input.get("maxRecordBytes").getAsInt() : d.maxRecordBytes(),
			d.maxFields()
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
