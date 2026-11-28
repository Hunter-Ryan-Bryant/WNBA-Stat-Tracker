# 8. ESPN data via the wehoop project as the data source

Status: accepted

## Context
The site needs real WNBA regular-season statistics for 2022–2026 that can be redistributed in a
public repository and on a public site. We considered three options. Basketball-Reference's terms
forbid automated access and building a competing database. WNBA.com has no clear terms for
reuse. The wehoop project (sportsdataverse) publishes ESPN box scores as CSV under CC BY 4.0.

## Decision
Use wehoop's published ESPN box scores, schedules and rosters, converted by
`tools/convert/wehoop.mjs`. The converter excludes games that don't count (Commissioner's Cup
final, All-Star), sums per-game rows into stints, and cross-checks totals before writing. The
attribution travels with the data in `leagues.csv`, and the site footer shows it. The project
owner made this choice after reviewing the sources' terms.

## Consequences
- The dataset is reproducible from public files with one command.
- The data is only as accurate as ESPN's box scores; the converter's cross-checks catch internal
  inconsistencies, not source errors. Player bios exist only for players on 2024–2026 rosters.
