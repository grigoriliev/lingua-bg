# Extraction provenance

## ADDED Requirements

### Requirement: XML codec identity

Version 1 settings for XML SHALL encode `format` equal to `xml`, `encoding` equal to `UTF-8`, `maxRecordBytes` and `maxDepth`, in order. Append `recordPathSha256` for readers or `wrapperSha256` for writers. Use null for document defaults. Otherwise hash the compact built-in UTF-8 JSON array of expanded path names or the single JSON string naming the wrapper, without LF. Exclude all unrelated codec options.

#### Scenario: Equivalent selection
- **WHEN** two sources differ only in the prefixes bound to the same namespace and use the same XML settings and mapping
- **THEN** configuration and mapping digests agree while the original byte fingerprints differ
- **AND** the report omits source names, raw selection steps, attribute values, namespace URIs and parser messages

#### Scenario: Separate configuration and projection
- **WHEN** only the XML record path, output wrapper or an effective XML limit changes
- **THEN** the configuration digest changes independently of the mapping digest
- **AND** changing a field from `path` to `texts` changes the projection digest using the existing ordered selector encoding and effective `header` false

#### Scenario: Preserve previous callers
- **WHEN** a caller uses the existing extraction entry point with default XML codecs
- **THEN** it observes the same data and settings as explicit XML document defaults
- **AND** the earlier eight formats preserve their previous effective settings and digests

### Requirement: XML record lineage

Count only delivered XML records as decoded inputs. Unmatched elements, character events, comments and document framing SHALL never count as filters or callbacks. Input positions SHALL restart per payload and count selected records from one. Accepted output positions span the writer session. Wrapper tags SHALL contribute to the output byte identity without adding accepted records.

#### Scenario: Per-member records
- **WHEN** three selected members yield two, zero and one matching elements respectively and all are projected in record mode
- **THEN** input positions are 1 and 2 in payload 1 and 1 in payload 3 with output positions 1 through 3
- **AND** totals are three payloads, three decoded, three completed, zero filtered and three accepted

#### Scenario: Invalid trailing XML
- **WHEN** malformed markup follows two completed matches in a payload
- **THEN** the report ends in failure at `READ` with `SYNTAX` and preserves those two completions without counting another input
- **AND** only record mode identifies prospective input 3 and neither mode assigns a successful output identity

#### Scenario: Mapping and output failures
- **WHEN** a selected record lacks a key required by a field path
- **THEN** the failure is `TRANSFORM` with `IO` and the input is decoded but incomplete
- **AND** an oversized JSON Lines projection instead fails at `WRITE` with `LIMIT`, and an empty unwrapped XML output fails at `FINISH` with `UNREPRESENTABLE`

#### Scenario: Wrapped zero-output identity
- **WHEN** no records are accepted and the XML output session with wrapper `records` finishes successfully
- **THEN** the accepted count remains zero and the output size and digest cover exactly `<records></records>`
