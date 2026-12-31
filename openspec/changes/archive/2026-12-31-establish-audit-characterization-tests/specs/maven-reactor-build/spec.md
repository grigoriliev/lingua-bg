# Spec Delta

## ADDED Requirements

### Requirement: Audit regression checks
The default Audit test phase SHALL run self-contained checks of exported Java contracts and local Turtle CLI behavior on JDK 25. Verification SHALL fail on a failed assertion or zero discovered Audit tests.

#### Scenario: Standalone and reactor coverage
- **GIVEN** normal build prerequisites and no external linguistic data
- **WHEN** a contributor verifies Audit alone with freshly installed Core, selects Audit with prerequisites or verifies the full reactor
- **THEN** Audit reports executed Java caller and CLI tests exercising both classpath and named-module launches
- **AND** the production Audit JAR excludes test classes and fixtures

#### Scenario: Missing tests
- **WHEN** no Audit tests are discovered even though Core tests pass
- **THEN** the selected reactor build fails in Audit

#### Scenario: Failing assertion
- **WHEN** an Audit assertion fails in standalone verification
- **THEN** Maven fails verification
