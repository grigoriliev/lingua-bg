package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ManifestChecks.require;
import static eu.ideya.lingua.bg.audit.SourceManifest.LoadException.Reason.INVALID_MANIFEST;
import static eu.ideya.lingua.bg.audit.SourceManifest.LoadException.Reason.MANIFEST_IO;
import static eu.ideya.lingua.bg.audit.SourceManifest.LoadException.Reason.UNSUPPORTED_VERSION;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import eu.ideya.lingua.bg.audit.SourceManifest.LoadException;
import eu.ideya.lingua.bg.audit.SourceManifest.Rights;
import eu.ideya.lingua.bg.audit.UsagePolicy.Operation;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class ManifestLoader {
	private static final int MAX_BYTES = 1 << 20;

	private ManifestLoader() {}

	static SourceManifest load(InputStream input) throws LoadException {
		byte[] bytes;
		try {
			bytes = input.readNBytes(MAX_BYTES + 1);
		} catch (IOException | RuntimeException e) {
			throw new LoadException(MANIFEST_IO);
		}
		try {
			require(bytes.length <= MAX_BYTES);
			var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
			require(!text.isEmpty() && text.charAt(0) != '\ufeff');
			return manifest((Members) parse(text.toString()));
		} catch (IOException | RuntimeException e) {
			throw new LoadException(INVALID_MANIFEST);
		}
	}

	static Object parse(String text) throws IOException {
		try (var reader = new JsonReader(new StringReader(text))) {
			reader.setStrictness(Strictness.STRICT);
			reader.setNestingLimit(32);
			var value = read(reader);
			require(reader.peek() == JsonToken.END_DOCUMENT);
			return value;
		}
	}

	private record NumberToken(String spelling) {}

	private static Object read(JsonReader reader) throws IOException {
		return switch (reader.peek()) {
			case BEGIN_OBJECT -> {
				reader.beginObject();
				var members = new Members();
				while (reader.hasNext()) {
					var key = reader.nextName();
					require(!members.values.containsKey(key));
					members.values.put(key, read(reader));
				}
				reader.endObject();
				yield members;
			}
			case BEGIN_ARRAY -> {
				reader.beginArray();
				var items = new ArrayList<>();
				while (reader.hasNext()) {
					items.add(read(reader));
				}
				reader.endArray();
				yield items;
			}
			case STRING -> reader.nextString();
			case NUMBER -> new NumberToken(reader.nextString());
			case BOOLEAN -> reader.nextBoolean();
			default -> throw new IllegalArgumentException();
		};
	}

	// Consume every member exactly once. Casts enforce token types without coercion.
	private static final class Members {
		final Map<String, Object> values = new HashMap<>();

		Object take(String key) {
			require(values.containsKey(key));
			return values.remove(key);
		}

		String string(String key) {
			return (String) take(key);
		}

		Optional<String> optional(String key) {
			return Optional.ofNullable((String) values.remove(key));
		}

		List<String> strings(String key) {
			return ((List<?>) take(key)).stream().map(String.class::cast).toList();
		}

		Set<String> fields(String key) {
			return Set.copyOf(ManifestChecks.unique(strings(key)));
		}

		void finish() {
			require(values.isEmpty());
		}
	}

	private static <T extends Enum<T>> T label(Class<T> type, String value) {
		for (T item : type.getEnumConstants()) {
			if (item.name().toLowerCase(Locale.ROOT).equals(value)) {
				return item;
			}
		}
		throw new IllegalArgumentException();
	}

	private static SourceManifest manifest(Members root) throws LoadException {
		var version = ((NumberToken) root.take("schemaVersion")).spelling();
		require(version.matches("-?[0-9]+"));
		if (!version.equals("1")) {
			throw new LoadException(UNSUPPORTED_VERSION);
		}
		var source = (Members) root.take("source");
		var layer = new SourceLayer(
			source.string("layer"), label(SourceLayer.Status.class, source.string("layerStatus"))
		);
		var identity = new SourceIdentity(
			source.string("id"),
			source.string("release"),
			source.string("distribution"),
			source.string("artifactSha256"),
			layer
		);
		var links = (List<?>) source.take("derivations");
		var family = new SourceFamily(
			source.string("family"),
			label(SourceFamily.Ancestry.class, source.string("ancestry")),
			links.stream().map(item -> link((Members) item)).toList()
		);
		var result = new SourceManifest(
			identity,
			source.string("name"),
			family,
			rights((Members) root.take("rights")),
			policy((Members) root.take("scope"), (Members) root.take("permissions"))
		);
		source.finish();
		root.finish();
		return result;
	}

	private static SourceDerivation link(Members m) {
		var link = new SourceDerivation(
			m.string("id"),
			m.string("release"),
			m.string("distribution"),
			m.string("layer"),
			m.string("method"),
			label(SourceDerivation.Certainty.class, m.string("certainty"))
		);
		m.finish();
		return link;
	}

	private static Rights rights(Members m) {
		var rights = new Rights(
			m.optional("license"),
			m.optional("reviewReference"),
			label(Rights.Status.class, m.string("status")),
			m.string("credit"),
			m.strings("notices")
		);
		m.finish();
		return rights;
	}

	private static UsagePolicy policy(Members scope, Members permissions) {
		var grants = new EnumMap<Operation, Boolean>(Operation.class);
		permissions.values.forEach((key, value) ->
			grants.put(label(Operation.class, key), (Boolean) value)
		);
		var limits = new EnumMap<Operation, Set<String>>(Operation.class);
		if (scope.values.containsKey("operationFields")) {
			var fields = (Members) scope.take("operationFields");
			for (var key : Set.copyOf(fields.values.keySet())) {
				limits.put(label(Operation.class, key), fields.fields(key));
			}
		}
		var evidence = new UsagePolicy.Evidence(
			(boolean) scope.take("retainRecordOrder"),
			(boolean) scope.take("retainRecordIdentifiers"),
			(boolean) scope.take("retainSourcePositions")
		);
		var result = new UsagePolicy(
			grants, scope.string("language"), scope.fields("allowedFields"), limits, evidence
		);
		scope.finish();
		return result;
	}
}
