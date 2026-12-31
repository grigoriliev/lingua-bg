# Extraction provenance

## ADDED Requirements

### Requirement: RDF codec identity

Version 1 settings for RDF SHALL encode `format` equal to `ttl`, `nt` or `nq`, `encoding` equal to `UTF-8` and effective `maxRecordBytes` in order. Only Turtle readers SHALL append `baseIriSha256`, null if omitted or lowercase hexadecimal SHA-256 of the compact built-in JSON string for the supplied absolute base in UTF-8 without LF. Exclude unrelated options. Keep existing projection digest rules with effective `header` false.

#### Scenario: Configured and source bases
- **WHEN** only the supplied Turtle base changes
- **THEN** the configuration digest changes while the projection digest and source fingerprint stay unchanged
- **AND** changing only an in-document base changes the original source fingerprint without changing configured settings

#### Scenario: Stable existing settings
- **WHEN** two extractions differ only in unused text, XML or JSON settings for an RDF codec
- **THEN** the effective RDF settings and configuration digest agree
- **AND** the existing nine formats retain their previous configuration encodings and digests

### Requirement: RDF statement lineage

Count one decoded input per completed statement delivered to the transform. Input positions SHALL restart per payload. Session output positions SHALL count all writer acceptances across payloads. Prefix and base changes, whitespace and comments SHALL never count as inputs or filters. Neither report mode SHALL include raw RDF terms, graph names, blank labels, configured base text or parser messages.

#### Scenario: Prefixes and duplicate statements
- **WHEN** two selected members yield three and one statements respectively, including duplicates, under a record-mode profile
- **THEN** input positions are 1, 2, 3 and 1 and accepted outputs are numbered 1 through 4
- **AND** totals are two payloads, four decoded, four completed, zero filtered and four accepted, with the same totals and no positions in summary mode

#### Scenario: Late syntax failure
- **WHEN** malformed syntax follows two completed statements in the same payload
- **THEN** the report ends at `READ` with `SYNTAX`, no successful output identity and no third decoded record
- **AND** only record mode identifies prospective input 3 regardless of the physical line number

#### Scenario: Distinguish mapping and writing
- **WHEN** a projected path fails on an otherwise valid RDF statement
- **THEN** the input counts as decoded but incomplete and fails at `TRANSFORM` with `IO`
- **AND** direct Java transfer of a named quad into a triple-only writer instead fails at `WRITE` with `UNREPRESENTABLE` before accepting the rejected output

#### Scenario: Output fingerprint
- **WHEN** a Java extraction writes three N-Quads statements successfully
- **THEN** the final byte count and digest cover the exact UTF-8 output including blank-node labels and all three LF terminators
- **AND** the source fingerprint still covers the entire original file including any skipped archive members
