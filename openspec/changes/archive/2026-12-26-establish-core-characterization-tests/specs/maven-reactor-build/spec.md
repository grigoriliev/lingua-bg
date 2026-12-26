## ADDED Requirements

### Requirement: Core regression checks
The default Core test phase SHALL run dictionary lookup and ordering, grammatical encoding and persistence checks and report known-defect cases separately from contract cases.

#### Scenario: Reactor and standalone verification
- **WHEN** a contributor runs root verification or standalone Core verification on JDK 17 with dependencies available
- **THEN** Core reports executed tests for each area including separately identifiable known-defect cases
- **AND** a failing assertion fails verification

#### Scenario: Self-contained downstream examples
- **GIVEN** normal build dependencies are available without a BGLangTools checkout or external dictionary files
- **WHEN** Core tests run
- **THEN** generated-form ordering, ambiguous text round trips and BTB resource checks execute using only project fixtures or in-memory inputs

#### Scenario: Missing tests
- **WHEN** the default Core test phase discovers zero tests
- **THEN** the build fails
