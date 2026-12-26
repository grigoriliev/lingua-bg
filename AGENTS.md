# Working on Lingua-BG

Read README.md, ARCHITECTURE.md, DEVELOPMENT.md, openspec/config.yaml and the relevant specs and active changes before editing. Check git status and preserve local work. Verify behavior in the source and use Git for rationale.

Use OpenSpec for changes to behavior, public APIs, data formats, module boundaries, dependencies or build contracts. Investigations and documentation-only corrections need no artificial change. Follow the workflow in DEVELOPMENT.md. Propose, specify, design and plan before implementation. Verify scenarios and update documentation before syncing and archiving.

Keep Core and Audit targets distinct. Review JPMS exports, UID encoding, lemma order, serialization, stream ownership and CLI output where affected. Run the applicable Maven and smoke checks. Report empty test phases and environmental failures explicitly.

## Code style

Read and follow [JAVA_STYLE.md](JAVA_STYLE.md) when writing or editing Java code.

## Commit messages

Follow the [Conventional Commits guidance](README.md#commit-messages) for
every new commit. Use `type(scope): description` or `type: description`
when no scope fits. Use `docs` for documentation changes.
