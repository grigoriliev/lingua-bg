# Audit developer guide

## Source declarations

Use the [version 1 schema](src/main/resources/source/manifest-v1.schema.json)
(Draft 2020-12, JAR entry `source/manifest-v1.schema.json`) for structural checks.
The [examples](src/main/resources/source/) are synthetic.

| File | Schema | Expected inspection |
| --- | --- | --- |
| reviewed.json | passes | Release 2.0, two parents, one uncertain, one notice, sharing allowed |
| restricted.json | passes | Release 1.0, unknown ancestry, lemma-only retention and comparison, no sharing |
| unresolved.json | passes | Inspectable, processing blocked with `REVIEW_REQUIRED` |
| invalid.json | fails | Repeated field, `INVALID_MANIFEST` |

`SourceManifest.load(InputStream)` borrows the stream even on failure. Catch
`SourceManifest.LoadException` and inspect `reason()`. Supply one strict UTF-8
object without BOM, duplicate keys, trailing data or unpaired surrogates.
The loader checks the integer spelling of schemaVersion, 1 MiB maximum,
32 nested containers maximum, direct self-links and operation field subsets
in addition to schema checks. A blank or missing review reference blocks use.

`SourceIdentity` includes the release, distribution, digest and selected
`SourceLayer`. The name and `SourceFamily` with its `SourceDerivation` links
describe context. Neither shared bytes nor common parents transfer rights.
Use `sharesFamily` to exclude unknown families. Rights and `UsagePolicy` are
immutable declarations. The researcher supplies the identity, mappings,
language labels and review. Declaration inspection does no acquisition, licence interpretation,
review authentication or verification of actual bytes.

Save as `Inspect.java` and run on JDK 25 with the Audit runtime path and
`reviewed.json` as the argument.

```java
import eu.ideya.lingua.bg.audit.SourceManifest;
import java.nio.file.Files;
import java.nio.file.Path;

class Inspect {
	public static void main(String[] args) throws Exception {
		try (var input = Files.newInputStream(Path.of(args[0]))) {
			var source = SourceManifest.load(input);
			System.out.println(source.identity().artifactSha256());
			System.out.println(source.rights().credit());
			System.out.println(source.rights().notices());
		}
	}
}
```

```text
aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
Synthetic example
[Keep this notice]
```

## Check a use

Call `ScopeValidator.check` with a `Request` for the exact identity, language,
operation-to-fields map (include inputs to derived values), evidence and
destination. Match tokens exactly. Declare persistent storage including scratch,
outgoing data and sharing in `Destination`. These add retention, export and
redistribution checks for every requested field. Sharing also requires export.
A saved export requires both retention and export. Supply channels for credit
and all notices on export and actually carry them through to the recipient.
Reading always requires process. Missing decisions block that operation.
Source tracing needs trace. Request `Evidence.RECORD_LINKS` for any record
link including surrogate links. It requires trace and all three evidence flags.

On success, `Authorization.operations()` maps fields to their authorized uses.
Keep the authorization with its manifest, review, version and exact request.
Check again for each new use, release, field or destination. Never combine grants.
Catch `ScopeViolation` and inspect `reason()` on refusal.

The following JDK 25 example collects a retained inventory for local comparison.
Save as `Inventory.java` and pass `restricted.json`. Use a lazy iterable whose
iterator opens only after preflight and whose candidates can supply language
without reading other fields. Callers own the input and its cleanup. No
record reporting, scratch storage or ordered output is available. The limit
counts distinct matching lemmas. A failed call returns no inventory.

```java
import eu.ideya.lingua.bg.audit.LemmaInventory;
import eu.ideya.lingua.bg.audit.ScopeViolation;
import eu.ideya.lingua.bg.audit.SourceManifest;
import eu.ideya.lingua.bg.audit.UsagePolicy.Evidence;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class Inventory {
	record Row(String language, String lemma) implements LemmaInventory.Candidate {}

	public static void main(String[] args) throws Exception {
		try (var input = Files.newInputStream(Path.of(args[0]))) {
			var m = SourceManifest.load(input);
			var rows = List.of(new Row("bg", "книга"), new Row("en", "book"), new Row("bg", "дом"));
			var result = LemmaInventory.collect(m, m.identity(), "bg", Evidence.NONE, 2, rows);
			System.out.println(result.lemmas());
			try {
				LemmaInventory.collect(m, m.identity(), "bg", Evidence.RECORD_LINKS, 2, rows);
			} catch (ScopeViolation e) {
				System.out.println(e.reason());
			}
		}
	}
}
```

```text
[дом, книга]
EVIDENCE_FORBIDDEN
```

These examples are synthetic. For study use, [offline collections](#offline-collections)
bind real inputs to reviewed identities and verify the bytes. Existing RDF
audits and Interchange extraction calls remain unscoped. Do not fall back
to them on refusal. Audit cannot police unrelated code or eager adapters.

## Local inspection

Only the exact first argument `source` selects this command. It is now reserved
and may previously have been ignored as a positional argument. Option-first
Turtle commands, top-level help and version retain their existing behavior.

Run from the repository root on JDK 25 after the
[standalone builds](../DEVELOPMENT.md#build-from-the-repository-root).
The runtime path is generated by Audit verification.

```sh
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
file=lingua-bg-audit/src/main/resources/source/restricted.json
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
java -cp "$path" "$main" source validate --manifest "$file"
java -cp "$path" "$main" source explain --manifest "$file"
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" source validate --manifest "$file"
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" source explain --manifest "$file"
```

Each pair prints the following to stdout with status 0 and empty stderr.

```text
VALID
Source demo-001
Release 1.0
Layer lexical-annotations
Language bg
Process PERMITTED features lemma upos
Transform PERMITTED features lemma upos
Retain RESTRICTED lemma
Compare RESTRICTED lemma
Trace RESTRICTED lemma
Export RESTRICTED lemma
Redistribute PROHIBITED
Excluded record-order record-identifiers source-positions
```

Both verbs inspect one local regular manifest file. They never open the
declared artifact. `validate` checks only structure, resolved layer, review
and processing permission. `explain` also succeeds for blocked policies,
ending with `Reason CODE`. Prerequisites override dependent grants. Fields
are sorted. RESTRICTED indicates a narrower field list or limited tracing.
Excluded lists disabled evidence flags or `none`. Check the actual request
and obligations separately before any use.

Failures leave stdout empty. Status 1 prints a single code on stderr,
`MANIFEST_IO`, `INVALID_MANIFEST`, `UNSUPPORTED_VERSION` or, for validation,
`LAYER_UNRESOLVED`, `REVIEW_REQUIRED`, `PERMISSION_DENIED` or
`PERMISSION_UNRESOLVED`. Bad arguments including URLs, stdin and extra
options print usage on stderr with status 2. Prefix a filename beginning
with a dash with `./`.

## Offline collections

Use one [collection v1](src/main/resources/source/collection-v1.schema.json)
per side. Generate the example from the repository root with Python 3.

```sh
work=$(mktemp -d)
python3 lingua-bg-audit/example.py "$work/tree"
```

Trust the collection independently. Supply immutable release or checkout
labels for revision and the actual build revision for toolRevision. Never use
floating branches or latest. Audit treats both as declarations and never
performs a checkout. IDs, revisions, field names and profile labels must be
public opaque tokens. Keep reviews, profiles and artifacts separate in a
stable local snapshot. Use explicit slash-separated relative paths without
links, drives, schemes, controls, empty components or dot segments. No discovery
or downloads occur. The loader applies M0 JSON bounds and token rules, checks
unique input IDs and rejects artifact paths used as metadata files or their parents.

Save as ListInputs.java and run `java -cp "$path" ListInputs.java "$work/tree"`
using the runtime path above. Expect plain and archive on separate lines.

```java
import eu.ideya.lingua.bg.audit.SourceCollection;
import java.nio.file.Files;
import java.nio.file.Path;

class ListInputs {
	public static void main(String[] args) throws Exception {
		try (var stream = Files.newInputStream(Path.of(args[0], "collection.json"))) {
			var side = SourceCollection.load(stream);
			for (var input : side.inputs()) System.out.println(input.id());
		}
	}
}
```

Each entry pins the complete original bytes of the artifact, review and
[profile](../lingua-bg-interchange/README.md#resource-profiles) by lowercase
SHA-256. Require exact review ID, release, distribution, layer and artifact
digest. The profile resource ID and release must match, as must rightsRef
when supplied. sourceRef is opaque. Declare UTF-8 and the exact nonempty
ordered list of distinct profile targets. Curators must check selector meaning
and declare all fields used by later transformations.

Verification checks every review through ScopeValidator before touching any
artifact or creating output. It requires PROCESS, TRACE and implicit RETAIN
for every field in the requested language, with Evidence.NONE and a persistent
local destination. Archive positions identify payloads only. Keep the pinned
reviews for credit and notices. No export, sharing or future use is authorized.

### Verify a snapshot

Standalone builds now need **both Core and Interchange** installed at matching
versions. Regenerate the Audit runtime path including Jena, Rio and the single
Log4j SLF4J provider. Use the JDK 25 setup under [Local inspection](#local-inspection)
and the fresh example above. Each run must be a new direct child of an
existing directory outside the input tree.

```sh
java -cp "$path" "$main" source verify --collection "$work/tree/collection.json" \
  --root "$work/tree" --run "$work/first"
cp -R "$work/tree" "$work/copy"
echo ignored > "$work/copy/unrelated"
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" source verify --collection "$work/copy/collection.json" \
  --root "$work/copy" --run "$work/second"
cmp "$work/first/inventory.jsonl" "$work/second/inventory.jsonl"
```

Each prints only `VERIFIED` with LF on stdout and exits 0. Both inventories
are identical. Run the following separately to test drift.

```sh
echo changed >> "$work/copy/words.txt"
java -cp "$path" "$main" source verify --collection "$work/copy/collection.json" \
  --root "$work/copy" --run "$work/drift"
```

Expect status 1, empty stdout and `DIGEST_MISMATCH` with LF on stderr.
Other failures use the same framing with INVALID_COLLECTION, UNSUPPORTED_VERSION,
INPUT_IO, BINDING_MISMATCH, an M0 refusal such as SOURCE_MISMATCH,
SELECTION_FAILED or OUTPUT_IO. Existing destinations are refused. Bad syntax,
including reordered arguments, URLs or stdin, exits 2 with only the following
line on stderr.

```text
Usage: lingua-bg-audit source verify --collection FILE --root DIR --run DIR
```

After admission Audit streams all original files to EOF before any visit.
It visits each in collection order using the profile's effective container
options, including limits on skipped entries. Matching leaves appear depth
first in archive order, including duplicates. An empty plain file counts once.
An empty selection fails. No lexical records are decoded. Audit repeats whole
file hashing after traversal and checks sizes, timestamps and available file
keys. Keep stable snapshots throughout. Transient changes restored between
observations can escape detection. No raw artifact copies are staged.

### Inventory and evidence v1

Files use compact UTF-8 JSON with LF after every object. The example
`inventory.jsonl` is 363 bytes, SHA-256
`97ae38bb759da6df5161714ab445ce1c0c971e59490d1f2b863c14257f1762f3`.
Layers run outermost first with one-based archive positions including
directories, zero for compression and an empty array for plain files.

```jsonl
{"schemaVersion":1,"collection":"demo","revision":"1","input":"plain","artifactSha256":"0bb06178d5b6ba0b4518000ed653b86c6dd9f32210615d89f2ec415b894d7552","layers":[]}
{"schemaVersion":1,"collection":"demo","revision":"1","input":"archive","artifactSha256":"44e1df412a238f75be59b152ec7e57795ebab5e2e4312496d0e5d5c5c1204af9","layers":[{"kind":"ZIP","position":2}]}
```

Every report.jsonl row starts with schemaVersion, attempt (fresh UUID),
sequence (from 1) and event. The remaining fields in order are

| Event | Fields |
| --- | --- |
| start | collection, revision, collectionSha256, toolRevision, vendor, runtime, launch, command, verificationVersion, software |
| settings | input, source, release, distribution, layer, expectedSha256, profile, profileVersion, profileSha256, configurationSha256, scopeVersion, policyVersion, then the scope fields below |
| verified | input, bytes, sha256 |
| success | payloads, inventoryBytes, inventorySha256 |
| failure | code |

Supply explicit runtime JARs in launch order. Each software item records
ordinal (from 1), kind JAR and raw sha256. Directory entries are UNPACKAGED
without a digest or directory scan. The path-free command is `source verify`.
A successful report has a settings and verified pair per input. The verified
event measures the original file. Only a checked receipt establishes completion.

For configurationSha256 hash the following keys in order as compact UTF-8
JSON without LF, using decimal integers, literal non-ASCII and standard JSON
escaping. profileSha256 covers the entire profile file, distinct from the
Interchange projection digest. Use effective options with outer in uppercase.
The scope fields start at encoding. manifestSha256 identifies the exact review.
The first example input hashes the following single line to
`0bba8cb1c648df7bb14b04989f9f0b2970c5bfde23be30b379c5df49544a879a`.
The second yields `b7458939a5afe438164ede9f57bcdb57d6d6353ccf150d811845dbfb87d898f4`.
Keep member names private. The report stores only the configuration digest
and permitted metadata.

```json
{"verificationVersion":1,"profileSha256":"399b48b238e49f73ddb6c91f9f2ebaaa6847151f05b59b700a4d5df09f47d228","outer":"PLAIN","members":[],"maxDepth":8,"maxEntries":100000,"maxBytes":8589934592,"encoding":"UTF-8","manifestSha256":"b97c4f71e779889981917348351069addb4e0a6656141fca436f8e8cad7e1e19","language":"bg","fields":["lemma"],"uses":["PROCESS","TRACE","RETAIN"],"evidence":"NONE","persistent":true,"outgoing":false,"shared":false,"carriesCredit":false,"carriesNotices":false}
```

Audit reads both closed files back and publishes complete.json last.
Its single object contains schemaVersion, attempt, collectionSha256, inputs,
payloads, inventoryBytes, inventorySha256, reportEvents, reportBytes and
reportSha256. SHA-256 includes all LF bytes. Preserve the receipt independently
to guard against wholesale replacement. Local checks detect corruption and
inconsistency without authenticating the bundle. Discard incomplete results
even if a report ends with success. Admission failures leave no run directory.

Save as Verify.java. Catch SourceCollection.LoadException for invalid declarations.
VerificationException exposes code() and attemptId(). Recheck validates the
bundle alone and reads no input artifacts.

```java
import eu.ideya.lingua.bg.audit.SourceCollection;
import eu.ideya.lingua.bg.audit.SourceVerification;
import eu.ideya.lingua.bg.audit.VerificationException;
import java.nio.file.Files;
import java.nio.file.Path;

class Verify {
	public static void main(String[] args) throws Exception {
		var root = Path.of(args[0]);
		var run = Path.of(args[1]);
		try {
			if (args.length == 2) {
				SourceCollection side;
				try (var stream = Files.newInputStream(root.resolve("collection.json"))) {
					side = SourceCollection.load(stream);
				}
				SourceVerification.verify(side, root, run);
			}
			System.out.println(SourceVerification.check(run).payloads());
		} catch (VerificationException e) {
			System.err.println(e.code());
			System.exit(1);
		}
	}
}
```

```sh
java -cp "$path" Verify.java "$work/tree" "$work/java"
java -cp "$path" Verify.java "$work/tree" "$work/java" check
echo changed >> "$work/java/report.jsonl"
java -cp "$path" Verify.java "$work/tree" "$work/java" check
```

Expect 2 from each of the first two commands, then OUTPUT_IO on stderr
and status 1 from the last.

## Stress coverage

A3 counts occurrences, including duplicates. Each selected UTF-8 text line
or decoded Hunspell dictionary word supplies one candidate. Count estimates
as headers and blank records as layout. Ignore flags and morphology. No
affix expansion, dictionary lookup or inference of missing stress occurs.

1. Trim Unicode White_Space. Empty candidates count as layout. Any remaining
   whitespace (including NBSP) makes the whole candidate a phrase.
2. Use [Core analysis](../lingua-bg-core/README.md#bulgarian-stress).
   Exclude standalone ѝ or Ѝ including decomposed equivalents, then exclude
   malformed accents even alongside valid marks. Embedded grave i can count.
3. Accept the comparison spelling only with modern Bulgarian letters
   (абвгдежзийклмнопрстуфхцчшщъьюя or capitals), optional Unicode marks
   attached to letters and single internal ASCII hyphens between groups.
   Everything else counts as other.
4. A form with any positions counts once as marked. Two or more also count
   once under multiple for review. The rest are unmarked.

Eligible equals marked plus unmarked. Add headers, layout, phrases,
standaloneGraveI, malformed and other to recover records. Coverage is the
unreduced marked/eligible pair, absent for zero eligible. The roadmap
fixtures yield 5/6 for text A (including the repeated last line), 3/5
for dictionary B (one header) and 8/11 together.

Direct input asserts that you may process the file locally. It supplies no
study authorization. For a reviewed collection keep the trusted root and
all inputs stationary throughout. Every call checks all metadata pins and
reviews before artifact access. Require language `bg`, only target `form`,
and either text `"line":true` or hunspell-dic `"path":["word"]`. Each
review must allow PROCESS and TRANSFORM for form in memory. Record order,
identifiers and positions can remain forbidden. The lemma example above
remains for inventory verification.

Audit checks each whole artifact before decoding any and again after
traversal, including skipped content. These checks cannot detect every
transient change. The only output is a local aggregate. No lexical data,
record evidence or verification bundle is written. Prior success grants
no access on replay. A refused collection stays refused.

### Run the stress audit

After a JDK 25 root build, run from the repository root with Python 3.
Use a fresh directory for this synthetic form review.

```sh
work=$(mktemp -d)
python3 lingua-bg-audit/example.py "$work/forms" --forms
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
java -cp "$path" "$main" stress --input "$work/forms/A.zip" --format text --member words.txt
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" stress \
  --collection "$work/forms/collection.json" --root "$work/forms"
```

Expect one compact JSON line per command, empty stderr and status 0.

```jsonl
{"schemaVersion":1,"payloads":1,"records":6,"eligible":6,"marked":5,"unmarked":1,"multiple":0,"headers":0,"layout":0,"phrases":0,"standaloneGraveI":0,"malformed":0,"other":0,"coverage":"5/6"}
{"schemaVersion":1,"payloads":2,"records":12,"eligible":11,"marked":8,"unmarked":3,"multiple":0,"headers":1,"layout":0,"phrases":0,"standaloneGraveI":0,"malformed":0,"other":0,"coverage":"8/11"}
```

Keep arguments in the order shown. Use local files only. Direct mode
accepts `text` and `hunspell-dic`. Repeat `--member NAME` once per archive,
outermost first. Names match exactly, including case. All matching leaves
count. Compression consumes no name. Direct mode uses automatic detection
and [Interchange limits](../lingua-bg-interchange/README.md). Reviewed mode
uses pinned settings including the outer mode, limits and initial BOM removal.
Even skipped content must pass container checks. Zero eligible gives JSON
`null` for coverage. Operational failures print only a code on stderr and
exit 1. Syntax errors print usage on stderr and exit 2. Both leave stdout
empty. The leading `stress` command is independent of the RDF registry.

Save as `$work/Count.java` and run `java -cp "$path" "$work/Count.java" "$work/forms"`.
A named client needs only `requires eu.ideya.lingua.bg.audit;`.

```java
import eu.ideya.lingua.bg.audit.SourceCollection;
import eu.ideya.lingua.bg.audit.StressCoverage;
import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class Count {
	public static void main(String[] args) throws Exception {
		var root = Path.of(args[0]);
		var a = StressCoverage.count(root.resolve("words.txt"), Format.TEXT, List.of());
		var b = StressCoverage.count(
			root.resolve("B.zip"), Format.HUNSPELL_DIC, List.of("bg.dic")
		);
		SourceCollection collection;
		try (var input = Files.newInputStream(root.resolve("collection.json"))) {
			collection = SourceCollection.load(input);
		}
		var both = StressCoverage.count(collection, root);
		for (var result : List.of(a, b, both)) {
			System.out.println(result.coverage().orElseThrow());
		}
	}
}
```

```text
5/6
3/5
8/11
```
