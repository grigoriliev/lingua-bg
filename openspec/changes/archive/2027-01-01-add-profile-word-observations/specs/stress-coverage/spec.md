# Spec Delta

## ADDED Requirements

### Requirement: Projected summary units
For reviewed TSV Audit SHALL count one record per logical row including each filtered header. For reviewed XML count one record per selected string.

#### Scenario: Mixed projections
- **WHEN** a reviewed TSV has a header and two rows selecting `кни́га` and a reviewed XML payload selects `вода́` and `град` from one entry
- **THEN** Java and the collection command report 2 payloads, 5 records, 1 header, 4 eligible, 3 marked, 1 unmarked, no other exclusions, multiple 0 and coverage `3/4`
- **AND** the same result holds if the XML payload contains an additional entry with no selected strings

#### Scenario: Empty selections and empty strings
- **WHEN** one reviewed XML payload yields arrays `[]` and `["","бял дом","ѝ"]`
- **THEN** records is 3 with one layout, one phrase, one standaloneGraveI and absent coverage
- **AND** a valid document with no matching record elements alone yields one payload, zero records and absent coverage

#### Scenario: Header-only TSV
- **WHEN** a single payload contains only the requested valid header
- **THEN** records and headers are both 1 and coverage is absent

#### Scenario: Existing direct formats
- **WHEN** the stress command receives direct format `tsv` or `xml`
- **THEN** the existing usage failure applies before access
