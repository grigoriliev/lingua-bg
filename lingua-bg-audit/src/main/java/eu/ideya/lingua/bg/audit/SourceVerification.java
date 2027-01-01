package eu.ideya.lingua.bg.audit;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Local source-level verification. Keep the trusted input tree, launch files and output parent
 * stationary throughout. No records are decoded. Success grants no permission for later use.
 */
public final class SourceVerification {
	private SourceVerification() {}

	/** The detached evidence for one successful attempt. */
	public record Receipt(
		UUID attemptId,
		String collectionSha256,
		int inputs,
		long payloads,
		long inventoryBytes,
		String inventorySha256,
		long reportEvents,
		long reportBytes,
		String reportSha256
	) {
		JsonObject json() {
			var object = new JsonObject();
			object.addProperty("schemaVersion", 1);
			object.addProperty("attempt", attemptId.toString());
			object.addProperty("collectionSha256", collectionSha256);
			object.addProperty("inputs", inputs);
			object.addProperty("payloads", payloads);
			object.addProperty("inventoryBytes", inventoryBytes);
			object.addProperty("inventorySha256", inventorySha256);
			object.addProperty("reportEvents", reportEvents);
			object.addProperty("reportBytes", reportBytes);
			object.addProperty("reportSha256", reportSha256);
			return object;
		}
	}

	/**
	 * Check pinned metadata and M0 PROCESS, TRACE and local RETAIN for all mapped fields
	 * before artifact access. Require a fresh run directory outside root with an existing
	 * parent. Own and close all opened files. Treat any failed run as incomplete.
	 */
	public static Receipt verify(
		SourceCollection collection, Path root, Path run
	) throws VerificationException {
		return verify(collection, root, run, EvidenceFile.CREATE);
	}

	static Receipt verify(
		SourceCollection collection, Path root, Path run, EvidenceFile.Factory factory
	) throws VerificationException {
		var attempt = UUID.randomUUID();
		var reviews = new ReviewBindings(attempt, root);
		reviews.preflight(collection);
		try {
			Path parent = LocalFiles.directory(run.toAbsolutePath().getParent());
			if (parent.startsWith(reviews.root())) throw new IOException();
			Files.createDirectory(run);
			return execute(attempt, collection, reviews, run, factory);
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(attempt, "OUTPUT_IO");
		}
	}

	private static Receipt execute(
		UUID attempt,
		SourceCollection collection,
		ReviewBindings reviews,
		Path run,
		EvidenceFile.Factory factory
	) throws IOException, VerificationException {
		var path = run.resolve("report.jsonl");
		var report = new EvidenceFile(path, factory);
		var events = new AttemptReport(attempt, report);
		var inventoryPath = run.resolve("inventory.jsonl");
		var files = new ArrayList<ArtifactPass>();
		try {
			EvidenceFile inventory;
			Fingerprint data;
			// A close failure must override even a refusal with suppression disabled.
			try {
				events.start(collection);
				inventory = new EvidenceFile(inventoryPath, factory);
				try {
					process(collection, reviews, events, inventory, files);
				} finally {
					inventory.close();
				}
				data = inventory.confirm();
				for (int i = 0; i < files.size(); i++) {
					files.get(i).stable(attempt);
					ArtifactPass.measure(attempt, reviews, collection.inputs().get(i));
				}
				events.success(inventory.count(), data);
			} finally {
				report.close();
			}
			var log = report.confirm();
			var result = new Receipt(
				attempt,
				collection.sha256(),
				collection.inputs().size(),
				inventory.count(),
				data.bytes(),
				data.sha256(),
				report.count(),
				log.bytes(),
				log.sha256()
			);
			publish(run, factory, result, files);
			return result;
		} catch (IOException | RuntimeException | VerificationException e) {
			String code = e instanceof VerificationException v ? v.code() : "OUTPUT_IO";
			events.failure(path, code);
			throw e;
		}
	}

	private static void publish(
		Path run, EvidenceFile.Factory factory, Receipt result, List<ArtifactPass> files
	) throws IOException, VerificationException {
		Path pending = run.resolve("pending.json");
		Path complete = run.resolve("complete.json");
		var receipt = new EvidenceFile(pending, factory);
		Path owned = pending;
		try {
			try (receipt) {
				receipt.write(result.json());
			}
			receipt.confirm();
			BundleCheck.validate(run, pending, result);
			for (var file : files) file.stable(result.attemptId());
			Files.move(pending, complete);
			owned = complete;
			if (!result.equals(BundleCheck.read(run))) throw new IOException();
			for (var file : files) file.stable(result.attemptId());
		} catch (IOException | RuntimeException | VerificationException e) {
			Files.deleteIfExists(owned);
			throw e;
		}
	}

	private static void process(
		SourceCollection collection,
		ReviewBindings reviews,
		AttemptReport events,
		EvidenceFile inventory,
		List<ArtifactPass> files
	) throws VerificationException, IOException {
		var attempt = events.attempt();
		for (var entry : collection.inputs()) {
			events.settings(entry, reviews.mapping(entry));
			var file = ArtifactPass.measure(attempt, reviews, entry);
			files.add(file);
			events.measured(entry, file.fingerprint());
		}
		for (int i = 0; i < files.size(); i++) {
			var entry = collection.inputs().get(i);
			Selection.visit(attempt, collection, reviews, entry, files.get(i), inventory);
		}
	}

	/** Recheck closed evidence only. A matching bundle does not authenticate its producer. */
	public static Receipt check(Path run) throws VerificationException {
		try {
			return BundleCheck.read(run);
		} catch (IOException | RuntimeException e) {
			throw new VerificationException(UUID.randomUUID(), "OUTPUT_IO");
		}
	}
}
