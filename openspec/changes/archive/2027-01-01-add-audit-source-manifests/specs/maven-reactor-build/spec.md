## MODIFIED Requirements

### Requirement: Repository reactor
The repository SHALL build the selected modules on JDK 25 using matching reactor dependencies and preserve the java-compatibility requirements.

#### Scenario: Full build without installed Core
- **WHEN** a developer runs `mvn clean verify` at the root with compatible Simplicity and other external dependencies available but neither Core nor Interchange installed
- **THEN** Maven builds Core and Interchange before Audit and produces Core, Audit and Interchange JARs without installing Core or Interchange

#### Scenario: Audit with prerequisites
- **WHEN** a developer runs `mvn -pl lingua-bg-audit -am clean verify` with outdated local Core and Interchange snapshots of the same versions
- **THEN** Audit uses both Core and Interchange built from this checkout

#### Scenario: Core alone
- **WHEN** a developer runs `mvn -pl lingua-bg-core clean verify`
- **THEN** Maven verifies Core without building Audit or Interchange

#### Scenario: Interchange alone
- **WHEN** a developer runs `mvn -pl lingua-bg-interchange -am clean verify` with its external dependencies available
- **THEN** Maven verifies Interchange without building or resolving Core or Audit

### Requirement: Independent modules
All three module POMs SHALL remain buildable without resolving the aggregator as a parent.

#### Scenario: Separate builds
- **WHEN** a developer installs Core and Interchange through their own POMs and verifies Audit through its own POM with external dependencies available
- **THEN** all three builds succeed without an installed aggregator

#### Scenario: Standalone Interchange
- **WHEN** a developer runs `mvn -f lingua-bg-interchange/pom.xml clean verify` with its external dependencies available
- **THEN** verification succeeds without installed aggregator, Core, Audit or Simplicity artifacts

### Requirement: Audit regression checks
The default Audit test phase SHALL run self-contained checks of exported Java contracts, local source verification and local Turtle CLI behavior on JDK 25. Verification SHALL fail on a failed assertion or zero discovered Audit tests.

#### Scenario: Standalone and reactor coverage
- **GIVEN** normal build prerequisites and no external linguistic data
- **WHEN** a contributor verifies Audit alone with freshly installed Core and Interchange, selects Audit with prerequisites or verifies the full reactor
- **THEN** Audit reports executed Java caller and CLI tests exercising both classpath and named-module launches
- **AND** the production Audit JAR excludes test classes and fixtures

#### Scenario: Missing tests
- **WHEN** no Audit tests are discovered even though Core tests pass
- **THEN** the selected reactor build fails in Audit

#### Scenario: Failing assertion
- **WHEN** an Audit assertion fails in standalone verification
- **THEN** Maven fails verification
