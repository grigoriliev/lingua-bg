# Lingua-BG Interchange

Start with the [developer guide](DEVELOPER_GUIDE.md) for a runnable TSV-to-CSV
converter. This page covers format rules, named Java clients and CLI options.

Build from the repository root with JDK 25 and Maven.

```sh
mvn -f lingua-bg-interchange/pom.xml clean verify
jar=lingua-bg-interchange/target/lingua-bg-interchange-0.1.0-SNAPSHOT.jar
mvn -f lingua-bg-interchange/pom.xml dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
path="$jar:$(cat lingua-bg-interchange/target/cp.txt)"
```

The examples use a Unix shell. Include every runtime dependency on both launch paths, including Gson 2.15.0
and its Error Prone annotations dependency, Woodstox 7.1.1 and Stax2 API 4.2.2.
Regenerate `cp.txt` after upgrading from Java 21. RDF4J Rio 6.1.0 and
its dependencies are required on both paths. Keep the original RDF4J JAR
names because the JPMS names depend on them. Include java.xml in custom
runtime images. The CLI uses the optional SLF4J 2.0.20 no-op provider.
Maven consumers should supply one compatible provider in their application.

## Read and write built-in formats

Use `BuiltInFormats.registry()` for all twelve formats or pass both
`TextFormatOptions` and `JsonFormatOptions` with optional third argument `XmlFormatOptions` for [XML](#xml) and optional fourth argument `RdfFormatOptions` for [RDF](#rdf-statements).
`JsonFormats.registry()` provides [JSON and JSON Lines](#json-and-json-lines).
All twelve keys support readers, iterable writers and session writers.

### Hunspell files

Use `HunspellFormats.registry()` for just `DIC` (`hunspell-dic`, `HunspellDicRecord`)
and `AFF` (`hunspell-aff`, `HunspellAffRecord`). Select one role explicitly.
Neither reader looks for a companion, resolves flags or aliases, checks spelling
or generates forms. Keep the original file for byte-level evidence.

Each callback carries one physical line, including layout. `raw()` preserves
spelling and whitespace without LF or CRLF. Final EOF also ends a nonempty
line. Bare CR is invalid. Both roles require strict UTF-8. Pass
`TextFormatOptions` to change the 8388608-byte line budget (excluding terminators)
or set `stripInitialBom` to remove one uncharged marker per payload. By default
an initial marker is invalid. A second marker is always invalid. Ignore
`maxFields`. Streams remain caller-owned, including flushing and closing.
`RecordFormatException` reports `formatId`, one-based `recordNumber` per read
or writer session and `reason` only. Expect `SYNTAX` for invalid input structure,
`UNREPRESENTABLE` for incompatible output, `LIMIT` for excess bytes and
`ENCODING` for malformed UTF-8 or Java UTF-16.

* A dictionary starts with an approximate count of ASCII digits in the range
  0 through 9223372036854775807. Leading zeros survive. Later digits are words.
  Empty lines and lines of only spaces or tabs are blanks. Homonyms, leading
  hashes and phrases like `бял дом` survive. The first tab or spaces introducing
  two ASCII letters and a colon start morphology. Remove the separating spaces
  and tabs, retaining the nonempty tail, including repeated tags and slashes.
  Use a tab for numeric aliases. A phrase containing ` st:` is ambiguous and
  parses as annotation. Inspect `raw()` if that matters.
* In the remaining prefix, a leading slash is literal. The first unescaped slash
  after the first character starts nonempty flags without horizontal whitespace.
  Decode only `\/` in the word. Thus `а\/б/12` gives word `а/б` and flags `12`.
  Missing flags and morphology are null. `HunspellDicRecord.entry(word, flags,
  morphology)` escapes slashes and checks that all three fields round-trip.
* Affix lines use spaces and tabs. A first nonblank `#` starts a comment.
  Other directives retain their case-sensitive name and argument tail after
  separators, including inline hashes. Absent arguments are null. `SET` requires
  a first argument of UTF-8 (case insensitive). `FLAG`, `AF`, `AM` and extensions
  remain ordinary directives.
* `PFX` and `SFX` headers require a flag, Y or N, and a count in the same range
  as the dictionary estimate. A trailing hash comment is allowed. Exactly that
  many rules must follow, skipping blanks and comments. Each repeats the
  direction and flag, then gives strip and add tokens, optionally a condition
  and then morphology. In `SFX A 0 и/B [^а] is:pl`, both `0` and `и/B` stay
  literal. No condition is evaluated. Truncation fails at the next expected line.

Each writer checks raw text, fields and ordering before emitting the line and LF.
Supply one count per dictionary session, even for an empty dictionary. Use separate
sessions for separate dictionaries. Finish checks completeness. Closing alone adds
nothing. Earlier output may survive a failure.


### CoNLL-U sentences

`ConlluFormats.CONLLU` maps each sentence to a `ConlluSentence`. Its immutable
`comments()` retains each leading `#`, repeated lines and tabs. Only lines
starting with `#` before the first row are comments. The ordered `rows()`
contains `ConlluRow` values with ten literal nonempty tab-separated strings
in ID, FORM, LEMMA, UPOS, XPOS, FEATS, HEAD, DEPREL, DEPS, MISC order.
Only FORM, LEMMA and MISC permit ASCII spaces. No quoting, escaping,
normalization or interpretation of underscores or annotation lists occurs.

The codecs check a structural subset of [UD v2](https://universaldependencies.org/format.html).
Use `row.kind()` to distinguish these cases. IDs use canonical ASCII decimal
components without leading zeros. Construction checks ID spelling and overflow.

- `WORD` IDs start at 1 and increase by one. Every sentence requires a word.
  HEAD may be `_`, `0` or any word ID in the sentence, including a later word.
- `MULTIWORD_TOKEN` ranges immediately precede their first word, cover at
  least two existing words and cannot overlap. Only ID, FORM, MISC and
  optional FEATS `Typo=Yes` may differ from `_`.
- `EMPTY_NODE` suffixes start at 1 and increase by one at each anchor.
  Nodes follow their word or use anchor 0 before the first word. HEAD and
  DEPREL must be `_` and DEPS must be specified.

For example, `0.1, 1-2, 1, 1.1, 2, 3` is valid. Inserting a node between
`1-2` and `1` fails. Preserve `1.10` after `1.9` as a string.
Partial annotation is allowed. No tree, vocabulary, feature order or required
metadata checks run. [CoNLL-U Plus](https://universaldependencies.org/ext-format.html)
declarations such as `# global.columns =` fail even with ten columns.

Use `ConlluFormats.registry()` alone or pass `TextFormatOptions`.
Readers accept strict UTF-8 with LF or CRLF and allow EOF after the final
row. Empty lines separate sentences. Extra empty lines are ignored.
A bare CR, whitespace-only row, comment-only sentence or initial BOM fails.
Enable `stripInitialBom` to discard one marker at the start of each payload.
Writers emit UTF-8 without a BOM and finish each sentence with two LFs.

Each sentence allows 65536 nonempty lines including comments and up to
`maxRecordBytes` (default 8388608). Count tabs and actual internal line
endings, excluding a stripped marker, last row terminator and separators.
`maxFields` and JSON options have no effect. `RecordFormatException`
reports the one-based sentence per input or output session with `SYNTAX`
for bad input structure, `UNREPRESENTABLE` for invalid output structure,
`ENCODING` for invalid Unicode or `LIMIT` for exhausted budgets.
Validation precedes delivery or emission. A stream failure can leave partial
output. Callers own closing and flushing.

### Text, CSV and TSV

Use `TextFormats.registry()` for just these three typed keys.
The handlers preserve duplicates, whitespace and Unicode spelling, including
combining stress marks. They apply strict UTF-8. Invalid bytes and unpaired
surrogates fail. Readers accept LF, CRLF, bare CR and an unterminated last
record. Empty input yields no records. Each blank line gives one empty string
or a row with one empty field. Writers append LF to every record.

| Key | Java value | Rules |
| --- | --- | --- |
| `TEXT` | `String` | Literal line. Writers reject CR and LF in a value. |
| `TSV` | `DelimitedRow` | Tabs separate fields. Quotes and backslashes are literal. Writers reject tab, CR and LF in a field. |
| `CSV` | `DelimitedRow` | Commas separate fields. Writers quote exactly fields containing comma, double quote, CR or LF and double embedded quotes. |

CSV quoting can start only at the beginning of a field. Inside quotes, commas
and original line endings are data and two double quotes represent one.
Only a comma, a record boundary or EOF may follow a closing quote.
`DelimitedRow.fields()` is an immutable list of one or more non-null strings.
Empty fields, comments, header-like rows and different row widths are preserved.

Readers retain an initial U+FEFF by default. Writers never add one. To strip
exactly one marker at the beginning of each payload, including before a quoted
CSV field, use `TextFormats.registry(new TextFormatOptions(true, 8388608, 65536))`.
Those numbers are the default limits for UTF-8 bytes per logical record and
fields per row. Set either to a different positive integer as needed. Both
directions count delimiters, quoting and embedded newlines. The terminator
and a stripped marker are excluded. Container budgets apply separately.

`RecordFormatException` gives the format ID, one-based logical record number
and reason without including values. A multiline CSV record counts once.
Each payload starts at record 1. Keep the location in the visitor for diagnostics.

### Named client reading a TSV archive

Use the module descriptor below and save this class as `example/Table.java`.
The reader runs once per matching member. Keep the location with each row.

```java
package example;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ResourceFormat;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import eu.ideya.lingua.bg.interchange.TextFormats;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class Table {
	public static void main(String[] args) throws IOException {
		var registry = TextFormats.registry();
		for(var key : List.of(TextFormats.CSV, TextFormats.TEXT, TextFormats.TSV)) {
			registry.reader(key).orElseThrow();
			registry.writer(key).orElseThrow();
		}
		if(registry.reader(new ResourceFormat<>("tsv", String.class)).isPresent()) {
			throw new AssertionError();
		}
		var reader = registry.reader(TextFormats.TSV).orElseThrow();
		var source = new ResourceSource(Path.of(args[0]));
		var options = new ContainerOptions(
			ContainerOptions.Mode.AUTO, 8, 100000, 8L << 30, List.of("words.tsv")
		);
		source.visit(options, (where, payload) -> reader.read(payload, row -> {
			var member = where.steps().getLast();
			System.out.println(member.name() + " " + row.fields());
		}));
	}
}
```

```sh
printf 'книга\t001' > example/words.tsv
jar --create --no-manifest --file example/data.zip -C example words.tsv
javac --module-path "$path" -d example/out example/*.java
java --module-path "$path:example/out" -m example/example.Table example/data.zip
```

Expect `words.tsv [книга, 001]`. To write rows to a caller-owned output stream,
use `registry.writer(TextFormats.TSV).orElseThrow().write(rows, output)`.

## Stream records between formats

Resolve `streamingWriter(key)` before consuming input. Both `TextFormats` factories
support sessions for all three formats. A custom two-argument writer lambda
still works through `writer(key)` with an iterable. If streaming lookup is empty,
use that path when you have an iterable or register a `StreamingResourceWriter<T>`
through `registerWriter` for a push source. Reopening per record would reset
numbering and repeat any format trailer.

Save this as `example/Transfer.java` with the module descriptor below. The first
transfer converts TSV directly to CSV. The second runs one session across every
payload in a ZIP of TSV files. It expands each row and skips empty fields.

```java
package example;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.DelimitedRow;
import eu.ideya.lingua.bg.interchange.RecordPipeline;
import eu.ideya.lingua.bg.interchange.RecordProducer;
import eu.ideya.lingua.bg.interchange.RecordTransform;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import eu.ideya.lingua.bg.interchange.TextFormats;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Transfer {
	public static void main(String[] args) throws IOException {
		var formats = TextFormats.registry();
		var reader = formats.reader(TextFormats.TSV).orElseThrow();
		var csv = formats.streamingWriter(TextFormats.CSV).orElseThrow();
		try(var input = Files.newInputStream(Path.of(args[0]))) {
			RecordPipeline.run(emit -> reader.read(input, emit), csv, System.out);
		}

		var source = new ResourceSource(Path.of(args[1]));
		RecordProducer<DelimitedRow> rows = emit -> source.visit(
			ContainerOptions.DEFAULT, (where, bytes) -> reader.read(bytes, emit)
		);
		RecordTransform<DelimitedRow, String> fields = (row, emit) -> {
			for(String field : row.fields()) emit.accept(field);
		};
		RecordTransform<String, String> nonempty = (value, emit) -> {
			if(!value.isEmpty()) emit.accept(value);
		};
		var text = formats.streamingWriter(TextFormats.TEXT).orElseThrow();
		RecordPipeline.run(rows, fields.andThen(nonempty), text, System.out);
		System.out.flush();
	}
}
```

```sh
printf 'книга\tа,б\nкнига\t\n' > example/input.tsv
printf 'и\t\tѝ' > example/first.tsv
printf 'кни́га\tкни́га\n' > example/second.tsv
jar --create --no-manifest --file example/rows.zip -C example first.tsv -C example second.tsv
javac --module-path "$path" -d example/out example/*.java
java --module-path "$path:example/out" -m example/example.Transfer example/input.tsv example/rows.zip
```

Expected output

```text
книга,"а,б"
книга,
и
ѝ
кни́га
кни́га
```

Each emission reaches the destination before returning. Use callbacks only on
the calling thread during their invocation, propagate failures immediately and
never keep a borrowed payload stream. Input numbering restarts per payload.
Output numbering counts emitted records across the session, including each
expansion and excluding skipped values.

The pipeline finishes only after the whole producer succeeds, including checks
on unselected members. Direct session users should call `finish()` on success
inside try-with-resources. Closing alone releases resources without completing
the encoding. The caller owns final flushing and closing of the streams. An
error can leave partial output, so treat results as incomplete until success.

## Register a format in a Java application

Save the following files under `example/`. This client defines its own record and
uses a single byte per record. Its registry is local to the application.
`ResourceRegistry.builder()` still starts empty. Copy individual handlers from
`BuiltInFormats.registry()` to combine built-ins with custom registrations.

`example/module-info.java`

```java
module example {
	requires eu.ideya.lingua.bg.interchange;
}
```

`example/Example.java`

```java
package example;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ResourceFormat;
import eu.ideya.lingua.bg.interchange.ResourceRegistry;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class Example {
	record Symbol(byte code) {}

	public static void main(String[] args) throws IOException {
		var format = new ResourceFormat<>("symbols", Symbol.class);
		var registry = ResourceRegistry.builder()
			.registerReader(format, (input, sink) -> {
				for(int b; (b = input.read()) != -1;) {
					sink.accept(new Symbol((byte) b));
				}
			})
			.registerWriter(format, (symbols, output) -> {
				for(Symbol symbol : symbols) output.write(symbol.code());
			})
			.build();

		var bytes = new ByteArrayOutputStream();
		var symbols = List.of(new Symbol((byte) 42));
		registry.writer(format).orElseThrow().write(symbols, bytes);
		var input = new ByteArrayInputStream(bytes.toByteArray());
		registry.reader(format).orElseThrow().read(input, System.out::println);
		if(args.length == 1) {
			var source = new ResourceSource(Path.of(args[0]));
			var reader = registry.reader(format).orElseThrow();
			source.visit(ContainerOptions.DEFAULT, (where, payload) ->
				reader.read(payload, System.out::println));
		}
	}
}
```

```sh
javac --module-path "$path" -d example/out example/*.java
java --module-path "$path:example/out" -m example/example.Example
```

Pass an optional file path after `example/example.Example` to feed each payload to the same reader. The visitor borrows the stream for one synchronous call. It may keep the location. The source drains remaining bytes on success and closes its resources even when the reader fails.

Expect `Symbol[code=42]`. Identifiers match `[a-z][a-z0-9-]*`. Each identifier
has one exact record class and at most one handler per direction. The builder
rejects conflicts with `IllegalArgumentException`. Lookups return an empty
`Optional` for a missing direction, unknown ID or different class.
`formats()` lists immutable descriptors in identifier order.

Keep the builder on one thread. Snapshots permit concurrent lookup. Handlers
need no concurrent-use support. They process records sequentially on the
calling thread, preserving order and duplicates. Writers consume the iterable
once and finish their encoding buffers. Readers deliver records incrementally.
Handlers retain no streams or callbacks and propagate the first failure
immediately. Partial results may remain. The caller owns final flushing and
closing even after failure.

## Discover packaged formats

Use the `path` variable from the build example. On the classpath, run

```sh
main=eu.ideya.lingua.bg.interchange.LinguaBGInterchange
java -cp "$path" "$main" --help
java -cp "$path" "$main" formats
```

On the module path, run

```sh
module=eu.ideya.lingua.bg.interchange
java --module-path "$path" -m "$module/$module.LinguaBGInterchange" --help
java --module-path "$path" -m "$module/$module.LinguaBGInterchange" formats
```

Both commands exit with status 0 and leave standard error empty. `--help`
prints usage. `formats` lists one identifier per line in sorted order followed
by a space and `read`, `write` or `read,write`. **Breaking change** for scripts
that expected nine lines or the old help text. Discovery now prints twelve lines.

```text
conllu read,write
csv read,write
hunspell-aff read,write
hunspell-dic read,write
json read,write
jsonl read,write
nq read,write
nt read,write
text read,write
tsv read,write
ttl read,write
xml read,write
```

The CLI supports discovery, inspection, inventory and [profile extraction](#extract-command).
Invalid usage exits with status 2 and a diagnostic on standard error. Scripts
comparing help or usage verbatim must account for the new formats.

## Local containers

Automatic recognition ignores suffixes. It probes up to 1024 bytes for GZip
(`1f 8b`), BZip2 (`BZh`), XZ (`fd 37 7a 58 5a 00`), ZIP local or empty
archive headers, a checksummed 512-byte TAR header or two zero blocks
(empty TAR). Short unmatched prefixes count as plain. Use `--outer plain`
for binary data that looks like a container, including zero-filled files.
Other forced modes require a matching outer signature. Inner layers always
use automatic detection. Inspection follows compression only to the first
archive or plain payload and can succeed before a full visit fails.

Full traversal decodes concatenated GZip, BZip2 and XZ streams as one
payload. XZ decoding allows 64 MiB per decoder. BZip2 uses blocks up to
900 kB. GZip uses a fixed DEFLATE window and limits consecutive single-byte
metadata reads (including file names and comments) to 1 MiB. Integrity
checks detect corruption where the format provides them. They do not
authenticate the input.

TAR supports regular files and directories, including UTF-8 USTAR names,
GNU long names and PAX paths (up to 1 MiB per extension). Links, sparse
and special entries fail. Both archive readers reject empty, absolute,
drive-qualified, backslash, control-character and parent-component names.
No member is ever extracted to disk.

ZIP traversal uses local header order and checks central records, raw
UTF-8 names, sizes and CRCs. Use single-disk ZIPs with stored or deflated
entries. The directory is limited to 64 MiB and one million entries.
Root ZIPs use the local file directly. ZIPs inside other layers share a
separate 64 MiB ceiling on simultaneously buffered encoded ZIP bytes.
Each buffer is released before the next sibling.

Select one exact, case-sensitive name per archive from outside in. Slashes
are literal. Compression adds no name. Duplicate matches retain their
one-based positions in each parent, counting directories and excluding TAR
extension headers. An empty selector visits every leaf. A nonempty selector
with no match fails. Filtering only controls delivery. All entries are checked
and unread bytes are drained, so a later problem can invalidate a listing.

Defaults allow 8 active layers (maximum 64), 100000 cumulative archive entries
and 8589934592 expanded bytes. Entry and byte limits accept positive signed
64-bit integers. Each regular member and each compressor output counts once,
including skipped data. A ZIP member holding 30 bytes of GZip that expand to
12 bytes uses two layers, one entry and 42 bytes. A plain root counts once.

### Inspect and list

With the variables above and the `xz` utility, run the same sample both ways.

```sh
sample=lingua-bg-interchange/target/sample.xz
printf '*' | xz -c > "$sample"
java -cp "$path" "$main" inspect --input "$sample"
java -cp "$path" "$main" list --input "$sample"
java --module-path "$path" -m "$module/$main" inspect --input "$sample"
java --module-path "$path" -m "$module/$main" list --input "$sample"
```

Each prints `xz` and exits 0. Replace the sample path with a local file
and add `--outer MODE`, `--max-depth N`, `--max-entries N` or `--max-bytes N`
as needed. Only `list` accepts `--member NAME`. For example, use
`list --input data.zip --member more.tar --member b` to select `b` inside
`more.tar`. If these are entries 3 and 1, the UTF-8 output is
`zip+tar\t3\tmore.tar\t1\tb\n`, where `\t` denotes a tab and `\n` an LF.
Empty archives yield no inventory lines. Check the exit status before
using the output. Processing errors exit 1 with a diagnostic on standard
error and may leave previously emitted lines on standard output.

## JSON and JSON Lines

Both formats use immutable `JsonValue` records for objects (`ObjectValue.members()`
in insertion order), arrays (`ArrayValue.elements()` including duplicates),
strings, booleans and numbers. `NullValue.INSTANCE` differs from an absent key.
`NumberValue.token()` preserves spelling, including negative zero and exponents,
up to 512 ASCII characters. Constructors reject Java nulls, invalid number
tokens and unpaired surrogates. No case folding or Unicode normalization occurs.

Use strict UTF-8 without a leading marker. U+FEFF inside strings is data.
Malformed encoding and unpaired surrogates raise `ENCODING`. Invalid JSON
(including comments, invalid escapes and duplicate decoded names) raises
`SYNTAX`. Exceeding a byte, depth or number limit raises `LIMIT`.
Output uses compact UTF-8 and may change escape spelling.

| Key and mode | Input record | Empty sequence |
| --- | --- | --- |
| `JsonFormats.JSON`, default `DOCUMENT` | One root including scalars or a whole array, validated through EOF | Invalid |
| `JsonFormats.JSON`, `ARRAY_ELEMENTS` | Each direct element of a required top-level array, delivered at comma or closing bracket | `[]` |
| `JsonFormats.JSONL`, either mode | One value per LF or CRLF line, final terminator optional | Empty stream |

Blank lines, bare CR separators and multiple roots per line fail. Input errors
identify the document (1), physical line or element, starting over per payload.
Errors after a complete array use the next expected element position.

`JsonFormatOptions.DEFAULT` allows 8,388,608 bytes and 128 nested arrays or
objects per record. Set a positive byte limit and depth from 1 to 256.
Scalars have depth zero. Count syntax, escapes and surrounding whitespace.
Exclude line endings in JSON Lines and the outer array, commas between records
and whitespace outside that array in element mode. Whitespace between a
separator and a value counts. On output the limits apply after escaping.

Iterable and streaming writers validate each record before writing its
separator or bytes. Document sessions hold one value until finish and add no
newline. Empty finish or a second acceptance raises `UNREPRESENTABLE` at
position 1 or 2 with no output. Array sessions write `[` with the first
record, then comma and value for each later record. Finish writes `]` or the
entire empty array. JSON Lines writes a value and LF on each acceptance.
Closing alone never completes output. Only successful return of the entire
pipeline signals completion. On failure discard partial output. Callers own
final flushing and closing.

### Combine gzipped JSON Lines members into one array

Use the [example module descriptor](#register-a-format-in-a-java-application)
and save this as `example/Combine.java`. Every selected member contains JSON
Lines. A single output session spans the visit. For large inputs, each line
must fit the limits, while the combined array can exceed them.

```java
package example;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.JsonFormatOptions;
import eu.ideya.lingua.bg.interchange.JsonFormats;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.RecordPipeline;
import eu.ideya.lingua.bg.interchange.RecordProducer;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.IOException;
import java.nio.file.Path;

public class Combine {
	public static void main(String[] args) throws IOException {
		var options = new JsonFormatOptions(JsonFormatOptions.Mode.ARRAY_ELEMENTS, 8 << 20, 128);
		var formats = JsonFormats.registry(options);
		var lines = formats.reader(JsonFormats.JSONL).orElseThrow();
		var array = formats.streamingWriter(JsonFormats.JSON).orElseThrow();
		var source = new ResourceSource(Path.of(args[0]));
		RecordProducer<JsonValue> records = emit -> source.visit(
			ContainerOptions.DEFAULT, (where, bytes) -> lines.read(bytes, emit)
		);
		RecordPipeline.run(records, array, System.out);
		System.out.flush();
	}
}
```

```sh
printf '"и"\n"ѝ"' | gzip -c > example/a.gz
printf '"и"\n' | gzip -c > example/b.gz
jar --create --no-manifest --file example/data-json.zip -C example a.gz -C example b.gz
javac --module-path "$path" -d example/out example/*.java
java --module-path "$path:example/out" -m example/example.Combine example/data-json.zip
```

Expect `["и","ѝ","и"]` with no trailing newline.

## Extraction provenance

Use [the Java example](DEVELOPER_GUIDE.md#trace-an-extraction) to run one
built-in reader and one streaming writer with independent options. The
transform must emit synchronously, propagate errors and never retain its
callback. Keep the regular file stable throughout. Use fresh, independent
destinations. The runner rejects identical stream arguments before I/O,
but cannot detect aliases through wrappers or a destination over the source.

### Version 1 report

Each UTF-8 JSON Lines object ends in LF and requires integer `schemaVersion`
1, a fresh UUID string `runId` shared by the attempt, consecutive integer
`seq` starting at 1 and string `event`. All fields listed below are required.
Unknown nullable fields use explicit JSON null. Times are ISO-8601 UTC
instants. Counts are nonnegative longs and positions start at one.

| Event in order | Additional fields |
| --- | --- |
| `start` once | `startedAt`, `mode` (default SUMMARY or explicit RECORDS), `declared`, `runtime`, `settings`, `configSha256` |
| `source` once after fingerprinting | `inputBytes`, `inputSha256`. Failure before fingerprinting completes omits this event. |
| `payload` per selected visit in RECORDS | `payload` counts visits including empty ones. Ordered `steps` is empty for plain input. Each step has lowercase `layer` and archive entry `position` (null for compressors). |
| `record` per completed input following its payload in RECORDS | `payload`, local logical `input`, session-wide `firstOutput` (null for a filter), `outputCount` |
| `success` last | `endedAt`, `totals`, `outputBytes`, `outputSha256` after writer finish and cleanup |
| `failure` instead of success | `endedAt`, `totals`, `stage`, `reason`, `position`. Partial data has no final identity. |

In `declared`, supply `resourceId` and `transformId`. Optional fields are
`release`, `sourceRef`, `rightsRef`, `transformRevision`, `transformSettingsSha256`
and `softwareRevision`. Use opaque labels matching
`[A-Za-z0-9][A-Za-z0-9._-]{0,127}` except for the digest. All digests are
64 lowercase hexadecimal SHA-256 digits. Observed `runtime` holds
`javaVersion` and nullable `interchangeVersion` from build metadata.

Reconcile `totals` using selected `payloads`, callbacks entered (`decoded`),
normal transform returns (`completed`), completed zero-output inputs
(`filtered`) and successful writer acceptances (`accepted`). At success
decoded equals completed. In RECORDS, check contiguous payload and input
numbers (inputs restart per payload), one record per completion, one zero
range per filter and contiguous positive ranges covering all acceptances.
A buffered JSON document can be accepted before any bytes appear.

Failure stages are SOURCE, TRAVERSAL, READ, TRANSFORM, WRITE, FINISH and
CLEANUP. Reasons are SOURCE_CHANGED, IO, RUNTIME or a codec reason
(ENCODING, SYNTAX, UNREPRESENTABLE, LIMIT). SUMMARY uses null `position`.
RECORDS supplies nullable `payload`, `input`, `attemptedOutput`, `firstOutput`
and `outputCount` inside it. Add an interrupted input's partial range to
the completed ranges. A rejected input before callback entry contributes
nothing to decoded or filtered. Unread records have no implied count.

Reject malformed or truncated lines, mixed IDs, gaps, inconsistent counts,
missing or repeated terminals and anything after a terminal. Require success,
a normal call return and successful storage of both streams before use.
Report errors stop processing without retry. A write can throw after making
bytes visible. The caller must flush and close both destinations and discard
the pair if either fails. Stage both privately since publication is not atomic.

### Reproducing fingerprints

The extra sequential input pass covers the entire original file, including
compression, archive metadata and skipped members, outside the traversal
budget. Size, modification time and available file key are checked before
and after hashing and at traversal completion. These checks can miss changes.
Output covers just the data bytes submitted, including escaping, terminators
and final framing, before caller wrappers. For example, copying `ѝ` followed
by LF as text yields 3 bytes on each side with SHA-256
`a3eab9c44999e0f4ba1975eab95a998359373b0fc4737e556170b9e6c0df92dc`.

Hash the compact UTF-8 JSON encoding of `settings` without LF, using the
built-in JSON writer's escaping, uppercase enum names, JSON booleans and
decimal integers. Preserve this order and omit inapplicable options.

1. `container` has `outer`, `maxDepth`, `maxEntries`, `maxBytes`, `selectorSha256`.
   Hash the compact ordered JSON array of exact selectors the same way.
   Select-all uses `[]`.
2. `reader` then `writer` each have `format`, `encoding` (UTF-8), `maxRecordBytes`.
   For CSV and TSV append `maxFields`. For Hunspell, CoNLL-U, text, CSV and TSV readers append
   `stripInitialBom`. For JSON and JSON Lines append `maxDepth`, then for
   JSON alone append `mode`. XML appends `maxDepth`, then `recordPathSha256`
   for input or `wrapperSha256` for output. Use null in document mode.
   Otherwise hash the compact JSON array of expanded path names or the
   single wrapper name as a JSON string without LF. Pass independent XML
   input and output options after the report stream in `Extraction.run`.
   Only selected records count as decoded. Positions restart per payload.
   Wrapper bytes affect output identity and never count as accepted records.
   RDF adds only `baseIriSha256` for Turtle readers, null if absent.
   Hash the compact UTF-8 JSON string for the supplied base without LF.
   Source directives affect the input fingerprint. They leave settings unchanged.
   Pass `new ExtractionOptions(xmlReader, xmlWriter, rdfReader, rdfWriter)`
   after the report stream for independent XML and RDF settings.
3. `transform` has `id`, nullable `revision` and nullable `settingsSha256`
   from the declarations.

Keep the private selectors, code and transform settings separately for replay.
The configuration digest excludes source, time, run ID, software and report
detail. Declarations do not verify code or grant rights. Reports omit paths,
names, values and exception text, but hashes can identify known inputs,
labels can disclose information and RECORDS reveals order and membership.
Restrict report access and enable RECORDS only when allowed.

## Resource profiles

Save this example as `words.json`. It selects a TSV member from `words.zip`.

```json
{
  "schemaVersion": 1,
  "id": "demo-bg",
  "version": "1",
  "resource": {"id": "demo", "release": "v1"},
  "container": {"members": ["data/words.tsv"]},
  "input": {"format": "tsv", "header": true},
  "fields": [
    {"target": "form", "column": "word"},
    {"target": "tag", "column": "pos"}
  ]
}
```

`ResourceProfile.load` borrows one strict UTF-8 JSON document without BOM.
The maximum is 1 MiB including whitespace and 32 container levels. Keys are
case-sensitive. Duplicate decoded keys, unknown properties, nulls and misplaced
options fail validation. Only `container` may be omitted at the root.
`schemaVersion` must be integer 1. Profile `id` and `version`, `resource.id`
and optional resource `release`, `sourceRef` and `rightsRef` are report labels
matching `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`. Use opaque public references.
Callers supply paths, software revision and trace permissions separately.

All limits are positive decimal integer tokens up to the defaults below.
No exponents or fractions are allowed for integers.

| Section | Required | Optional settings and defaults |
| --- | --- | --- |
| `container` | none | `outer` defaults to `AUTO` or use `PLAIN`, `GZIP`, `BZIP2`, `XZ`, `ZIP`, `TAR`. `members` is an array of nonempty exact names outermost first, default `[]` for all. `maxDepth` 8, `maxEntries` 100000, `maxBytes` 8589934592 include skipped entries under [container rules](#local-containers). |
| `input` | `format` | All twelve formats accept `maxRecordBytes` 8388608. |
| `hunspell-aff`, `hunspell-dic`, `conllu`, `text`, `csv`, `tsv` | | `stripInitialBom` false |
| `csv`, `tsv` | | `header` false, `maxFields` 65536 |
| `ttl`, `nt`, `nq` | | Only `ttl` accepts `baseIri`, an optional absolute string. See [RDF profiles](#rdf-profiles). |
| `xml` | | `maxDepth` 64 and optional absolute `recordPath`. See [XML profiles](#xml-profiles). |
| `json`, `jsonl` | | `maxDepth` 128. Only `json` accepts `mode`, either `DOCUMENT` (default) or `ARRAY_ELEMENTS`. |

`fields` is a nonempty array. Each object needs a unique nonblank string
`target` and exactly one selector. Use `"line":true` for text, `index` from 1
through the effective `maxFields` for positional rows, or a nonempty `column`
name when `header` is true. Hunspell, CoNLL-U, RDF, JSON and JSON Lines require `path`, an array of
literal object keys and zero-based integer array indices through 2147483647.

### Mapping and headers

Each selected payload starts a new reader. With headers, the first logical
row must contain unique nonempty names, including unused columns. Names match
exactly. Resolve columns afresh even for repeated member names. A header alone
is valid and counts as a filtered input. An empty payload fails when a header
is required. Ignore extra cells. Missing selected cells fail before emission.

`path: []` selects the whole JSON record. For example, `["forms",0,"0"]`
selects key `0` on the first element of `forms`. Missing keys, incompatible
types and out-of-range indices fail. Explicit nulls and number spellings survive.
See [JSON framing](#json-and-json-lines) for document and element boundaries.

Selections may repeat under different targets. Each data record yields one
compact UTF-8 object in field order followed by LF. Text and row values stay
strings without trimming or normalization. The default JSON Lines writer
limits (8 MiB and 128 levels) include the enclosing object. With member contents
`pos\tword\nN\tезик\n` (tab and LF escapes), expect exactly one line.

```json
{"form":"език","tag":"N"}
```

### Extract command

`extract --profile PROFILE --input INPUT --output DATA --report REPORT [--records]`
accepts each option once in any order. With the [profile above](#resource-profiles)
saved as `words.json`, use a fresh working directory and an absolute runtime
`path` from the build example.

```sh
mkdir data
printf 'pos\tword\nN\tезик\n' > data/words.tsv
jar --create --no-manifest --file words.zip data/words.tsv
java -cp "$path" eu.ideya.lingua.bg.interchange.LinguaBGInterchange \
  extract --profile words.json --input words.zip --output words.jsonl --report run.jsonl
```

Use stable, distinct local regular files for profile and input. Both destinations
must be fresh, distinct names in existing, trusted directories. The command
creates a private staging file beside the requested data and opens the report
exclusively. After both close successfully it publishes data by hard link
without replacement. Filesystems without this support fail closed.

- Exit 0 is quiet. Expect both files, the single data line above and a
  [version 1 report](#version-1-report) with one payload, two decoded and
  completed inputs, one filtered and one accepted.
- Exit 2 indicates invalid arguments, aliases or profile content. No results
  are created. Exit 1 indicates an operational failure such as inaccessible
  input, occupied destinations, failed extraction, closure or publication.
  Diagnostics omit input details.
- Require exit 0 and both files. The pair is not atomic. A retained report
  can describe a successful run followed by a storage failure. On interruption,
  inspect the report and any `.extract-*.tmp` files privately, remove only
  staging files known to belong to the stopped run and retry with fresh names.

Summary reports omit selectors, targets and records. Restrict access even to
summaries because labels and fingerprints can identify sources. Only pass
`--records` when retention of positions and output ranges is permitted.
Keep the reviewed profile for replay. Its id and version declare the transform.
`transformSettingsSha256` hashes compact built-in UTF-8 JSON without LF, in
key order `schemaVersion`, effective `header` (default false), `fields`.
Each ordered field encodes `target` then its selector. Traversal and codecs
enter the separate configuration digest. Resource labels and software revision
are independent of both digests. The CLI leaves software revision null.

### CoNLL-U profiles

Use `"format":"conllu"` with optional `maxRecordBytes` and `stripInitialBom`
under the [sentence rules](#conll-u-sentences). Each sentence yields one
JSON Lines object. The source for `path` has `comments` (an array of strings,
empty if absent) then `rows` (an array of objects with the ten uppercase
keys in column order and string values). Row indices include every kind.
`["rows",0,"LEMMA"]` selects the first row's literal lemma, possibly `_`.
Use `[]` for the whole sentence, including potentially sensitive comments.

With the absolute runtime path from the build example and fresh destinations,
run this [extract command](#extract-command). Add `--records` for positions.
Input numbering restarts per payload. Output numbering spans the run.

```sh
printf '# sent_id = demo-1\n1\tЧета\tчета\tVERB\t_\tPerson=1\t0\troot\t_\t_\n\n' > demo.conllu
cat > profile.json <<'JSON'
{
  "schemaVersion": 1,
  "id": "bg-sentences",
  "version": "1",
  "resource": {"id": "synthetic"},
  "input": {"format": "conllu"},
  "fields": [{"target": "sentence", "path": []}]
}
JSON
java -cp "$path" eu.ideya.lingua.bg.interchange.LinguaBGInterchange \
  extract --profile profile.json --input demo.conllu --output data.jsonl --report report.jsonl
```

Expect one payload, one decoded and completed sentence, zero filters and one
accepted output. The report omits sentence content. Data ends with LF.

```json
{"sentence":{"comments":["# sent_id = demo-1"],"rows":[{"ID":"1","FORM":"Чета","LEMMA":"чета","UPOS":"VERB","XPOS":"_","FEATS":"Person=1","HEAD":"0","DEPREL":"root","DEPS":"_","MISC":"_"}]}}
```

### Hunspell archive profiles

Choose one [Hunspell role](#hunspell-files) per run. Use exact member names
for mixed archives. An empty selection sends every leaf to the same reader.
For plain files omit `container` and supply the corresponding file as input.
Only `maxRecordBytes` and `stripInitialBom` are optional reader settings.
Use `path` with these ordered string fields, or `[]` for the whole view.

* Dictionary entries expose `raw`, `word`, `flags`, `morphology`.
* Affix records expose `raw`, `kind`, `directive`, `arguments`, `flag`,
  `crossProduct`, `count`, `strip`, `add`, `condition`, `morphology`.
  Kinds are `directive`, `class` and `rule`. Counts retain their digits.

Absent or inapplicable values are JSON null. Unknown keys fail during mapping.
Full projections repeat source text and may exceed the JSON Lines writer limit.
Dictionary counts, blanks and affix comments are filtered before mapping.
The separate report omits source text and filenames. Summary mode omits
individual positions. Add `--records` to disclose positions and output ranges,
including zero outputs for dictionary line 1 and affix line 2 below.
Matching archive digests identify the same bytes without establishing a pairing.

In a fresh directory with an absolute `path` from the build example, run

```sh
cat > bg.dic <<'DIC'
2
книга/A st:книга po:N
книга
DIC
cat > bg.aff <<'AFF'
SET UTF-8
# Synthetic example
SFX A Y 1
SFX A а и а is:pl
AFF
jar --create --no-manifest --file demo.zip bg.dic bg.aff
cat > entries.json <<'JSON'
{
  "schemaVersion": 1, "id": "bg-entries", "version": "1",
  "resource": {"id": "demo", "release": "v1"},
  "container": {"members": ["bg.dic"]},
  "input": {"format": "hunspell-dic"},
  "fields": [{"target": "entry", "path": []}]
}
JSON
cat > rules.json <<'JSON'
{
  "schemaVersion": 1, "id": "bg-rules", "version": "1",
  "resource": {"id": "demo", "release": "v1"},
  "container": {"members": ["bg.aff"]},
  "input": {"format": "hunspell-aff"},
  "fields": [{"target": "kind", "path": ["kind"]}, {"target": "source", "path": ["raw"]}]
}
JSON
main=eu.ideya.lingua.bg.interchange.LinguaBGInterchange
java -cp "$path" "$main" extract --profile entries.json --input demo.zip --output entries.jsonl --report entries-report.jsonl
java -cp "$path" "$main" extract --profile rules.json --input demo.zip --output rules.jsonl --report rules-report.jsonl
```

Expect three decoded and completed dictionary lines, one filtered and two
accepted. The two lines in `entries.jsonl` preserve both occurrences.

```jsonl
{"entry":{"raw":"книга/A st:книга po:N","word":"книга","flags":"A","morphology":"st:книга po:N"}}
{"entry":{"raw":"книга","word":"книга","flags":null,"morphology":null}}
```

Expect four decoded and completed affix lines, one filtered and three
accepted. The three lines in `rules.jsonl` retain the declared rule.

```jsonl
{"kind":"directive","source":"SET UTF-8"}
{"kind":"class","source":"SFX A Y 1"}
{"kind":"rule","source":"SFX A а и а is:pl"}
```

## XML

Use `XmlFormats.XML` for immutable `XmlElement` records. Each has an
`XmlName(namespaceUri, localName)`, a map of attribute names to strings and
ordered `XmlContent` children (elements or `XmlContent.Text`). Empty URI means
no namespace. Adjacent text merges, empty text disappears and duplicate
children stay in order.

The default writer holds exactly one root until finish. A second root or
finishing empty fails. With a Java wrapper name, accepted elements are
written immediately under that root. For example, two empty `e` elements
under `records` give `<records><e></e><e></e></records>`. Zero give
`<records></records>`. Only finish closes the wrapper. Closing a session
abandons pending bytes. Discard partial output on failure.

Serialization uses UTF-8, explicit end tags, no BOM, declaration, indentation
or final newline. Each start tag declares its own nonempty namespace URIs
in code point order as n1, n2, … except for the predefined xml prefix.
Attributes follow in expanded-name code point order, each preceded by a
space with double quotes and no spaces around equals. Escape &, < and >
as named references, CR as `&#xD;`, and attribute quotes, tabs and LF as
`&quot;`, `&#x9;` and `&#xA;`. For example, the standalone value
`<a>ѝ</a>` takes nine bytes. Invalid XML names, reserved bindings or
illegal characters fail with UNREPRESENTABLE, malformed UTF-16 with ENCODING.

Read one well-formed namespace-aware XML 1.0 document per payload, in strict
UTF-8 with at most one leading BOM and a compatible declaration. DTDs,
undeclared entities and external access are forbidden. Schema hints and
XInclude elements stay ordinary data. Comments, processing instructions,
prefix spelling, namespace declarations and CDATA boundaries disappear.
Keep parsed whitespace and character references as text. Detached elements
retain resolved names and their own attributes. Inherited language, base URI
and prefix bindings inside string values are lost. Preserve the source for replay.

`XmlFormats.registry()` waits for complete validation before delivering
the root. Pass `XmlFormatOptions(maxRecordBytes, maxDepth, recordPath, wrapper)`
to `registry` for custom settings. An empty Java path means document mode.
A nonempty path matches the root and exact successive direct children by
URI and local name, case sensitively. Each match is delivered at its closing
tag, even a root match. Zero matches succeed. A malformed tail still fails.
The path applies only on input and the wrapper only on output.

Each record may use 8388608 bytes by default, measured as the standalone
serialization above in both directions. Thus `<a>&#x45D;</a>` also costs nine.
Each record allows 65536 elements, attributes and text runs combined.
Depth starts at one, defaults to 64 and can reach 128 in Java. Include
skipped nodes and any wrapper in depth. Bound each tag (also after encoding),
comment, processing instruction, declaration, CDATA section and reference
to 1048576 bytes and each start tag to 1024 attributes including declarations.
Wrapper bytes are separate. Container budgets still apply across the visit.
A `RecordFormatException` identifies xml and the one-based attempted record
per payload or output session. Malformed input gives SYNTAX, invalid UTF-8
ENCODING and excess size or depth LIMIT. Caller streams stay open and unflushed.


### XML profiles

A version 1 XML input accepts only `format`, `maxDepth`, `maxRecordBytes` and
`recordPath`. Omit the path for one document or supply a nonempty array
no longer than the depth limit. Write names as an unprefixed local name
for no namespace or `{URI}local` with a nonempty URI. Split at the final
closing brace. Compare literally, including slashes inside URIs. Prefixes,
wildcards and XPath expressions are invalid.

Each target takes exactly one selector.

- `path` navigates the ordered object with `name`, `attributes` and `content`.
  Names use the same expanded spelling. Attribute keys follow code point
  order. Content holds text strings and child objects in order. Use string
  keys and zero-based array indices. Missing values fail mapping.
- `texts` walks relative direct-child names and returns every match’s
  descendant text in order, preserving whitespace, duplicates and empty
  strings. No matches give `[]`. An empty selector returns the current
  element’s text in a one-item array.

Let `demo.zip` contain `data/words.xml` with these contents.

```xml
<lex xmlns="urn:bg">
  <entry xml:id="e1">
    <form>к<b>ни</b>га</form>
    <form>книги</form>
  </entry>
  <entry xml:id="e2"><form>език</form></entry>
</lex>
```

Save this profile as `entries.json`.

```json
{
  "schemaVersion": 1, "id": "bg-xml", "version": "1",
  "resource": {"id": "demo"},
  "container": {"members": ["data/words.xml"]},
  "input": {"format": "xml", "recordPath": ["{urn:bg}lex", "{urn:bg}entry"]},
  "fields": [
    {"target": "id", "path": ["attributes", "{http://www.w3.org/XML/1998/namespace}id"]},
    {"target": "forms", "texts": ["{urn:bg}form"]}
  ]
}
```

With the classpath variables from [discovery](#discover-packaged-formats),
run in a fresh directory containing those files.

```sh
java -cp "$path" "$main" extract --profile entries.json --input demo.zip --output entries.jsonl --report report.jsonl --records
```

Expect two LF-terminated lines in `entries.jsonl`.

```jsonl
{"id":"e1","forms":["книга","книги"]}
{"id":"e2","forms":["език"]}
```

The separate report shows one payload, two decoded, two completed, zero
filtered and two accepted. Only record mode exposes positions. Selection
and field names contribute to hashes and stay out of reports. Keep the
profile private for replay. For plain input omit `container`.

For a document example save this as `document.json` and write exactly
`<w z="2" a="1">а<b/>б</w>` to `word.xml`.

```json
{"schemaVersion":1,"id":"xml","version":"1","resource":{"id":"demo"},
 "input":{"format":"xml"},"fields":[{"target":"node","path":[]}]}
```

```sh
java -cp "$path" "$main" extract --profile document.json --input word.xml --output word.jsonl --report summary.jsonl
```

Expect one acceptance in the summary and one line in `word.jsonl`.

```jsonl
{"node":{"name":"w","attributes":{"a":"1","z":"2"},"content":["а",{"name":"b","attributes":{},"content":[]},"б"]}}
```

The JSON Lines writer applies its own depth and byte limits after projection.
See [extract](#extract-command) for publication and failure rules.

## RDF statements

Use `RdfFormats.registry()` for RDF 1.1 alone. Supply `RdfFormatOptions`
to change the byte budget or give Turtle a starting base. All three keys
carry `RdfStatement(subject, predicate, object, graph)`. Use the three-argument
constructor for a default graph. The nested term types are immutable.

| Position | Accepted values |
| --- | --- |
| `subject` | `Iri` or `Blank` |
| `predicate` | `Iri` |
| `object` | `Iri`, `Blank` or `Literal` |
| `graph` | null for the default graph, otherwise `Iri` or `Blank` |

`Iri` stores the absolute spelling, without angle brackets. `Literal(value)`
uses `http://www.w3.org/2001/XMLSchema#string`. Supply a datatype IRI
and null language for a typed literal, or `Literal.LANG_STRING` and a
language tag for a language literal. Tags become lowercase. A typed lexical
value like `001` stays a string. The codec does no numeric conversion,
datatype inference from string content, semantic validation or normalization.

| Key | Reader | Writer |
| --- | --- | --- |
| `TTL` (`ttl`) | Turtle shorthand, collections and blank property lists expand in parser order. | Full triples in the N-Triples subset of Turtle. |
| `NT` (`nt`) | N-Triples, one triple per statement line. | Full triples. |
| `NQ` (`nq`) | N-Quads, one triple with an optional graph per statement line. | Include the fourth term for every named graph. |

Select the syntax explicitly. Only Turtle resolves relative references,
using `baseIri` or directives in effect at that position. Each new read
starts from the caller settings, independent of file and member names.
There is no network access, inferred base or vocabulary lookup. For both
line syntaxes the final line terminator is optional. Empty input, comments,
blank lines and declarations produce no statements. Preserve duplicates.
Reject undefined prefixes, unresolved relative references, graph blocks,
triple terms, version directives and directional literals.

For example, the following N-Quads document has two occurrences. The first
graph is null and the second is an IRI. Writing it to `nq` preserves both
lines. Writing to `nt` or `ttl` rejects the second before emitting its bytes.

```nquads
<https://example.org/bg/word/1> <https://example.org/vocab/label> "език"@bg .
<https://example.org/bg/word/1> <https://example.org/vocab/label> "език"@bg <https://example.org/release/1> .
```

`Blank(scope, local)` uses an opaque `Scope` per document shared across
graph positions. Source `_:x` gets local name `lx`. Anonymous nodes use
`a1`, `a2` and so on. A writer numbers scopes from 1 by first appearance
in subject, object and graph order. It writes `_:b1_lx` in the first
scope. Up to 100000 scopes may occur in a session. Compare blank nodes
up to consistent renaming when rereading. Keep original input to recover
prefixes, comments, label spelling and compact syntax.

Both writer APIs stage one statement at a time. Each acceptance writes
strict UTF-8 without a BOM, one space between terms, then a space, period
and LF. Enclose IRIs in angle brackets. Double-quote strings, escaping
quote, backslash, tab, LF and CR with `\"`, `\\`, `\t`, `\n` and `\r`.
Use `\u` with four uppercase hexadecimal digits for other control characters.
Append `@tag` or `^^<datatype>` as applicable. Omit the string datatype.
Finish and close add no bytes. Readers call back synchronously and writers
consume a single pass. Neither closes or flushes your streams.

`maxRecordBytes` defaults to 8388608. Count the expanded UTF-8 statement
without LF, using scope 1 on input and actual ordinals on output. Also
limit each raw N-Triples or N-Quads line excluding its terminator and each
Turtle token including comments to this size. Turtle permits 64 nested
collections or property lists, 4096 prefix declarations including repeats
and 8388608 cumulative UTF-8 bytes for prefix names and expanded namespace
IRIs. The resolved base has its own 8388608-byte ceiling.

`RecordFormatException` gives the format and one-based attempted statement
within the read or session. Reasons are `SYNTAX`, `ENCODING` for invalid
UTF-8, `LIMIT` and `UNREPRESENTABLE` for named graphs in triple output.
Caller failures propagate. Discard partial results even if earlier records
were delivered. See the [Java example](DEVELOPER_GUIDE.md#round-trip-rdf-statements).

### RDF profiles

Use `path` on each statement in order. The empty path selects the complete
object with `subject`, `predicate`, `object` and `graph`. Each present term
has `kind` (`iri`, `blank` or `literal`), string `value`, `language` and
`datatype` in that order. Inapplicable fields are null. Only literals have
datatypes. Selecting a null graph succeeds, descending through it fails.
Blank values use the selected visit number, including empty visits. Two
members with the same name can yield `b1_lx` and `b2_lx`. These identifiers
are local to this output.

Save this as `labels.json` in a fresh directory. Set `path` to the absolute
runtime path from the build example and `main` as in [discovery](#discover-packaged-formats).

```json
{
  "schemaVersion": 1, "id": "bg-statements", "version": "1",
  "resource": {"id": "demo"},
  "container": {"members": ["data/words.ttl"]},
  "input": {"format": "ttl", "baseIri": "https://example.org/bg/"},
  "fields": [
    {"target": "id", "path": ["subject", "value"]},
    {"target": "value", "path": ["object", "value"]},
    {"target": "lang", "path": ["object", "language"]},
    {"target": "graph", "path": ["graph"]}
  ]
}
```

```sh
mkdir data
cat >data/words.ttl <<'TTL'
@prefix ex: <https://example.org/vocab/> .
<word/1> ex:label "език"@bg, "език"@bg .
TTL
jar --create --no-manifest --file demo.zip data/words.ttl
java -cp "$path" "$main" extract --profile labels.json --input demo.zip \
  --output data.jsonl --report report.jsonl
```

Expect two LF-terminated lines. This profile projects every assertion
regardless of predicate. For a plain file remove `container` and use
`--input data/words.ttl` with fresh destinations.

```jsonl
{"id":"https://example.org/bg/word/1","value":"език","lang":"bg","graph":null}
{"id":"https://example.org/bg/word/1","value":"език","lang":"bg","graph":null}
```

The report counts one payload, two decoded and completed inputs, zero
filtered and two accepted. `--records` includes positions 1 and 2 even
though the statements share a source line. Reports omit terms and raw
bases. Keep fingerprints and data private. Projection can exceed the
independent JSON Lines writer limit. See [exit codes and publication](#extract-command)
and [configuration fingerprints](#reproducing-fingerprints).
