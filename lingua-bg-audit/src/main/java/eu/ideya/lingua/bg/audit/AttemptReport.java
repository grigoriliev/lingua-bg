package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.SourceCollection.Input;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

final class AttemptReport {
	private final UUID attempt;
	private final EvidenceFile report;
	private long prefix;
	private JsonObject failure;

	AttemptReport(UUID attempt, EvidenceFile report) {
		this.attempt = attempt;
		this.report = report;
	}

	UUID attempt() { return attempt; }

	private JsonObject event(String type) {
		var event = new JsonObject();
		event.addProperty("schemaVersion", 1);
		event.addProperty("attempt", attempt.toString());
		event.addProperty("sequence", report.count() + 1);
		event.addProperty("event", type);
		return event;
	}

	void start(SourceCollection collection) throws IOException {
		var start = event("start");
		start.addProperty("collection", collection.id());
		start.addProperty("revision", collection.revision());
		start.addProperty("collectionSha256", collection.sha256());
		start.addProperty("toolRevision", collection.toolRevision());
		start.addProperty("vendor", System.getProperty("java.vendor"));
		start.addProperty("runtime", Runtime.version().toString());
		boolean modular = AttemptReport.class.getModule().isNamed();
		start.addProperty("launch", modular ? "MODULE_PATH" : "CLASSPATH");
		start.addProperty("command", "source verify");
		start.addProperty("verificationVersion", 1);
		var software = new JsonArray();
		var path = System.getProperty(modular ? "jdk.module.path" : "java.class.path");
		for (String component : path.split(Pattern.quote(File.pathSeparator), -1)) {
			var file = Path.of(component);
			var item = new JsonObject();
			item.addProperty("ordinal", software.size() + 1);
			if (Files.isDirectory(file)) {
				item.addProperty("kind", "UNPACKAGED");
			} else {
				if (!Files.isRegularFile(file)) throw new IOException();
				item.addProperty("kind", "JAR");
				item.addProperty("sha256", Fingerprint.read(file).sha256());
			}
			software.add(item);
		}
		start.add("software", software);
		report.write(start);
	}

	private static JsonArray strings(List<String> strings) {
		var array = new JsonArray();
		strings.forEach(array::add);
		return array;
	}

	static void scope(JsonObject target, Input entry) {
		target.addProperty("encoding", entry.encoding());
		target.addProperty("manifestSha256", entry.manifest().sha256());
		target.addProperty("language", entry.language());
		target.add("fields", strings(entry.fields()));
		target.add("uses", strings(List.of("PROCESS", "TRACE", "RETAIN")));
		target.addProperty("evidence", "NONE");
		var local = ReviewBindings.LOCAL;
		target.addProperty("persistent", local.persistent());
		target.addProperty("outgoing", local.outgoing());
		target.addProperty("shared", local.shared());
		target.addProperty("carriesCredit", local.carriesCredit());
		target.addProperty("carriesNotices", local.carriesNotices());
	}

	static String configuration(Input entry, ContainerOptions options) {
		var config = new JsonObject();
		config.addProperty("verificationVersion", 1);
		config.addProperty("profileSha256", entry.profile().sha256());
		config.addProperty("outer", options.outer().name());
		config.add("members", strings(options.members()));
		config.addProperty("maxDepth", options.maxDepth());
		config.addProperty("maxEntries", options.maxEntries());
		config.addProperty("maxBytes", options.maxBytes());
		scope(config, entry);
		return Fingerprint.hash(config.toString().getBytes(UTF_8));
	}

	void settings(Input entry, ReviewBindings.Mapping mapping) throws IOException {
		var settings = event("settings");
		settings.addProperty("input", entry.id());
		settings.addProperty("source", entry.source().id());
		settings.addProperty("release", entry.source().release());
		settings.addProperty("distribution", entry.source().distribution());
		settings.addProperty("layer", entry.source().layer());
		settings.addProperty("expectedSha256", entry.source().artifactSha256());
		settings.addProperty("profile", mapping.id());
		settings.addProperty("profileVersion", mapping.version());
		settings.addProperty("profileSha256", entry.profile().sha256());
		settings.addProperty("configurationSha256", configuration(entry, mapping.options()));
		settings.addProperty("scopeVersion", SourceManifest.VERSION);
		settings.addProperty("policyVersion", 1);
		scope(settings, entry);
		report.write(settings);
	}

	void measured(Input entry, Fingerprint fingerprint) throws IOException {
		var measured = event("verified");
		measured.addProperty("input", entry.id());
		measured.addProperty("bytes", fingerprint.bytes());
		measured.addProperty("sha256", fingerprint.sha256());
		report.write(measured);
	}

	private static void totals(JsonObject target, long count, Fingerprint inventory) {
		target.addProperty("payloads", count);
		target.addProperty("inventoryBytes", inventory.bytes());
		target.addProperty("inventorySha256", inventory.sha256());
	}

	void success(long count, Fingerprint inventory) throws IOException {
		prefix = report.size();
		failure = event("failure");
		var success = event("success");
		totals(success, count, inventory);
		report.write(success);
	}

	// Replace any provisional success. If a partial write lost the prefix, start at sequence 1.
	void failure(Path path, String code) throws IOException {
		if (failure == null) {
			prefix = report.size();
			failure = event("failure");
		}
		failure.addProperty("code", code);
		try (var channel = FileChannel.open(path, StandardOpenOption.WRITE)) {
			if (channel.size() < prefix) {
				prefix = 0;
				failure.addProperty("sequence", 1);
			}
			channel.truncate(prefix).position(prefix);
			var bytes = ByteBuffer.wrap((failure + "\n").getBytes(UTF_8));
			while (bytes.hasRemaining()) channel.write(bytes);
		}
	}
}
