# Java style

## Indentation and line length

- Use tabs for indentation.
- Limit lines to 100 columns, counting each tab as four spaces.
- Exceed 100 columns only when wrapping the line would significantly reduce
  readability.

## Method declarations

When a method declaration exceeds 100 columns, including indentation, wrap it
as follows.

- Break immediately after the opening parenthesis.
- Indent each parameter line one tab beyond the declaration.
- Keep all parameters on one line if they fit within 100 columns. Otherwise,
  put exactly one parameter per line, starting with the first parameter.
- Start the closing parenthesis on a new line at the declaration's indentation.
  Keep the `throws` clause, if present, and the opening brace on that line
  when they fit.

```java
private void addWordToGluidMap(
	WordEntry entry, boolean newWord, boolean duplicateCheck
) throws Exception {
```

When the full parameter list exceeds 100 columns, use this layout.

```java
private void addWordToGluidMap(
	WordEntry entry,
	boolean newWord,
	boolean duplicateCheck,
	Map<Integer, List<WordEntry>> entriesByGrammarLabel
) throws Exception {
```

## Method calls

When a method call exceeds 100 columns, including indentation, wrap it
as follows.

- Break immediately after the opening parenthesis.
- Indent each argument line one tab beyond the call.
- Keep all arguments on one line if they fit within 100 columns. Otherwise,
  put exactly one argument per line, starting with the first argument.
- Start the closing parenthesis on a new line at the call's indentation.
  Keep the terminating semicolon, if present, on that line.

```java
dictionary.addWordToGluidMap(
	currentWordEntry, isNewWord, shouldCheckForDuplicates, entriesByGrammarLabel
);
```

When the full argument list exceeds 100 columns, use this layout.

```java
dictionary.addWordToGluidMap(
	currentWordEntry,
	isNewWord,
	importOptions.shouldCheckForDuplicates(),
	dictionaryIndexes.getEntriesByGrammarLabel()
);
```

## `if` statements

When an `if` header exceeds 100 columns, including indentation, wrap it
as follows.

- Break immediately after `if(`.
- Put each condition on its own line, indented one tab beyond the `if`.
- Keep each `&&` or `||` at the end of the preceding line.
- Put `) {` on a new line aligned with the `if`.

```java
	if(
		entry.lemmaId == otherEntry.lemmaId &&
		entry.grammLabelUid == otherEntry.grammLabelUid &&
		entry.word == otherEntry.word
	) {
```

## Imports

Follow Google Java Style for import organization.

- Put all static imports first in one group.
- Put all non-static imports in a single group, regardless of package.
- Sort the imported names within each group in ascending ASCII order.
- Separate the groups with exactly one blank line when both are present.
  Leave no blank lines within a group.
- Never use wildcard imports, including static wildcard imports.

```java
import static java.util.Collections.emptyList;
import static java.util.Objects.requireNonNull;

import java.util.List;
import org.example.Widget;
```
