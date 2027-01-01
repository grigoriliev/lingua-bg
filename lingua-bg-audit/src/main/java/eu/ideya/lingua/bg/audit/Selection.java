package eu.ideya.lingua.bg.audit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.SourceCollection.Input;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.IOException;
import java.util.UUID;

final class Selection {
	private Selection() {}

	private static JsonObject row(
		SourceCollection collection, Input entry, ResourceLocation location
	) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("collection", collection.id());
		row.addProperty("revision", collection.revision());
		row.addProperty("input", entry.id());
		row.addProperty("artifactSha256", entry.source().artifactSha256());
		var layers = new JsonArray();
		for (var step : location.steps()) {
			var layer = new JsonObject();
			layer.addProperty("kind", step.layer().name());
			layer.addProperty("position", step.position());
			layers.add(layer);
		}
		row.add("layers", layers);
		return row;
	}

	static void visit(
		UUID attempt,
		SourceCollection collection,
		ReviewBindings reviews,
		Input entry,
		ArtifactPass file,
		EvidenceFile inventory
	) throws VerificationException {
		var options = reviews.mapping(entry).options();
		file.stable(attempt);
		long before = inventory.count();
		try {
			new ResourceSource(file.path()).visit(options, (location, payload) ->
				inventory.write(row(collection, entry, location))
			);
		} catch (IOException | RuntimeException e) {
			file.stable(attempt);
			String code = inventory.failed() ? "OUTPUT_IO" : "SELECTION_FAILED";
			throw new VerificationException(attempt, code);
		}
		file.stable(attempt);
		if (inventory.count() == before) {
			throw new VerificationException(attempt, "SELECTION_FAILED");
		}
	}
}
