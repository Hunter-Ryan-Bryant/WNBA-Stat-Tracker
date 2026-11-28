# 3. Store per-team stints, never season-total rows

Status: accepted

## Context
Sources often include a "TOT" row for traded players alongside their per-team rows. Storing both
invites double counting and disagreement between them.

## Decision
Store only stints: one row per player per team per season (and season type), numbered by first
appearance. Season and career lines are always computed by summing stints. The importer rejects
`team = TOT` rows.

## Consequences
- A traded player's season is correct by construction, and team rosters show only that team's
  stint.
- Every season-level query aggregates, handled once in the views.
