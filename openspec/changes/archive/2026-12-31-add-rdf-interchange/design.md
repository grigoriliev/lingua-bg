# Design

## Context

At `8d23201`, [Audit](../../../lingua-bg-audit/src/main/java/eu/ideya/lingua/bg/audit/LinguaBGAudit.java) reads local Turtle into a model for aggregate metrics. [Interchange](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceReader.java) requires synchronous, ordered callbacks, including duplicates. A graph store can collapse equal triples and obscure encounter order. Use the existing Interchange pipeline with a statement reader. See the [proposal](proposal.md#why) for scope.

## Goals / Non-Goals

Preserve the RDF term values and statement occurrences observed during extraction, including graph context. Support replay with the same source, settings and parser version. Source comments, prefix spelling, compact syntax, original escapes and blank-node labels are outside the round-trip contract. Keep source bytes separately. Leave lexical interpretation and graph-level operations to later changes.

## Decisions

### 1. One immutable Java model for all three formats

Use [RDF 1.1 Concepts](https://www.w3.org/TR/rdf11-concepts/) for term identity and the [RDF capability](specs/rdf-interchange/spec.md) for the application contract. In the existing exported package add `RdfStatement`, with resource-valued subject, IRI predicate, term object and optional resource-valued graph. Use sealed term variants for an absolute IRI, a scoped blank node and a literal with lexical string, datatype IRI and optional language. A resource can be an IRI or blank node. Reject invalid positions before encoding. Plain strings have the XML Schema string datatype. Language literals require a valid language tag and the RDF language-string datatype together. Lowercase tags using locale-independent rules. Never use Java numeric conversions or normalized value equality to replace lexical forms.

Expose `RdfFormats.TTL`, `RdfFormats.NT` and `RdfFormats.NQ` as distinct typed keys with default and configured RDF-only registries. Register them in all combined factories. The [discovery delta](specs/resource-interchange/spec.md) preserves existing family scopes. Use one explicit syntax per operation. Audit’s separate `ttl/` handling stays local to Audit.

### 2. Adapt a streaming RDF parser behind the existing boundary

Use [Eclipse RDF4J Rio](https://rdf4j.org/documentation/programming/rio/) 6.1.0 with the three concrete parsers, Rio API and model libraries. Use private JPMS requirements. Test the filename-derived module names, SLF4J resolution and a quiet runtime provider on both launch paths. Audit retains its independent Jena model. Standard RIOT registers unknown datatypes globally, whereas Rio allows a document-local value factory and nullable graph context without replacing datatype lookup.

Build and test on JDK 25 to support Rio. Set production release 25 in Audit and Interchange and retain 11 for Core. Verify class versions 69 and 55, standalone builds and the full reactor. Update the guide verification JDK and preserve its example requirement. Java 21 users must upgrade or retain the previous artifacts.

Configure a fresh, synchronous parser per payload using the borrowed byte stream through a non-closing adapter, explicit language, strict decoding, no value canonicalization, a local error handler and a private parser context. No source URI, model, async queue or file lookup is needed. Use a strict RDF 1.1 grammar boundary. Reject version extensions, reification syntax, triple terms and directional strings before they can become ordinary statements. Check the installed parser's behavior with negative fixtures. Keep semantic datatype validation separate from syntax checks. Translate parser failures to safe codec reasons and unwrap original callback or source failures by identity. Suppress library diagnostics containing user content at the source.

| Syntax | Input handling | Output handling |
| --- | --- | --- |
| [Turtle](https://www.w3.org/TR/turtle/) | Expand prefixes, bases, shorthand, lists and blank property lists using parser event order. | Use full triples in the N-Triples-compatible Turtle subset. |
| [N-Triples](https://www.w3.org/TR/n-triples/) | Enforce one triple per non-comment statement line and absolute IRIs. | Emit one fully expanded default-graph triple per line. |
| [N-Quads](https://www.w3.org/TR/n-quads/) | Allow a missing graph, an IRI graph or a blank graph. | Include the fourth term exactly when a graph is present. |

For the line syntaxes, frame bounded lines before parser delivery, validate a complete line before emitting its statement and share the document blank-node scope across lines. Distinguish an omitted fourth term from a named graph by syntax presence. Use Rio’s null context for absence. Test a real IRI equal to that internal identifier. No graph name is silently discarded.

For Turtle check the separator before reporting a simple object, so a fourth graph term fails before callback. Use Rio resolution with no implicit working-directory base. Pass null when no base is supplied. Resolve references against the optional caller base and subsequent source directives. Never load their targets. Keep the current base, prefixes and parser state private to one visit. A source containing only absolute terms needs no base option.

### 3. Preserve blank-node identity with bounded state

Allocate a new opaque scope per reader invocation. Within that scope distinguish explicit labels from allocated nodes. Derive a local identifier by prepending `l` to an explicit source label without its `_:` marker. Use `a` plus a one-based allocation counter for anonymous nodes, including list cells. Keep these allocation spaces disjoint. Configure a document-local parser node factory to avoid random IDs and avoid retaining a map of every encountered label. Distinguish the same label across documents even if their bytes and names are identical. Graph boundaries inside one N-Quads document never reset the scope.

For profile output use `b<visit>_<local>` without `_:`, where visit is the one-based selected payload ordinal including empty visits. For instance, `_:x` maps to `b1_lx` in the first member and `b2_lx` in the second. Advance a per-run counter in the existing per-payload transform supplier. No global mutable counter is needed. Separate output files have independent label spaces.

For direct writing, assign scope ordinals in first-appearance order within the session, walking subject, object, then graph. Use the same label grammar with the session ordinal and the RDF `_:` marker. Keep only the scope-to-ordinal association, never a statement or node table. Bound the writer at 100000 distinct blank-node scopes per session and report `LIMIT` before accepting another. Readers measure expanded statement size with local scope ordinal 1. Writers measure with their actual output ordinals. Round-trip comparisons use a consistent blank-node renaming across the entire dataset. The labels describe one serialization and have no cross-run identity.

### 4. Bound parsing and serialize predictably

Use `RdfFormatOptions` with a positive `maxRecordBytes` and optional absolute Turtle reader `baseIri`. The [codec limits](specs/rdf-interchange/spec.md) apply to expanded statements even when the source uses short prefixes. Enforce separate limits on raw lines, Turtle tokens, nesting and prefix declarations. Count repeated declarations against the prefix budget. Bound the effective base at 8388608 UTF-8 bytes to prevent unbounded growth through repeated relative base directives. Guard tokens incrementally before a parser can assemble unbounded strings. Track quoted and long strings, escapes, IRIs and comments across input chunks. Reject oversized tokens, excessive nesting and prefix growth independently of parser defaults. Avoid retaining unused names, unknown datatypes or old prefix bindings across documents. Test retained memory with many distinct terms and labels.

Use a shared bounded UTF-8 encoder for size accounting and both writer entry points. Serialize an IRI in angle brackets, a scoped blank label with its marker, or a double-quoted string with an optional lowercase language suffix or explicit datatype IRI. Omit the datatype suffix for XML Schema strings. Use standard N-Triples escapes for quote, backslash, tab, LF and CR in strings and uppercase hexadecimal Unicode escapes for remaining control characters. Keep other valid Unicode characters literal. Use one ASCII space between terms, then a space, period and LF. Exclude only the LF from the expanded byte budget. Validate and stage one line before publishing it. This avoids graph buffering and pretty-printer regrouping. Reuse [RecordSession](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordSession.java) for iterable writing, terminal state and cleanup. Never flush or close borrowed streams.

### 5. Integrate with version 1 profiles and reports

Preserve [ExtractionRequest.Codec](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionRequest.java) record components and both existing [Extraction.run](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/Extraction.java) overloads. Introduce an additive options carrier grouping independent XML and RDF reader and writer options. Add a distinct-arity overload accepting it and a configured combined registry factory. Delegate prior entry points with defaults. This allows XML-to-RDF and RDF-to-XML Java transforms without ambiguous overloads or linking several independent options to the same codec.

Extend [ResourceProfile](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfile.java) with the three format IDs, the positive byte budget up to the default and Turtle-only `baseIri`. Validate before file access. Adapt [ResourceProfiles](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfiles.java) to build the [ordered term view](specs/resource-profiles/spec.md) and reuse existing path resolution, JSON null and JSON Lines writing. The ordinary `extract` command still produces JSON Lines and a separate report. Java writers handle RDF output.

Add a dedicated RDF branch to [ExtractionReport.codec](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionReport.java) before its text fallback. Follow the [report delta](specs/extraction-provenance/spec.md). Keep the base digest distinct from the mapping digest. A statement position identifies the parser emission within one payload. Source lines can contain multiple emissions. A parse failure reports the next attempted statement without counting an undelivered record. Retain the source, profile and software version to replay parser order.

### 6. Check a synthetic Bulgarian example

Use this Turtle input as `data/words.ttl` inside `demo.zip`.

```turtle
@prefix ex: <https://example.org/vocab/> .
<word/1> ex:label "език"@bg, "език"@bg .
```

Save this profile as `labels.json`.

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

Pass these arguments to the packaged Interchange launcher with fresh destinations.

```text
extract --profile labels.json --input demo.zip --output data.jsonl --report report.jsonl
```

Expected output contains two LF-terminated lines.

```jsonl
{"id":"https://example.org/bg/word/1","value":"език","lang":"bg","graph":null}
{"id":"https://example.org/bg/word/1","value":"език","lang":"bg","graph":null}
```

Expect one payload, two decoded and completed inputs, zero filtered and two accepted. The profile projects every assertion. It does not filter predicates. To retain every term use `[{"target":"statement","path":[]}]`.

For a separate N-Quads check, use this pair of statements.

```nquads
<https://example.org/bg/word/1> <https://example.org/vocab/label> "език"@bg .
<https://example.org/bg/word/1> <https://example.org/vocab/label> "език"@bg <https://example.org/release/1> .
```

The first graph is null. The second graph is an IRI term. An N-Quads transfer retains both. A direct Turtle or N-Triples writer rejects the second.

## Risks / Trade-offs

- [Parser upgrades] → Pin Rio and check shorthand expansion order, language handling, strict syntax, parser lookahead and blank-node allocation on upgrades.
- [Runtime dependencies] → Check transitive versions, logging, service resolution and complete launch paths. Keep the standalone Interchange build independent of Simplicity and Audit.
- [Partial results and privacy] → Keep existing CLI staging, exclusive publication and report retention. Java callers must discard failed results. Restrict access to data containing lexical values and to reports containing fingerprints.
- [Projection cost] → A statement near the RDF budget can exceed the independent JSON Lines budget after projection. Retain the writer failure stage and previous counts.

## Migration Plan

1. Introduce the model and codecs behind the RDF-only factory, verify local streaming behavior and confirm both Java launch paths.
2. Enable combined registration, profiles and reporting together. Update exact discovery consumers and manual runtime paths. Keep Core UIDs, dictionary persistence, lemma ordering and Audit metrics untouched.
3. For rollback, stop runs using RDF profiles, restore the previous Interchange artifact and dependency path, and retain original sources, profiles and reports. Older binaries cannot interpret the new format identifiers.
