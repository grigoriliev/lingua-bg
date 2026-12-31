# Proposal

## Why

Linguistic XML often combines repeated dictionary entries, namespace-qualified attributes and text interleaved with markup. The current line and table readers cannot preserve those relationships or isolate entries in a large document. Curators need a way to extract one entry at a time without loading the entire resource.

## What Changes

- Add `xml` for UTF-8 XML 1.0. Read one document by default, represented by its root element. An explicit namespace-aware `recordPath` streams complete matching subtrees in document order.
- Expose immutable Java element values, iterable and session writers, single-document output by default and an explicit wrapper for writing sequences as one document.
- Preserve expanded names, attributes, repeated children, ordered mixed content and parsed whitespace. Reject DTDs and external resource resolution. Bound parsing and writing, including unselected input.
- Enable version 1 profiles and the existing `extract` CLI to emit JSON Lines. Support the full structured element, individual values by path and repeated child text by name.
- Track selected records, effective limits and private selection settings in version 1 provenance.
- **BREAKING** The combined registry and packaged `formats` listing grow from eight to nine identifiers. The new final line is `xml read,write`. Help changes too.

## Capabilities

### New Capabilities

- `xml-interchange` defines the element model, safe parsing, record boundaries, limits, serialization and error behavior.

### Modified Capabilities

- `resource-interchange` adds XML to Java and CLI discovery.
- `resource-profiles` adds XML reader options, the element view and field selectors.
- `extraction-provenance` defines XML settings and the meaning of record positions and counts.

## Impact

At `3ba40ef`, [BuiltInFormats](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/BuiltInFormats.java) registers eight formats. [ExtractionRequest.Codec](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionRequest.java) carries text and JSON settings. Add XML options through overloads while keeping existing constructors, record components, exports, CLI grammar, profiles and non-XML digests stable. Interchange will require the JDK 21 `java.xml` module internally. Allow a pinned third-party streaming XML parser with bounded name retention. Include its runtime dependencies and java.xml in deployments. Keep parser types internal. Core and Audit stay unchanged.

Exclude schema validation, XPath execution, XSLT, external includes, byte-for-byte reconstruction, TEI or other vocabulary-specific interpretation, dictionary import and RDF generation. Use synthetic fixtures only.
