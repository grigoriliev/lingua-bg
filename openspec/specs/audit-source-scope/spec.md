# audit-source-scope Specification

## Purpose

Let researchers declare reviewed uses of one lexical distribution and let Audit reject requests that exceed the permitted layer, fields or evidence.

## Requirements

### Requirement: Versioned local manifest
Audit SHALL publish a version 1 JSON Schema and load one strict UTF-8 object with integer `schemaVersion` 1, `source`, `rights`, `permissions` and `scope`. The loader SHALL reject unknown members, duplicate keys, invalid types, ambiguous identifiers, malformed Unicode, BOM, trailing data, more than 1 MiB or more than 32 nested containers. No lookup of external references is allowed.

#### Scenario: Reviewed example
- **WHEN** a caller loads the synthetic reviewed Bulgarian dictionary example from a borrowed stream
- **THEN** the immutable model exposes the declared identity, relationships, review, permissions and field limits and leaves the stream open

#### Scenario: Unsupported version
- **WHEN** a well-formed manifest declares version 2
- **THEN** loading fails explicitly with `UNSUPPORTED_VERSION` without executing any operation

#### Scenario: Invalid declaration
- **WHEN** a declaration repeats a permission key, uses a string instead of a boolean, contains an unknown scope flag, has an invalid artifact digest or exceeds a bound
- **THEN** loading fails with `INVALID_MANIFEST` and leaves the supplied stream open

### Requirement: Separate identities and derivation
The model SHALL distinguish resource ID and name, release, distribution ID, declared artifact SHA-256, layer ID and resolution, upstream family, and derivation links. It SHALL preserve multiple parents and uncertainty without inferring identity, independence or authorization from matching bytes, family or ancestry.

#### Scenario: Same artifact across releases
- **WHEN** two manifests name releases 1 and 2 of one family with the same artifact digest
- **THEN** both release identities and their shared byte identity remain available and a review of release 1 grants nothing to release 2

#### Scenario: Multiple parents
- **WHEN** one annotation layer declares two upstream layers with different derivation methods and one uncertain link
- **THEN** both parent references, methods and certainty values survive loading and the uncertain link remains distinguishable from a confirmed link

#### Scenario: Unknown ancestry
- **WHEN** a source has unknown ancestry and no identified parent
- **THEN** the declaration retains that uncertainty without inventing a parent or treating it as an independent origin

### Requirement: Review before use
Audit SHALL require a resolved layer, reviewed rights, a nonblank review reference and explicit processing permission before admitting study use. Credit and notices SHALL accompany the applicable review. A licence label, catalogue entry, format match or prior parse SHALL never substitute for review.

#### Scenario: Unresolved review
- **WHEN** rights are unresolved or the review reference is absent despite a licence and positive permission flags
- **THEN** the declaration can be inspected but processing is blocked with `REVIEW_REQUIRED` before source access

#### Scenario: Unresolved layer
- **WHEN** a reviewed distribution names an unresolved layer
- **THEN** validation reports `LAYER_UNRESOLVED` and no study operation starts

### Requirement: Operation and field checks
The Java API SHALL check reading, transformation, retention, comparison, tracing, export and redistribution independently against the selected identity, language, allowed fields and operation limits. Each required use MUST be authorized. Missing decisions block the affected use. Requests needing unavailable evidence SHALL fail before opening a destination, collecting evidence or reading lexical values.

#### Scenario: Restricted annotation layer
- **GIVEN** a Bulgarian layer allowing processing of lemma, UPOS and features but retention and comparison of lemma alone
- **WHEN** a caller requests an unordered retained lemma inventory for comparison
- **THEN** only Bulgarian lemmas are eligible and no sentence, tag or feature reaches the result
- **AND** an explicit request to retain UPOS fails with `FIELD_FORBIDDEN`

#### Scenario: Only the named language
- **WHEN** a candidate has a different or unknown language
- **THEN** its lexical fields are never fetched or projected

#### Scenario: Independent restrictions
- **WHEN** comparison is unresolved, local export of lemma is allowed and redistribution is denied
- **THEN** local export can pass with the other required permissions while comparison and sharing are refused independently
- **AND** an incompatible export request writes zero bytes and creates no destination

#### Scenario: Insufficient evidence
- **WHEN** an audit requires source positions, input order or record links forbidden by the policy
- **THEN** it fails with `EVIDENCE_FORBIDDEN` before collecting positions or enabling a record report, without silently substituting an aggregate

### Requirement: Field provenance and obligations
An authorized decision SHALL bind each approved field to its source identity, layer, review, applicable operations, evidence constraints, credit and notices. Reuse for another field, release, use or destination outside that decision SHALL require a fresh check.

#### Scenario: Different uses of the same field
- **WHEN** a caller obtains permission to compare a lemma locally and then requests redistribution
- **THEN** the comparison decision carries its source and review but cannot authorize redistribution
- **AND** a sharing request unable to carry required credit or notices is refused even when the redistribution flag is true

### Requirement: Restricted execution
Audit SHALL enforce the approved projection on every path including outputs, diagnostics, reports, scratch storage and failures. Unordered lemma-only execution SHALL expose no sentence, encounter order, record identifier, offset, record link or reconstructible substitute. A failed operation SHALL produce no successful result.

#### Scenario: Order-independent output
- **WHEN** the same restricted synthetic records are presented in two different orders
- **THEN** both runs return the same unordered lemma inventory and permitted source-level evidence only
- **AND** no forbidden data appears in any sink, even transiently

#### Scenario: Failure after an accepted lemma
- **WHEN** a later input fails with sentence text, a record ID and an offset in its exception message
- **THEN** the caller receives a bounded reason without the original message, cause, position, partial inventory or success report
- **AND** captured streams, reports and all temporary writes contain no prohibited evidence

### Requirement: Local inspection commands
On both launch paths Audit SHALL accept `source validate --manifest FILE` and `source explain --manifest FILE` for one local regular file. Both SHALL inspect declarations without opening the referenced artifact. The existing option-first RDF CLI, top-level help and version SHALL retain their behavior.

#### Scenario: Ready for processing
- **WHEN** validate reads the reviewed example with redistribution denied
- **THEN** it prints `VALID` and a newline to stdout, leaves stderr empty and exits 0 without implying authorization for every use

#### Scenario: Blocked baseline
- **WHEN** validate reads a structurally valid manifest with an unresolved layer, missing review or processing denied
- **THEN** it exits 1 with an empty stdout and the corresponding safe reason code on stderr

#### Scenario: Explain a policy
- **WHEN** explain reads a structurally valid declaration, including one blocked for processing
- **THEN** it exits 0 with empty stderr and a deterministic summary on stdout showing source ID, release, layer, language, effective decisions, field limits, excluded evidence and any blocking reason
- **AND** it omits free text, private paths and record data

#### Scenario: Invalid command or input
- **WHEN** either command receives missing, duplicate or extra arguments
- **THEN** it exits 2 with usage on stderr and no stdout
- **WHEN** syntax is correct but the file is unreadable, malformed or unsupported
- **THEN** it exits 1 with only a safe reason code on stderr and no stdout
