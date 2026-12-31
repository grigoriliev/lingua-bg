# Design

## Context

At `3ba40ef`, [ResourceProfile](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfile.java) validates a closed version 1 grammar. [ResourceProfiles](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfiles.java) dispatches typed readers and projects structured records through JSON paths. [JsonRecordWriter](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/JsonRecordWriter.java) establishes the precedent for single-document versus sequence output. XML needs its own record selection and serialization rules. See the [proposal](proposal.md#why) for motivation.

## Goals / Non-Goals

Support both small documents and large repeated-entry resources. Preserve the parsed element structure required to reconstruct lexical text and its markup. Retain the source file for original bytes, prolog, comments, lexical entity spelling, processing instructions and ancestor context. Leave vocabulary-specific meaning, linguistic normalization, identifier assignment and RDF mapping downstream.

## Decisions

### 1. Add a typed XML family without changing existing record components

- Expose `XmlFormats.XML` typed to `XmlElement`, plus `XmlFormats.registry()` and a configured overload. Add an XML-aware overload of `BuiltInFormats.registry`. Keep both existing overloads and all specialized factories. Follow the [discovery delta](specs/resource-interchange/spec.md).
- Use immutable `XmlName` values containing a namespace URI (empty for none) and local name, with an ordered list of element or text content and a map of attribute names to strings on each element. Copy collections defensively. Merge adjacent text across parser events, character references, CDATA and ignored nodes. Use builder buffers to avoid repeated string copying.
- Introduce immutable `XmlFormatOptions` carrying the byte limit, depth limit, optional reader path and optional writer wrapper. Provide an additive `Extraction.run` overload accepting separate reader and writer XML options after the existing arguments. Keep the public `ExtractionRequest.Codec` record shape to preserve constructors, accessors and Java record patterns. Existing methods delegate with document defaults. Thread effective XML options through the internal visit runner to registry lookup and report construction. Ignore settings for unrelated formats and the opposite direction.
- Add a non-transitive `requires java.xml` to [module-info.java](../../../lingua-bg-interchange/src/main/java/module-info.java). Keep parser types private and public types in the existing exported package. Pin the streaming parser in Maven and require it non-transitively. Keep the existing Java target.

### 2. Parse once with a local, namespace-aware event reader

Use an explicitly selected third-party namespace-aware streaming reader per payload. The [JDK SAX probe](verification.md#sax-retention-probe) exhausted 32 MiB retaining distinct names. Require bounded symbol retention even for skipped siblings. Check the parser on both runtime paths and avoid service discovery for provider selection.

1. Before consuming input, configure secure local processing per reader. Reject DOCTYPE, disable external entities and DTD loading, validation and inclusion. Deny external DTD and schema access, install a rejecting resolver and provide no system ID. Fail closed with a bounded I/O error for unavailable required controls. Never change global settings.
2. Feed a non-closing, strict UTF-8 character source after checking the optional BOM. Inspect the bounded XML declaration for version and encoding before character parsing can obscure a conflict. Treat an absent declaration as XML 1.0 UTF-8. Reject a conflicting encoding or version. Install an error handler that prevents parser diagnostics reaching stderr. Preserve original source and callback exceptions across parser wrapping.
3. Match exact expanded names on a depth stack. For a profile name, a bare NCName means no namespace. In `{URI}local` use the final closing brace as the boundary and require a nonempty URI and valid NCName. Compare URI strings literally. Resolve element and attribute names with [Namespaces in XML](https://www.w3.org/TR/xml-names/). Namespace declarations are context. Preserve attributes such as `xml:lang` only where present. Never infer that arbitrary text or attribute values are qualified names.
4. In document mode, build the root record but wait for successful end of document before the callback. With `recordPath`, retain only the matching subtree and emit at its closing event. A one-step path selects the root in streaming mode, so a later document error remains possible. Continue checking skipped content and trailing syntax. A valid document with no matches yields zero records. Treat record positions as delivery attempts, independent of source line numbers.

### 3. Bound parser state as well as output

Apply the [codec limits](specs/xml-interchange/spec.md) on every read and write. The document root has depth one. Count wrapper depth on output. Keep only the open ancestor stack, current record and bounded parser buffers. Never retain earlier records, even across repeated archive members.

A parser event can arrive after the parser has buffered an entire attribute or comment. Put a bounded lexical guard ahead of the parser for each tag, comment, processing instruction, declaration, CDATA section and reference. Track delimiters and quotes across chunks. Count the original UTF-8 bytes including delimiters, reject over 1 MiB per construct and enforce 1024 attributes including declarations per start tag. Ordinary character data streams in chunks. Let the parser decide well-formedness. Apply depth and name limits through framing, parser controls and event checks. Test large skipped input and repeated distinct names for parser retention. Do not keep a document-wide application cache of names. Verify the provider releases unused names or bounds its symbol table under the constrained-heap test.

Use the same deterministic encoding rules for the read-side size counter and the writer. Charge tags, namespace declarations, attributes and escaped text exactly once. Reserve each end tag when its start is accepted. No wrapper bytes count against an individual record. Bound a wrapper separately as markup. Enforce the item limit before appending each element, attribute or new text run. Count all chunks of one contiguous text run once. Check serialized tag limits as well so a normalized record remains readable. Track total traversal bytes separately through the existing container budget.

For an exact boundary, `<a>ѝ</a>` costs 3 + 2 + 4 bytes, regardless of whether the source uses a character reference for `ѝ`. This measure depends only on the parsed element. Parser offsets can include read-ahead and give inconsistent results across input chunk sizes.

### 4. Specify a reproducible UTF-8 writer

Use [XML 1.0](https://www.w3.org/TR/REC-xml/) character and name rules. For each start tag, sort distinct nonempty namespace URIs used by that element and its attributes by Unicode code point, excluding the predefined XML namespace. Assign `n1`, `n2`, … in that order and declare these prefixes locally in assignment order. Always use `xml` for the XML namespace. Never bind a default namespace or emit source namespace attributes as ordinary data. Reject reserved namespace misuse. This produces a self-contained serialization even when the input inherited bindings.

Write attributes in expanded-name code point order after declarations, using one preceding space, no spaces around equals and double quotes. Escape ampersand, less-than and greater-than in content and attributes using the predefined named references. Also escape attribute quotes as `&quot;`, attribute tab and LF as `&#x9;` and `&#xA;`, and CR in either context as `&#xD;`. Emit other permitted characters literally. Always use separate start and end tags. Do not indent or append a newline.

Reuse [RecordSession](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordSession.java) and the existing iterable bridge. Stage and validate one bounded encoded record before writing. Default mode holds the single result until finish. Wrapped mode opens the wrapper once on the first successful acceptance, writes each standalone record before returning and closes the wrapper at finish. Finishing an empty wrapped session writes the start and end tags. Closing after an error only releases private buffers. Never flush or close caller streams.

### 5. Separate record boundaries from field selection

The [profile delta](specs/resource-profiles/spec.md) distinguishes three operations.

| Setting | Meaning |
| --- | --- |
| `input.recordPath` | Select complete records using an absolute sequence of expanded names. Omit for one whole document. |
| `fields[].path` | Reuse the current exact JSON projection over the ordered `name`, `attributes`, `content` view. An empty path returns the entire element. Missing values fail. |
| `fields[].texts` | Walk named direct children relative to the selected record, collecting descendant text for every match. No matches give an empty array. An empty path returns the current element's text in a one-item array. |

A name-based collection avoids field positions that change when indentation or unrelated children are added. Keep full XPath and arbitrary expression evaluation outside this grammar. Build the recursive JSON view only when needed. For repeated identical selectors reuse the result, and charge projected output against the existing JSON Lines budget as fields accumulate. The JSON Lines byte and depth limits still apply independently. A deeply nested XML value can exceed the JSON depth budget because each level adds both an object and an array.

Keep [version 1 provenance](specs/extraction-provenance/spec.md). Use the existing compact JSON hash helper for private path and wrapper names. The record path belongs in reader settings. Preserve field selector names and array order in the existing projection digest, with effective `header` false. Report no raw names or parser messages. Retain the complete source fingerprint and count wrapper bytes in successful output identity.

### 6. Check a synthetic Bulgarian dictionary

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

Pass these arguments to the packaged Interchange launcher with fresh destinations.

```text
extract --profile entries.json --input demo.zip --output entries.jsonl --report report.jsonl
```

Expected data contains two LF-terminated lines.

```jsonl
{"id":"e1","forms":["книга","книги"]}
{"id":"e2","forms":["език"]}
```

Expect one payload, two decoded and completed inputs, zero filtered and two accepted. Omitting `recordPath` and replacing the fields with `[{"target":"document","path":[]}]` instead yields a single object retaining both entries and the inline markup.

## Risks / Trade-offs

- [Skipped entries and wrong namespaces] → A valid zero-match run succeeds. Check counts against a known fixture and record the exact profile alongside the source.
- [Context loss] → Prefix spelling, inherited language or base URI and comments are outside the detached value. Select a wider ancestor when context matters. Qualified names stored inside attribute values remain opaque strings.
- [Late errors] → The Java caller must discard unsuccessful results. Preserve current CLI data staging, report retention and publication only on success.
- [Compatibility] → Update fixed discovery snapshots and custom runtime images. Keep older record constructors and report settings covered by regression tests.

## Migration Plan

1. Introduce the XML family and the module requirement. Verify parser isolation, limits and output independently before registration.
2. Add combined discovery, profile execution and provenance overloads. Update examples and compatibility notices together.
3. To roll back, stop XML profile runs and restore the previous artifact and discovery expectations. Preserve source files and XML profiles for replay on a supporting build. Existing dictionary files, UID ordering, lemma grouping, Core and Audit remain unchanged.
