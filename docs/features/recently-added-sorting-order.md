# Recently Added Sorting Order Bug

## Description

Newly added songs appear at the bottom of the library when the **Recently Added** sort option is selected. The same songs appear in the expected position when using **Default** sorting.

## Expected Behaviour

Recently Added should display the newest additions first, followed by older additions in descending order.

## Actual Behaviour

Newly added songs are placed at the bottom of the Recently Added list.

## Acceptance Criteria

- Newly added songs appear at the top when sorting by Recently Added.
- Older songs follow in descending order of their addition date.
- The order remains correct after restarting the app.
- Default sorting behaviour remains unchanged.

## Investigation Notes

The cause is not yet confirmed. Investigate the Recently Added sort direction and the timestamp used to determine when a song was added. Do not assume either is the cause without reproducing the issue.
