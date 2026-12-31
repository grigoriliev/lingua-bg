# Lingua-BG Interchange developer guide

Use the Java API to convert records. Use the [CLI](README.md#inspect-and-list)
to check what a file contains. Interchange runs independently of Core and Audit.

## Convert TSV to CSV

`ResourceSource` detects compression and archives by content. You choose the
record format inside. This example treats every file in the input as TSV and
writes one CSV stream in encounter order, without collecting the rows.

From the repository root in a Unix shell, build with JDK 25 and Maven.

```sh
cd lingua-bg-interchange
mvn verify dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
cp="target/lingua-bg-interchange-0.1.0-SNAPSHOT.jar:$(cat target/cp.txt)"
```

For a separate Maven project, run `mvn install` in this module and depend on
`eu.ideya.lingua.bg:lingua-bg-interchange:0.1.0-SNAPSHOT`. Named modules add
`requires eu.ideya.lingua.bg.interchange;`.

Save as `target/Convert.java`.

```java
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.DelimitedRow;
import eu.ideya.lingua.bg.interchange.RecordPipeline;
import eu.ideya.lingua.bg.interchange.RecordProducer;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import eu.ideya.lingua.bg.interchange.TextFormats;
import java.io.IOException;
import java.nio.file.Path;

class Convert {
	public static void main(String[] args) throws IOException {
		var formats = TextFormats.registry();
		var tsv = formats.reader(TextFormats.TSV).orElseThrow();
		var csv = formats.streamingWriter(TextFormats.CSV).orElseThrow();
		var source = new ResourceSource(Path.of(args[0]));
		RecordProducer<DelimitedRow> rows = emit -> source.visit(
			ContainerOptions.DEFAULT, (where, input) -> tsv.read(input, emit)
		);
		RecordPipeline.run(rows, csv, System.out);
		System.out.flush();
	}
}
```

Try a plain file, then the same file inside a ZIP.

```sh
printf 'книга\t001\nи\tсъюз, частица\nѝ\t\n' > target/words.tsv
java -cp "$cp" target/Convert.java target/words.tsv
jar --create --no-manifest --file target/words.zip -C target words.tsv
java -cp "$cp" target/Convert.java target/words.zip
```

Both runs print the same CSV. The leading zeros survive, the comma triggers
quoting and the final empty field stays in place.

```text
книга,001
и,"съюз, частица"
ѝ,
```

For a mixed archive, [select members by exact name](README.md#named-client-reading-a-tsv-archive).
Read each borrowed stream inside its callback. The reader starts fresh for
each member, so even a missing final newline cannot join two members' rows.

## Adapt the converter

**Keep only words with a nonempty second field.** Replace the
`RecordPipeline.run` line with this transform. It skips short rows and emits
the first field as one line of text. The sample prints `книга` and `и`.

```java
var text = formats.streamingWriter(TextFormats.TEXT).orElseThrow();
RecordPipeline.run(rows, (row, emit) -> {
	var fields = row.fields();
	if(fields.size() > 1 && !fields.get(1).isEmpty()) emit.accept(fields.getFirst());
}, text, System.out);
```

**Already have rows in memory?** Use the ordinary writer with an iterable.
For example, replace the body of `main` with the following to print `книга,001`.

```java
var row = new DelimitedRow(java.util.List.of("книга", "001"));
var csv = TextFormats.registry().writer(TextFormats.CSV).orElseThrow();
csv.write(java.util.List.of(row), System.out);
System.out.flush();
```

CSV and TSV share immutable `DelimitedRow` values. Text uses `String`.
Headers are ordinary records. For an application-specific type,
[register a reader or writer](README.md#register-a-format-in-a-java-application)
on an empty builder. Lookup matches both ID and class. A writer that only
accepts iterables won't appear in `streamingWriter`.

## Handle failures

- Check `RecordFormatException.formatId()`, `recordNumber()` and `reason()`.
  Input positions start at 1 per payload. Keep `where` for context. Output
  positions count emitted records across the whole pipeline.
- Check [format limits](README.md#read-and-write-built-in-formats) for oversized
  records and [container limits](README.md#local-containers) for total expansion.
  Even skipped members count toward traversal limits.
- Let failures propagate. The pipeline finishes its writer only after the
  entire visit succeeds. Earlier bytes can survive a failure. For all-or-nothing
  file output, write to a temporary file and publish it only after successful
  completion and close. You own flushing and closing streams you supply.

## Stream a JSON array to JSON Lines

Use the build and `cp` variable above from the Interchange directory. Save
this as `target/Lines.java`. Choose array-element mode when each direct element
is a separate record. The default treats the whole array as one record.

```java
import eu.ideya.lingua.bg.interchange.JsonFormatOptions;
import eu.ideya.lingua.bg.interchange.JsonFormats;
import eu.ideya.lingua.bg.interchange.RecordPipeline;
import java.io.IOException;

class Lines {
	public static void main(String[] args) throws IOException {
		var options = new JsonFormatOptions(JsonFormatOptions.Mode.ARRAY_ELEMENTS, 8 << 20, 128);
		var formats = JsonFormats.registry(options);
		var array = formats.reader(JsonFormats.JSON).orElseThrow();
		var lines = formats.streamingWriter(JsonFormats.JSONL).orElseThrow();
		RecordPipeline.run(emit -> array.read(System.in, emit), lines, System.out);
		System.out.flush();
	}
}
```

```sh
printf '[{"form":"ѝ","score":1.2300},null,["и","и"]]' | java -cp "$cp" target/Lines.java
```

The nested array stays on one line and the score keeps its trailing zeros.

```text
{"form":"ѝ","score":1.2300}
null
["и","и"]
```

See the [JSON rules and archive example](README.md#json-and-json-lines)
for limits, error categories and writing a single array across members.

## Trace an extraction

With the same `cp` and working directory, save this as `target/Trace.java`.
Keep the source unchanged. The two fresh output files must be independent.
Enable RECORDS only if you can retain ordering and positions.

```java
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.Extraction;
import eu.ideya.lingua.bg.interchange.ExtractionDeclaration;
import eu.ideya.lingua.bg.interchange.ExtractionRequest;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import eu.ideya.lingua.bg.interchange.TextFormats;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

class Trace {
	public static void main(String[] args) throws IOException {
		var source = new ResourceSource(Path.of("target/in.txt"));
		var text = new ExtractionRequest.Codec<>(TextFormats.TEXT);
		var request = new ExtractionRequest<>(
			source, ContainerOptions.DEFAULT, text, text,
			new ExtractionDeclaration("demo", "repeat"), ExtractionRequest.Mode.RECORDS
		);
		try(var data = Files.newOutputStream(Path.of("target/out.txt"));
			var report = Files.newOutputStream(Path.of("target/report.jsonl"))) {
			var run = Extraction.run(request, (word, emit) -> {
				if(word.isEmpty()) return;
				emit.accept(word);
				emit.accept(word);
			}, data, report);
			System.out.println(run.completed() + " " + run.filtered() + " " + run.accepted());
		}
	}
}
```

```sh
printf '\nѝ\n' > target/in.txt
java -cp "$cp" target/Trace.java
cat target/out.txt
```

Expected output

```text
2 1 2
ѝ
ѝ
```

In `target/report.jsonl`, the two record events have
`(firstOutput, outputCount)` pairs `(null, 0)` and `(1, 2)`. Run IDs and
times vary. Check the [version 1 rules](README.md#extraction-provenance)
and both file closes before using the results. Omit the trace detail by
using the four-argument request constructor with format keys.

## Run a resource profile

Save the [example profile](README.md#resource-profiles) as `target/words.json`
and the following as `target/Project.java`. Use the same `cp` from the module
directory. This small example keeps the summary report in memory and lends
standard output to the runner. For production, supply independent file streams
and check both closes. See [mapping rules](README.md#mapping-and-headers)
and [CLI options](README.md#extract-command) for limits and file handling.

```java
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import eu.ideya.lingua.bg.interchange.ResourceProfiles;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Project {
	public static void main(String[] args) throws IOException {
		ResourceProfile profile;
		try(var input = Files.newInputStream(Path.of("target/words.json"))) {
			profile = ResourceProfile.load(input);
		}
		var source = new ResourceSource(Path.of("target/words.zip"));
		var report = new ByteArrayOutputStream();
		var run = ResourceProfiles.run(profile, source, System.out, report);
		System.out.flush();
		System.err.printf("%d %d %d %d %d%n", run.payloads(), run.decoded(),
			run.completed(), run.filtered(), run.accepted());
	}
}
```

```sh
mkdir -p target/data
printf 'pos\tword\nN\tезик\n' > target/data/words.tsv
jar --create --no-manifest --file target/words.zip -C target data/words.tsv
javac -cp "$cp" -d target target/Project.java
java -cp "target:$cp" Project
```

Standard output contains `{"form":"език","tag":"N"}` and LF. Standard error
shows `1 2 2 1 1` for payloads, decoded, completed, filtered and accepted.
The header counts as one filter. Reuse the loaded profile across independent
runs. Only callers choosing `ExtractionRequest.Mode.RECORDS` in the six-argument
overload receive individual positions. Its last argument is an optional
software revision (use `null` if unknown).

## Round-trip annotated sentences

Save this as `Sentences.java` and run `java -cp "$cp" Sentences.java` with
the classpath above. One callback carries the comments and all rows together.
See [CoNLL-U sentence rules](README.md#conll-u-sentences) for validation and limits.

```java
import eu.ideya.lingua.bg.interchange.ConlluFormats;
import eu.ideya.lingua.bg.interchange.RecordPipeline;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

class Sentences {
	public static void main(String[] args) throws Exception {
		var registry = ConlluFormats.registry();
		var reader = registry.reader(ConlluFormats.CONLLU).orElseThrow();
		var writer = registry.streamingWriter(ConlluFormats.CONLLU).orElseThrow();
		String text = "# sent_id = demo-1\r\n1\tЧета\tчета\tVERB\t_\tPerson=1\t0\troot\t_\t_";
		var input = new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
		RecordPipeline.run(sink -> reader.read(input, sink), writer, System.out);
	}
}
```

Expect literal tabs, LF endings and a final empty line.

```text
# sent_id = demo-1
1	Чета	чета	VERB	_	Person=1	0	root	_	_

```

For JSON Lines output, use the [Bulgarian sentence profile](README.md#conll-u-profiles)
with `ResourceProfiles.run` or the [extract CLI](README.md#extract-command).
The path `["rows",0,"FORM"]` selects `Чета` from this example. Use `[]` to
keep the comments and every row in one object.

## Round-trip a Hunspell dictionary

Save this as `Words.java` and run `java -cp "$cp" Words.java` on JDK 25.
Keep the approximate count and both entries in one session. For an affix
file, use `HunspellFormats.AFF` in both lookups and a separate session.
See the [format rules](README.md#hunspell-files) and [extract options](README.md#extract-command).

```java
import eu.ideya.lingua.bg.interchange.HunspellFormats;
import eu.ideya.lingua.bg.interchange.RecordPipeline;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

class Words {
	public static void main(String[] args) throws Exception {
		var formats = HunspellFormats.registry();
		var reader = formats.reader(HunspellFormats.DIC).orElseThrow();
		var writer = formats.streamingWriter(HunspellFormats.DIC).orElseThrow();
		String source = "01\r\nкнига/A st:книга po:N\r\nкнига";
		var input = new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8));
		RecordPipeline.run(sink -> reader.read(input, sink), writer, System.out);
	}
}
```

Expect three lines, each ending in LF.

```text
01
книга/A st:книга po:N
книга
```

For selected JSON Lines fields, follow the [two archive profiles](README.md#hunspell-archive-profiles).
Each run reads one role and writes its own report.

## Round-trip an XML entry

Save as `target/Entry.java` and run `java -cp "$cp" target/Entry.java`
with the JDK 25 setup above. Each matching entry is a standalone value.

```java
import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.XmlFormatOptions;
import eu.ideya.lingua.bg.interchange.XmlFormats;
import eu.ideya.lingua.bg.interchange.XmlName;
import java.io.ByteArrayInputStream;
import java.util.List;

class Entry {
	public static void main(String[] args) throws Exception {
		var path = List.of(new XmlName("lex"), new XmlName("urn:bg", "entry"));
		var formats = XmlFormats.registry(new XmlFormatOptions(8192, 8, path, null));
		var reader = formats.reader(XmlFormats.XML).orElseThrow();
		var writer = formats.writer(XmlFormats.XML).orElseThrow();
		String xml = "<lex xmlns:b='urn:bg'><b:entry>книга</b:entry></lex>";
		reader.read(new ByteArrayInputStream(xml.getBytes(UTF_8)),
			entry -> writer.write(List.of(entry), System.out));
	}
}
```

Expect `<n1:entry xmlns:n1="urn:bg">книга</n1:entry>` without a final newline.
For several entries in one document, open one session with a wrapper.
See [XML rules](README.md#xml), [XML profiles](README.md#xml-profiles)
and [extract options](README.md#extract-command).

## Round-trip RDF statements

Save as `target/Labels.java`. This reads a Turtle abbreviation, writes
two N-Triples statements and reads them back in order. A duplicate label
still produces a second callback.

```java
import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RdfFormats;
import eu.ideya.lingua.bg.interchange.RdfStatement.Literal;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

class Labels {
	public static void main(String[] args) throws IOException {
		var formats = RdfFormats.registry();
		var turtle = formats.reader(RdfFormats.TTL).orElseThrow();
		var triples = formats.streamingWriter(RdfFormats.NT).orElseThrow();
		var text = "<urn:word> <urn:label> 'език'@BG, 'език'@BG .";
		var bytes = new ByteArrayOutputStream();
		try(var session = triples.open(bytes)) {
			turtle.read(new ByteArrayInputStream(text.getBytes(UTF_8)), session);
			session.finish();
		}
		var reader = formats.reader(RdfFormats.NT).orElseThrow();
		reader.read(new ByteArrayInputStream(bytes.toByteArray()), row -> {
			if(row.object() instanceof Literal label) {
				System.out.println(label.value() + " " + label.language());
			}
		});
	}
}
```

Run `java -cp "$cp" target/Labels.java` on JDK 25 with the classpath
from the first example. Expect two lines.

```text
език bg
език bg
```

Use `RdfFormats.NQ` to keep named graphs. See [RDF rules and limits](README.md#rdf-statements),
[RDF profiles](README.md#rdf-profiles) and [CLI options](README.md#extract-command).
