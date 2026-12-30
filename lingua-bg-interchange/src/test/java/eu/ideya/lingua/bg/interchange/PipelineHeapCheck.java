package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.OutputStream;

/** Run in a separate small JVM as described in DEVELOPMENT.md. */
class PipelineHeapCheck {
	public static void main(String[] args) throws IOException {
		int total = 100_000;
		String prefix = "x".repeat(1024);
		var source = new RecordProducer<String>() {
			private boolean started;

			@Override
			public void produce(RecordConsumer<? super String> emit) throws IOException {
				if(started) throw new AssertionError("Repeated source");
				started = true;
				for(int i = 0; i < total; i++) emit.accept(prefix + i);
			}
		};
		var counter = new RecordSession<String>() {
			int count;

			@Override
			protected void writeRecord(String value) {
				if(!value.equals(prefix + count)) throw new AssertionError(count);
				count++;
			}
		};
		RecordPipeline.run(source, out -> counter, OutputStream.nullOutputStream());
		if(counter.count != total) throw new AssertionError(counter.count);
		System.out.println(counter.count);
	}
}
