# 5. A canonical CSV format, validated before anything is written

Status: accepted

## Context
Data comes from outside sources whose formats change and differ. The app shouldn't depend on any
of them, and a bad file shouldn't leave the database half-updated.

## Decision
One documented CSV format (`docs/data-format.md`). Each source gets a converter outside the app
(`tools/convert`). The importer validates every file of a season first and reports every problem
by file, line and column; then it replaces the season in one transaction. Unchanged seasons are
skipped by checksum. Natural keys (league code, global player slug, team abbreviation, season
label) make re-imports idempotent. The dataset ships inside the Docker image and imports on
startup.

## Consequences
- Switching data sources means writing a converter, not changing the app.
- Deploys carry their data; there's no separate data-loading step. Prune (production only)
  removes anything a new dataset no longer contains.
