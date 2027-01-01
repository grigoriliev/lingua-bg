# Spec Delta

## MODIFIED Requirements

### Requirement: Independent comparison inputs
Audit SHALL accept on each side a caller-authorized direct file with explicit language and role or a reviewed collection with its own root. Require `bg` and one role per side, `form` or `lemma`. Use the word-observations selection and decoding rules for text lines, Hunspell words and, only in reviewed collections, TSV columns and XML texts, with the declared role as sole target. Different roles require an explicit ordered A-to-B mapping that uses A's role as common role.

#### Scenario: Mixed sources
- **WHEN** a direct Bulgarian text ZIP and a reviewed dictionary collection select different member chains
- **THEN** each uses its own settings, including every matching leaf and excluding flags, morphology and headers from the vocabulary

#### Scenario: Role mismatch
- **WHEN** A contains forms and B contains lemmas without a matching mapping
- **THEN** comparison fails with INCOMPATIBLE_ROLE before artifact access
- **WHEN** the caller supplies `form=lemma`
- **THEN** both sides group as forms while each review still applies to its original target

#### Scenario: Unsupported collection
- **WHEN** an input declares another language, mixed roles within a side, extra targets or an unsupported selector
- **THEN** comparison fails with BINDING_MISMATCH before artifact access

#### Scenario: Repeated rows and repeated elements
- **WHEN** reviewed A selects two TSV rows with form `кни́га` and different unselected POS tags after a header and reviewed B selects `книга` and `вода́` from one XML entry as forms
- **THEN** A has one header, coverage 2/2 and one marked key with pattern [1] counted twice, and B has coverage 1/2 and two keys
- **AND** A to B has one UNMARKED_ONLY decision and B to A has one ABSENT decision for вода, identically in all three modes

#### Scenario: Mixed formats under a role mapping
- **WHEN** reviewed A combines text and TSV forms and reviewed B selects XML lemmas
- **THEN** a `form=lemma` mapping permits comparison under the original field grants and omission fails with INCOMPATIBLE_ROLE before artifact access
- **AND** direct TSV and XML remain unsupported

#### Scenario: Evidence limits across formats
- **WHEN** a reviewed XML input permits all required operations except record positions
- **THEN** aggregate and TSV comparisons can proceed with summary provenance
- **AND** JSON Lines fails with EVIDENCE_FORBIDDEN before any artifact access or output creation
