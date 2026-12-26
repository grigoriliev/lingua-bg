## ADDED Requirements

### Requirement: Shared Maven plugin versions
Core and Audit SHALL declare matching stable versions of the Compiler, Enforcer, Javadoc and Site plugins in their independent POMs.

#### Scenario: Compare standalone builds
- **WHEN** a developer resolves the two module POMs independently with Maven 3.9.9 on JDK 17
- **THEN** each shared plugin resolves to the same version in both modules
- **AND** compilation still targets Java 11 for Core and Java 17 for Audit
