package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.HunspellDicRecord;
import eu.ideya.lingua.bg.interchange.HunspellFormats;
import eu.ideya.lingua.bg.interchange.RecordFormatException;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import eu.ideya.lingua.bg.interchange.TextFormatOptions;
import eu.ideya.lingua.bg.interchange.TextFormats;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

record StressInput(Format format, ContainerOptions container, TextFormatOptions settings)
	implements WordInput {
	@Override
	public String visit(ArtifactPass file, StressCounts counts) throws StressException {
		visit(file.path(), counts);
		return null;
	}

	void visit(Path path, StressCounts counts) throws StressException {
		try {
			long before = counts.payloads();
			new ResourceSource(path).visit(container, (location, payload) -> {
				var depth = location.steps().stream().filter(step -> step.name() != null).count();
				if (depth != container.members().size()) throw new IOException();
				counts.begin(location);
				try {
					read(payload, counts);
				} finally {
					counts.end();
				}
			});
			if (counts.payloads() == before) throw new IOException();
		} catch (ArithmeticException e) {
			throw new StressException("LIMIT");
		} catch (RecordFormatException e) {
			throw new StressException("RECORD_FAILED");
		} catch (IOException | RuntimeException e) {
			throw new StressException("SELECTION_FAILED");
		}
	}

	private void read(InputStream payload, StressCounts counts) throws IOException {
		switch (format) {
			case TEXT -> TextFormats.registry(settings).reader(TextFormats.TEXT)
				.orElseThrow().read(payload, counts::accept);
			case HUNSPELL_DIC -> HunspellFormats.registry(settings).reader(HunspellFormats.DIC)
				.orElseThrow().read(payload, record -> {
					switch (record) {
						case HunspellDicRecord.Count _ -> counts.header();
						case HunspellDicRecord.Blank _ -> counts.accept("");
						case HunspellDicRecord.Entry entry -> counts.accept(entry.word());
					}
				});
		}
	}
}
