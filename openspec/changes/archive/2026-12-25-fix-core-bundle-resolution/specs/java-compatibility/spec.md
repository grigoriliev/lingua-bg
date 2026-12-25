# Spec Delta

## ADDED Requirements

### Requirement: Core resolves packaged resource bundles
Core SHALL load its errors, labels and messages on the classpath and module path on Java 11 and 17 with compatible Simplicity while keeping its resource package closed and requiring no access overrides.

#### Scenario: Initialize grammar labels
- **WHEN** a consumer converts Ncfs using BTBUtils and inserts книга as a lemma
- **THEN** initialization succeeds and lookup returns the stored lemma

#### Scenario: Reload with fallback
- **WHEN** a consumer changes the locale from en_US to bg_BG with only root bundles packaged
- **THEN** all three bundles reload successfully and WordEntry.lemma retains its root label
