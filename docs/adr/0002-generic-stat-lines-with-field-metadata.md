# 2. Generic stat lines described by field metadata

Status: accepted

## Context
With sports as plug-ins, API responses and UI components can't hard-code basketball fields
without defeating the design.

## Decision
Stat values travel as `stats: {key: number | null}` maps. `/stats/fields` describes each key
(label, abbreviation, kind, group, sortable, higher-is-better), along with the sport's positions,
default sort, featured leader stats and standings columns. The frontend renders tables, leader
cards, comparisons and charts from this metadata; the only sport-specific frontend code is
optional column presets.

## Consequences
- One API shape and one set of components serve every sport.
- Stat keys aren't checked by the TypeScript compiler; instead the API validates sort keys and stat
  lists and answers unknown ones with a 400 problem detail.
