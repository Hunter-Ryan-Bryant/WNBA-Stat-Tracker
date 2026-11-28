# Data converter: wehoop (ESPN) → canonical CSV

Builds [`backend/data/`](../../backend/data/), the real dataset the production image ships.

```bash
node tools/convert/wehoop.mjs                    # all seasons, 2022–2026
node tools/convert/wehoop.mjs --seasons 2026     # one season
node tools/convert/wehoop.mjs --refresh          # re-download instead of using .cache/
```

Node 24+, no dependencies. Downloads go to `.cache/` (gitignored).

## Source

Box scores, schedules and rosters from the [sportsdataverse-data releases](https://github.com/sportsdataverse/sportsdataverse-data/releases)
published by the [wehoop project](https://github.com/sportsdataverse/wehoop-wnba-data) (source:
ESPN; licence: CC BY 4.0). The attribution travels with the data in `leagues.csv` and appears in the
site footer.

## What it does

1. Keeps **regular-season** games, minus those that don't count toward stats or standings: the
   Commissioner's Cup final and the All-Star game (any game with a team not in `wnba-teams.csv`).
2. Sums each player's games with each team into a **stint**, numbered by first appearance, so a
   traded player gets one row per team. A game counts as played when the box score has minutes.
3. Derives **team records** from the team box scores, and `games_scheduled_regular` from the most
   games any team played.
4. **Cross-checks** before writing anything: each team's player points add up to its score, makes
   never exceed attempts, points equal `2·FGM + 3PM + FTM`, and the box scores cover the schedule.
   Any failure stops the run.

## Files kept in git

| File | Purpose |
|------|---------|
| `wnba-teams.csv` | Team names and conference per team, plus old abbreviations (`CONN` → `CON`). Checked against the Commissioner's Cup games, which are always intra-conference. Add new teams here. |
| `player-ids.csv` | ESPN athlete id → permanent player slug. Only ever appended to, so URLs stay stable. |
