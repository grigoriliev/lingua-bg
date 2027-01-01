package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ExtractionSummary;
import eu.ideya.lingua.bg.interchange.ResourceProfiles;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectionRunTest {
	@TempDir Path work;
	ProjectedInput input;
	ArtifactPass file;
	ExtractionSummary summary;
	String report;
	String data;

	void extract(Mode mode) throws Exception {
		var fixture = new CollectionFixture(work.resolve("tree"));
		fixture.projections();
		var entry = fixture.load().inputs().getFirst();
		var id = UUID.randomUUID();
		var reviews = new ReviewBindings(id, fixture.root);
		file = ArtifactPass.measure(id, reviews, entry);
		input = (ProjectedInput) reviews.forms(entry);
		var values = new ByteArrayOutputStream();
		var events = new ByteArrayOutputStream();
		summary = ResourceProfiles.run(
			input.profile(), new ResourceSource(file.path()), values, events, mode, null
		);
		data = values.toString(UTF_8);
		report = events.toString(UTF_8);
	}

	private boolean features;

	void replay(Mode mode, String events, String values) throws Exception {
		ProjectionEvidence run = features
			? new FeatureRun(file, true, new FeatureCounts(false, List.of("form")))
			: new ProjectionRun(input, file, new StressCounts(), mode);
		var frames = new ProjectionSink(run::data);
		try (var trace = new ProjectionSink(run::event);
			 var out = new DigestOutputStream(frames, run.digest)) {
			var rows = values.lines().iterator();
			for (var event : events.lines().toList()) {
				var json = CollectionFixture.json(event);
				if (mode == Mode.SUMMARY && json.get("event").getAsString().equals("success")) {
					for (byte b : values.getBytes(UTF_8)) out.write(b);
				} else if (json.has("outputCount") && json.get("outputCount").getAsInt() == 1) {
					out.write((rows.next() + "\n").getBytes(UTF_8));
				}
				trace.write((event + "\n").getBytes(UTF_8));
			}
			run.verify(summary, frames.bytesWritten);
		}
		assertThrows(IOException.class, () -> frames.write(0));
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void summary(boolean features) throws Exception {
		this.features = features;
		extract(Mode.SUMMARY);
		replay(Mode.SUMMARY, report, data);
		for (var bad : List.of(
			report.replace("\"seq\":2", "\"seq\":4"),
			report.replace("SUMMARY", "RECORDS"),
			report.replace(summary.inputSha256(), "wrong"),
			report.replace("\"outputBytes\":" + summary.outputBytes(), "\"outputBytes\":0"),
			report.replace("\"payloads\":1", "\"payloads\":-1"),
			report.replace(summary.outputSha256(), "wrong"),
			report.replace(summary.configSha256(), "0".repeat(64)),
			report.replace("\"decoded\":3", "\"decoded\":2"),
			report.replace(summary.runId().toString(), UUID.randomUUID().toString()),
			report.substring(0, report.lastIndexOf('\n', report.length() - 2) + 1)
		)) {
			assertThrows(IllegalArgumentException.class, () -> replay(Mode.SUMMARY, bad, data));
		}
		for (var bad : List.of(
			data.replace("form", "lemma"), data.replace("кни́га", "вода́"),
			"{\"form\":[]}\n", "{\"form\":null}\n", data + data
		)) {
			assertThrows(IllegalArgumentException.class, () -> replay(Mode.SUMMARY, report, bad));
		}
	}

	@Test
	void records() throws Exception {
		extract(Mode.RECORDS);
		replay(Mode.RECORDS, report, data);
		for (var bad : List.of(
			report.replace("\"firstOutput\":null", "\"firstOutput\":1"),
			report.replace("\"firstOutput\":2", "\"firstOutput\":1"),
			report.replace("\"firstOutput\":1", "\"firstOutput\":2"),
			report.replace("\"input\":3", "\"input\":1"),
			report.replace("\"payloads\":1", "\"payloads\":2"),
			report.replace("\"outputCount\":1", "\"outputCount\":0"),
			report.replace("\"event\":\"record\"", "\"event\":\"success\"")
		)) {
			assertThrows(IllegalArgumentException.class, () -> replay(Mode.RECORDS, bad, data));
		}
	}

	@Test
	void unclaimedData() throws Exception {
		extract(Mode.RECORDS);
		var run = new ProjectionRun(input, file, new StressCounts(), Mode.RECORDS);
		try (var trace = new ProjectionSink(run::event);
			 var frames = new ProjectionSink(run::data)) {
			// Start, source, payload, filtered header. Skip the first data record event.
			var events = report.lines().toList();
			for (var event : events.subList(0, 4)) trace.write((event + "\n").getBytes(UTF_8));
			var row = (data.lines().findFirst().orElseThrow() + "\n").getBytes(UTF_8);
			frames.write(row);
			assertThrows(IllegalArgumentException.class, () -> frames.write(row));
			var terminal = CollectionFixture.json(events.getLast());
			terminal.addProperty("seq", 5);
			assertThrows(IllegalArgumentException.class, () ->
				trace.write((terminal + "\n").getBytes(UTF_8))
			);
		}
	}

	@Test
	void cleanup() throws Exception {
		var partial = new ProjectionSink(_ -> {});
		partial.write('{');
		assertThrows(IOException.class, partial::close);
		assertThrows(IOException.class, () -> partial.write('}'));
		try (var sink = new ProjectionSink(_ -> {})) {
			assertThrows(IOException.class, () -> sink.write(new byte[] {-1, 10}));
			assertThrows(IOException.class, () -> sink.write(new byte[(8 << 20) + 1]));
		}
	}
}
