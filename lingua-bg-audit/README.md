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
and one of the following reviewed selectors. Each
review must allow PROCESS and TRANSFORM for form in memory. Record order,
identifiers and positions can remain forbidden. The lemma example above
remains for inventory verification.

| Profile input | Sole field selector | Unit |
| --- | --- | --- |
| text | `"line":true` | One line |
| hunspell-dic | `"path":["word"]` | One dictionary word |
| tsv with `"header":true` | `"column":"form"` (exact column name) | One cell per data row |
| tsv without a header | `"index":2` (one-based) | One cell per row |
| xml | `"texts":["form"]` | Each matching element’s descendant text |

Use the [version 1 profile rules](../lingua-bg-interchange/README.md#resource-profiles).
Resolve headers independently in each member and count each as one header record.
XML selects relative to each `recordPath` match or the document root by default.
An empty array contributes zero records, an empty string contributes one layout
record, and repeated strings count separately. The default JSON Lines limit
of 8 MiB applies to each projected object, including escapes and array syntax.
A missing column, invalid header, malformed document or oversized projection
fails the whole request with RECORD_FAILED. Supply exactly one member name
per archive even through compression.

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

## Compare stressed forms

Both sides must authorize the requested use independently, even for identical
bytes. Direct files rely on caller permission. For a study use pinned reviews
and keep them with their credit and notices. Use one original Bulgarian field per side,
form or lemma. Reviewed inputs support all [stress selectors](#stress-coverage).
Direct inputs support text and Hunspell dictionary words.
Check grants on the original fields before mapping B to A's role.

| Mode | Operations on each field | Record evidence |
| --- | --- | --- |
| Aggregate | PROCESS, TRANSFORM, COMPARE | None |
| Private TSV | Aggregate plus RETAIN and TRACE | None |
| Private JSON Lines | Aggregate plus RETAIN and TRACE | RECORD_LINKS including order, identifiers and positions |

The two saved modes include source fingerprints. Neither authorizes sharing
or export. A refusal stops the run before artifact access without fallback.

### Comparison limits and failures

Java Limits.DEFAULT and the command allow 100,000 side-specific groups
(including malformed review groups), 200,000 group-pattern pairs, 200,000
distinct marked TSV candidates, 16 MiB of retained UTF-8 keys and candidates,
2,000,000 vowel positions, malformed indices and layer steps combined,
100,000 occurrence links and 8 MiB per encoded finding excluding LF.
Budgets span both sides and charge each retained copy. These data limits
do not guarantee a particular heap size. The usual reader and traversal
limits also apply.

An exceeded comparison limit or arithmetic overflow returns LIMIT. Expect
INCOMPATIBLE_ROLE for a mismatched or missing mapping, BINDING_MISMATCH
for unsupported projections, the existing collection and scope codes for
review failures, INPUT_IO for inaccessible files, DIGEST_MISMATCH for drift,
SELECTION_FAILED for traversal, RECORD_FAILED for decoding and OUTPUT_IO for
publication or recheck failures. No partial totals are returned.

### Findings and recheck

Use a fresh directory under an existing private parent outside both reviewed
roots. Keep files and directories stationary and free of symlinks. Findings
are UTF-8 with LF. Group keys use the case-sensitive Core spelling. Acute
and grave at the same vowel agree. Compare complete position lists as sets
of variants. Each marked origin key contributes one decision.

| Decision | Counterpart |
| --- | --- |
| ABSENT | No eligible occurrence |
| UNMARKED_ONLY | Only the empty pattern |
| DISJOINT | Marked variants with none in common |
| PARTIAL | Some but not all marked origin variants covered |
| COVERED | Every marked origin variant found, allowing extras |

* `findings.jsonl` contains version 1 decisions in Java spelling order,
  then malformed reviews by side and trimmed candidate. A and B arrays list
  patterns in integer list order with counts, a multiple-position flag and
  links in traversal order. Resolve each link through its side and one-based
  input in `report.json`. Archive positions and payload records start at one
  including headers and blanks. Compression steps use zero. XML subrecords index the
  complete texts array from one before exclusions. Other subrecords are
  null. Malformed mark indices count NFD code points from zero.
* `findings.tsv` has no header. Only ABSENT keys contribute rows, one per
  distinct trimmed marked candidate in Java string order within the key.
* Version 1 `report.json` binds the summary and findings count, length and
  SHA-256 to ordered whole-file identities, roles, mapping, policy versions,
  review and profile pins or built-in mapping, and effective settings hashes.
  Use opaque public profile IDs and versions. Paths and member names stay private.
* Require `StressComparison.recheck(runDirectory)` to return normally before
  using a saved run. It compares both closed files with `complete.json`.
  This detects drift under a trusted receipt. It cannot authenticate a rewritten
  bundle. Inspect and remove any private incomplete directory after failure,
  then choose a fresh destination.

### Run a comparison

From the repository root after verification on JDK 25, generate two synthetic
ZIPs and their separate comparison reviews. The A3 `--forms` reviews do not
grant comparison.

```sh
work=$(mktemp -d)
root="$work/pair"
python3 lingua-bg-audit/example.py "$root" --compare
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
java -cp "$path" "$main" compare \
  --a --input "$root/A.zip" --format text --member words.txt --language bg --role form \
  --b --input "$root/B.zip" --format hunspell-dic --member bg.dic --language bg --role form \
  --from A --findings tsv --run "$work/missing"
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" compare \
  --a --collection "$root/A.json" --root "$root" \
  --b --collection "$root/B.json" --root "$root" \
  --from A --findings jsonl --run "$work/trace"
```

Keep arguments in this order. Mix direct and reviewed sides as needed.
Repeat `--member NAME` in outermost-first order for nested archives.
For A forms and B lemmas insert `--map form=lemma` just before `--from`,
even when using `--from B`. Omit both `--findings` and `--run` for aggregate
counts. Success prints one compact JSON summary with LF and exits 0.
Failure leaves stdout empty. Expect one reason code and LF on stderr with
status 1 or a usage line with status 2 for invalid syntax.

Both commands give A 5/6 marked occurrences and 4/5 marked keys, B 3/5
and 3/5. In decision order the counts are 1, 1, 1, 0, 1. Only планина́
appears in the TSV. The trace shows вода COVERED, вълна DISJOINT, книга
UNMARKED_ONLY and планина ABSENT with A records 5 and 6. Reversing gives
1, 0, 1, 0, 1 and only река́ missing. These are spelling comparisons.
They make no inference about senses or generated forms.

Save as `$work/Compare.java`. Run
`java -cp "$path" "$work/Compare.java" "$root" "$work/java"`.
A named client needs only `requires eu.ideya.lingua.bg.audit;`.

```java
import eu.ideya.lingua.bg.audit.SourceCollection;
import eu.ideya.lingua.bg.audit.StressComparison;
import eu.ideya.lingua.bg.audit.StressComparison.Direction;
import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import eu.ideya.lingua.bg.audit.StressComparison.Reviewed;
import eu.ideya.lingua.bg.audit.StressCoverage.Format;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class Compare {
	static Reviewed reviewed(Path root, String file) throws Exception {
		try (var stream = Files.newInputStream(root.resolve(file))) {
			return new Reviewed(SourceCollection.load(stream), root);
		}
	}

	public static void main(String[] args) throws Exception {
		var root = Path.of(args[0]);
		var a = new Direct(root.resolve("words.txt"), Format.TEXT, List.of(), "bg", "form");
		var b = new Direct(root.resolve("bg.dic"), Format.HUNSPELL_DIC, List.of(), "bg", "form");
		var request = new Request(a, b, null, Direction.A, Limits.DEFAULT, null);
		var counts = StressComparison.compare(request);
		var out = new Findings(StressComparison.Format.JSONL, Path.of(args[1]));
		var pair = new Request(
			reviewed(root, "A.json"), reviewed(root, "B.json"), null, Direction.A, Limits.DEFAULT, out
		);
		if (!counts.equals(StressComparison.compare(pair))) throw new AssertionError();
		StressComparison.recheck(out.runDirectory());
		for (var decision : StressComparison.Decision.values()) {
			System.out.println(decision + " " + counts.decisions().get(decision));
		}
	}
}
```

```text
ABSENT 1
UNMARKED_ONLY 1
DISJOINT 1
PARTIAL 0
COVERED 1
```

### Reviewed TSV and XML example

From the repository root with JDK 25 after the standalone build, generate
a count-only review and a separate comparison pair with record permissions.

```sh
work=$(mktemp -d)
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
python3 lingua-bg-audit/example.py "$work/count" --projected
java -cp "$path" "$main" stress --collection "$work/count/collection.json" --root "$work/count"
root="$work/pair"
python3 lingua-bg-audit/example.py "$root" --projected --compare
for side in A B; do
  java -cp "$path" "$main" compare \
    --a --collection "$root/A.json" --root "$root" \
    --b --collection "$root/B.json" --root "$root" \
    --from "$side" --findings jsonl --run "$work/$side"
  cat "$work/$side/findings.jsonl"
done
```

The count selects two copies of кни́га from TSV and вода́ and град from XML.
Expect 2 payloads, 5 records including 1 header, 4 eligible, 3 marked and
coverage `"3/4"`. Tracing is disabled for this review.

For comparison the XML entry contains книга and вода́. Expect UNMARKED_ONLY
for книга from A and ABSENT for вода from B. The TSV links have records
2 and 3 with null subrecords. Both XML links have record 1, with subrecord
1 for книга and 2 for вода́. Each directory includes a separate report and
completion receipt. The POS column is outside the reviewed projection.

For projected inputs the configuration digest hashes compact UTF-8 JSON
without LF. Use the report's ordered fields from schemaVersion through
mapping, followed by role, format (`TSV` or `XML`), extractionConfigSha256
(the successful Interchange configSha256), then groups, patterns, spellings,
textBytes, positions, links and rowBytes. The profile pin covers the original
bytes. Audit discards both extraction streams after checking totals and
digests. Only JSON Lines findings require record events.

## Lexical feature coverage

Use a reviewed Bulgarian collection with version 1 profiles. Every input
needs PROCESS and TRANSFORM for every target in local memory, with no record
evidence. RETAIN, COMPARE and TRACE may be denied. Declare the same ordered
targets in the collection and profile. Target names are case-sensitive and
independent of source column and element names.

| Targets | What to select |
| --- | --- |
| form (required), lemma | Supplied spellings |
| pos, tag | Part of speech and source tag |
| pronunciation, notation | Pronunciations and their shared notation |
| syllabification | Supplied syllable divisions |
| sense, translation, identifier | Entry or analysis annotations |
| frequency, scale | One frequency and its scale |

Notation requires pronunciation and scale requires frequency. For N targets
pin TSV `maxFields` to N. Select N distinct column names with `header:true`
or indices 1 through N without a header. Every payload needs exactly N cells
per row, including its own header when enabled. For XML use only `texts`
selectors relative to each selected entry or the document root.

Each TSV data row counts as one analysis and each selected XML record as
one entry. Count nonblank lemma and form occurrences independently, including
duplicates. Empty and Unicode White_Space-only strings count as blanks.
An absent XML element contributes no occurrence. Exact form spellings retain
case, stress and whitespace. Each input may hold 100000 distinct spellings
and 16777216 UTF-8 bytes of distinct spelling text. Duplicates still count at
either limit. Exceeding either limit or overflowing a counter fails with
`LIMIT` without writing any spellings to disk.

Annotations measure presence once per analysis or entry. Repeated values
never pair by position. Verify that one notation applies to all pronunciations
and one scale to the single frequency in that parent. Distinct nonblank
notations, scales or frequencies conflict for the applicable pair. A present
base without a qualifier is unverified. A missing base excludes its qualifier
as inapplicable. Zero counts as supplied. Stress uses the [stress rules](#stress-coverage)
per selected form, including blanks. It implies no pronunciation. These counts
say nothing about tag accuracy, phonetic validity or comparability of scales.

### Run the profiler

From the repository root after verification on JDK 25, generate the two
reviewed inputs and run the same command on either launch path.

```sh
work=$(mktemp -d)
root="$work/features"
python3 lingua-bg-audit/example.py "$root" --features
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
java -cp "$path" "$main" profile --collection "$root/collection.json" --root "$root"
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" profile --collection "$root/collection.json" --root "$root"
```

Status 0 writes one compact UTF-8 JSON line to stdout with `schemaVersion` 1,
`collectionId` and `inputs` in declaration order. Each input contains

- `inputId` and `progress` with payloads, decoded, completed, filtered and accepted.
- `units` with analysis, entry, lemma, form, spelling, paradigm, multiword,
  title and subword. Unmeasured counts are null.
- `blanks` with lemma and form, then `features` with pos, tag, stress,
  pronunciation, notation, syllabification, sense, translation, identifier,
  frequency and scale. Unmapped annotations are null. Measured features
  contain unit, eligible, observed, missing, unverified, conflicting and
  excluded. The four dispositions sum to eligible. Excluded holds counts by
  reason, including zeros, or an empty object when no reasons apply.

Expect `rows` to have three decoded and completed, one filtered header, two
accepted analyses, two observed POS values and one spelling. In `entries`
expect one entry, two forms, one marked and one unmarked, and one missing tag.

Status 1 leaves stdout empty. For example, a short row after a header and
one valid row yields this stderr line. Progress is null when no trustworthy
failure totals exist. The unread remainder is unknown.

```json
{"schemaVersion":1,"code":"RECORD_FAILED","progress":{"payloads":1,"decoded":3,"completed":2,"filtered":1,"accepted":1},"unread":null}
```

Use exactly the two local arguments in order. Other syntax, stdin and URLs
produce status 2 and only the usage line on stderr.

### Java profiling

Run this example with assertions enabled in the parent directory of the
generated `features` tree. It uses only JDK and exported Audit types.

```java
var root = Path.of("features");
try (var stream = Files.newInputStream(root.resolve("collection.json"))) {
    var result = LexicalFeatureCoverage.profile(SourceCollection.load(stream), root);
    var rows = result.inputs().getFirst();
    assert rows.units().analysis() == 2;
    assert rows.units().spelling() == 1;
    assert result.inputs().getLast().units().form() == 2;
} catch (LexicalFeatureCoverage.Failure e) {
    throw new AssertionError(e.code());
}
```

The collection loader borrows the stream. Audit owns the files and sinks
opened during profiling. Keep the local root stable throughout. Results are
immutable and ordered. On failure, `code()` is safe to report and
`progress()` is null unless a trusted extraction failure supplied counters.

## Lexical inventory comparison

Compare one reviewed Bulgarian collection in declaration order. Each input
selects a single form or lemma using the reviewed stress selectors (including
one column of a wider TSV), or multiple targets under the
[lexical feature rules](#lexical-feature-coverage) including strict TSV width.
Form and lemma arrays expand independently. Audit validates every review
before opening any artifact, even for mirrors with identical bytes.

| Projected fields | Aggregate | With local examples |
| --- | --- | --- |
| form, lemma | PROCESS, TRANSFORM, COMPARE | Also RETAIN and TRACE |
| Other annotations | PROCESS, TRANSFORM | PROCESS, TRANSFORM |

Both modes use memory and request no record evidence. Neither authorizes
export or redistribution. Refused examples fail the request without fallback.

EXACT preserves decoded spelling including outer spaces. CORE trims Unicode
White_Space and uses the case-sensitive Core comparison spelling. Both take
only eligible marked and unmarked words. P1 exact spellings also include
nonblank excluded forms. Headers count once per payload where applicable.
Each role counts duplicate occurrences, including layout, phrases, standalone
grave i, malformed marks and other tokens, separately from distinct keys.

Diagnostics count groups with at least two variants per role across all
inputs. Each rule runs independently and leaves inventory membership unchanged.

| Category | Grouping | Example |
| --- | --- | --- |
| WHITESPACE | Eligible originals with equal trimmed text | ` град ` and `град` |
| CASE | Lowercase eligible trimmed variants with Locale.ROOT | Град and град |
| STRESS | Equal CORE keys, at least one marked | кни́га and книга |
| BOUNDARY | Remove Unicode White_Space and ASCII hyphens | бял дом and бял-дом |
| MIXED_SCRIPT | Map Latin a e o p c x to Cyrillic а е о р с х and likewise uppercase | книгa and книга |

The last two include excluded candidates when the change yields an eligible
word. MIXED_SCRIPT requires a mixed Latin and Cyrillic variant. All rules
except WHITESPACE require distinct trimmed variants. With examples, take
the least original for each variant, then the first two in Java String order.
Groups appear in diagnostic key order and supporting input IDs in collection
order. Examples contain no record links.

Each input's `addedKeys` counts keys absent from the union of **all preceding
inputs** for that role and rule. Reordering can change these gains. Pairwise
`leftOnly` and `rightOnly` consider just the two named sets. A mirror retains
its credit and can add zero keys. A later edition in the same family can add
keys without introducing a family. Known family rows union member keys in
first-appearance order. The family ID `unknown` contributes only to source
comparisons, additions and the unresolved count. Family labels alone cannot
establish statistical independence.

### Run an inventory comparison

From the repository root after verification on JDK 25, generate two synthetic
ZIPs and a single collection with example permissions. Keep the arguments in
the order shown. Use local files under a stable root.

```sh
work=$(mktemp -d)
root="$work/inventory"
python3 lingua-bg-audit/example.py "$root" --inventory
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
java -cp "$path" "$main" inventory --collection "$root/collection.json" --root "$root"
java --module-path "$path" --add-modules ALL-MODULE-PATH \
  -m "eu.ideya.lingua.bg.audit/$main" inventory \
  --collection "$root/collection.json" --root "$root" --examples
```

Status 0 writes one compact UTF-8 JSON object plus LF with empty stderr.
The first fields are `schemaVersion` 1 and `collectionId`. In this example
each input has five distinct form keys under each rule. A has six eligible
occurrences, B has five and one header. The two families give the same
ratios as the sources.

| Rule | Intersection | Union | Left only | Right only | Jaccard |
| --- | ---: | ---: | ---: | ---: | --- |
| EXACT | 2 | 8 | 3 | 3 | 2/8 |
| CORE | 4 | 6 | 1 | 1 | 4/6 |

- `inputs` retains each inputId, source identity, familyId, credit, notices,
  introducesFamily, headers and mapped roles with counts and rule sizes and gains.
- `families` gives familyId, members and sizes, followed at the top level by
  `knownFamilies` and `unresolvedInputs`.
- `sourcePairs` and `familyPairs` list left and right IDs by increasing
  index, form before lemma, EXACT before CORE. Each row has role, rule,
  reason and metrics. Defined ratios have null reason. Metrics include
  leftSize, rightSize, intersection, union, leftOnly, rightOnly and jaccard
  with unreduced numerator and denominator. EMPTY_UNION gives null jaccard
  and six zeros. MISSING_ROLE gives null metrics. A single input has no pairs.
- `diagnostics` lists each mapped role, category and group count (`groups`),
  including zeros. Only `--examples` adds `examples` with first and second
  originals, each containing value and inputs. Expect two STRESS groups
  for the variants of книга and вълна.

Save the following as `$work/Overlap.java` and run
`java -cp "$path" "$work/Overlap.java" "$root"`. A named client needs
`requires eu.ideya.lingua.bg.audit;`. Expect `EXACT 2/8` and `CORE 4/6`
on separate lines for this pair.

```java
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison;
import eu.ideya.lingua.bg.audit.SourceCollection;
import java.nio.file.Files;
import java.nio.file.Path;

class Overlap {
	public static void main(String[] args) throws Exception {
		var root = Path.of(args[0]);
		SourceCollection collection;
		try (var input = Files.newInputStream(root.resolve("collection.json"))) {
			collection = SourceCollection.load(input);
		}
		var result = LexicalInventoryComparison.compare(collection, root);
		for (var pair : result.sourcePairs()) {
			var value = pair.reason() == null ? pair.metrics().jaccard() : pair.reason();
			System.out.println(pair.rule() + " " + value);
		}
	}
}
```

The loader borrows the stream. Audit closes its own files and private sinks.
Pass a third argument `new LexicalInventoryComparison.Options(true,
LexicalInventoryComparison.Limits.DEFAULT)` for local examples. The four
positive Limits constructor arguments, in order, default to 1,000,000
memberships, 32 MiB retained UTF-8 text, 100,000 pair rows across both
levels and 16 MiB encoded JSON including LF. Count source, running and family
set entries, diagnostic buckets and variants, example originals and input
associations. Each stored lexical copy costs its UTF-8 length. Repeats within
the same input add no membership. Excess or arithmetic overflow fails with
LIMIT. Allow separate heap space for object overhead, metadata and readers.

Java returns immutable results or throws a checked
`LexicalInventoryComparison.Failure` with a safe `code()`. The CLI uses
the defaults. Syntax errors exit 2 with usage. Operational errors exit 1
with only schemaVersion and code on stderr. No results are published until
verification and encoding succeed. Check the exit status because a broken
output stream can leave a prefix. To see a refusal, run

```sh
python3 lingua-bg-audit/example.py "$work/restricted" --forms
java -cp "$path" "$main" inventory --collection "$work/restricted/collection.json" \
  --root "$work/restricted" --examples
```

Expect empty stdout and `{"schemaVersion":1,"code":"PERMISSION_DENIED"}`
on stderr.
