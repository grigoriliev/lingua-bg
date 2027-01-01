# Spec Delta

## MODIFIED Requirements

### Requirement: Audit regression checks
The default Audit test phase SHALL run self-contained checks of exported Java contracts, local source verification, stress coverage and local Turtle CLI behavior on JDK 25. Verification SHALL fail on a failed assertion or zero discovered Audit tests.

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

#### Scenario: Stress coverage from matching modules
- **WHEN** standalone or reactor Audit verification runs with matching Core and Interchange on JDK 25
- **THEN** external Java callers and CLI tests exercise direct and reviewed stress counts on the classpath and module path
- **AND** Audit requires Core and Interchange without re-exporting either dependency or adding exported packages
- **AND** a named caller requiring only Audit can count marked forms
