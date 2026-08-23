# Bank Organizer

## 1.1.5

- Retries bank widget reflow after tab switches before declaring a source slot unscrollable.
- Uses live item geometry without trusting a stale or undersized reported scroll-height maximum.
- Reports the exact slot, tab, bounds, viewport, and scroll values if scrolling still fails.

## 1.1.4

- Correctly maps the bank container's tab-first item ordering before planning and verifying moves.
- Treats plugin shutdown/restart interruptions as normal cancellation instead of reporting snapshot failures.
- Adds item and tab-count diagnostics if an existing-tab drag cannot be verified.

## 1.1.3

- Scrolls bank items into the actual bank viewport on the client thread before dragging.
- Treats a configured tab named `Junk` as the catch-all destination for newly discovered or unlisted items.
- Prevents repeated main-tab drag attempts against off-screen item widget bounds.

Organizes bank tabs using bank tab CSVs like https://runetags.com/

## Setup

Start with the bank open and your tabs marked as active with valid CSVs.

## Automatic farming tab

With **Learn farming tab from seeds** enabled, place at least one seed, spore, or
acorn in the real bank tab you want to use for Farming. The organizer will infer
that destination without a pasted CSV and move unassigned:

- seeds, spores, and acorns;
- clean and grimy herbs;
- saplings and seedlings;
- compost and common farming tools.

If seeds exist in more than one real bank tab, the tab containing the most seed
stacks wins, with the lower tab number breaking a tie. Manual CSV assignments
always take priority over automatic farming classification.
