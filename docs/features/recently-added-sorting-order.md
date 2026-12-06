# Recently Added Sorting Order Bug

**Goal:** Make the Recently Added view consistently show the newest library additions first.

**Requirements:** Sort by the actual library-added timestamp in descending order; keep ordering stable after refresh and app restart; apply the same rule to additions from every supported source.

**Constraints:** Reproduce before changing the sort implementation. Do not assume the cause is sort direction or timestamp selection; preserve Default sorting and all other sort modes.
