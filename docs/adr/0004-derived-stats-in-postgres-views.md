# 4. Compute derived stats in Postgres views

Status: accepted

## Context
Leaderboards sort by averages and percentages (PPG, FG%, TS%) and are paginated. Computing them
in Java after fetching would break pagination or force loading everything.

## Decision
Store box-score totals only. Postgres views compute per-game averages and percentages from summed
makes and attempts (null when there are no attempts), at stint, season and career level. Read-only
JPA entities map the views, and queries sort and page on the derived columns in SQL.

## Consequences
- Sorting and paging are correct and cheap; the derived numbers can never disagree with the totals.
- Formula changes are migrations. Rounding happens only for display; sorting uses exact values.
