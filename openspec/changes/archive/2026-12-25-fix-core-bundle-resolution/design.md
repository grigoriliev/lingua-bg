# Design

## Context

The JDK checks the caller's access even when Simplicity specifies Core as the target module.

## Goals / Non-Goals

Keep Core resources private and support Java 11 and 17. Preserve locale selection, bundle names and dictionary semantics. Leave Audit and module descriptors unchanged.

## Decisions

Pass `super(ResourceBundle::getBundle)` from Core's private I18n constructor as documented by Simplicity. The method reference originates in Core and Simplicity reuses it during locale changes. A protected override duplicates the resolver hook. Qualified opens would grant extra access.

## Risks / Trade-offs

The existing 0.1.0-SNAPSHOT coordinates can resolve an older binary lacking the constructor. Refresh Simplicity before building and running. Verify caller-sensitive resolution using packaged JARs on both JDKs. If necessary use a Core-local lambda with the explicit Core module.
