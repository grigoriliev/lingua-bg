# Java style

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
