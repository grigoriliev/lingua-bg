## MODIFIED Requirements

### Requirement: Repository reactor
The repository SHALL build the selected modules on JDK 21 using matching reactor dependencies and preserve the java-compatibility requirements.

#### Scenario: Full build without installed Core
- **WHEN** a developer runs `mvn clean verify` at the root with compatible Simplicity and other external dependencies available but no installed Core
- **THEN** Maven builds Core before Audit and produces both JARs without installing Core

#### Scenario: Audit with prerequisites
- **WHEN** a developer runs `mvn -pl lingua-bg-audit -am clean verify` with an outdated local Core snapshot of the same version
- **THEN** Audit uses the Core built from this checkout

#### Scenario: Core alone
- **WHEN** a developer runs `mvn -pl lingua-bg-core clean verify`
- **THEN** Maven verifies Core without building Audit

### Requirement: Core regression checks
The default Core test phase SHALL run dictionary lookup and ordering, grammatical encoding and persistence checks and report known-defect cases separately from contract cases.

#### Scenario: Reactor and standalone verification
- **WHEN** a contributor runs root verification or standalone Core verification on JDK 21 with dependencies available
- **THEN** Core reports executed tests for each area including separately identifiable known-defect cases
- **AND** a failing assertion fails verification

#### Scenario: Self-contained downstream examples
- **GIVEN** normal build dependencies are available without a BGLangTools checkout or external dictionary files
- **WHEN** Core tests run
- **THEN** generated-form ordering, ambiguous text round trips and BTB resource checks execute using only project fixtures or in-memory inputs

#### Scenario: Missing tests
- **WHEN** the default Core test phase discovers zero tests
- **THEN** the build fails

### Requirement: Shared Maven plugin versions
Core and Audit SHALL declare matching stable versions of the Compiler, Enforcer, Javadoc and Site plugins in their independent POMs.

#### Scenario: Compare standalone builds
- **WHEN** a developer resolves the two module POMs independently with Maven 3.9.9 on JDK 21
- **THEN** each shared plugin resolves to the same version in both modules
- **AND** compilation still targets Java 11 for Core and Java 21 for Audit
