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
language labels and review. Audit does no acquisition, licence interpretation,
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

Use these synthetic examples for development only. M1 must bind real inputs
to reviewed identities and verify the bytes before study use. Existing RDF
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
