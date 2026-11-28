# Import data format (v1)

The app loads all of its data from CSV files in one canonical format. Any source (a stats
site's export, an API dump, a spreadsheet) is converted into this format first, so the app
never depends on one provider's column names or layout.

The importer validates **everything** before writing **anything**. Every problem is reported
with its file, line and column, and a season with any problem is skipped as a whole.

## General rules

- UTF-8, comma-separated, first row is a header. A byte-order mark is tolerated.
- Columns are matched **by name**, so their order doesn't matter. Unknown columns are ignored.
- Blank cells mean "not known" and are treated the same as an absent optional column.
- Values are trimmed. Quote values that contain commas: `"Wilson, A'ja"`.
- Blank lines are skipped. Line numbers in error messages still count them.
- Dates are ISO-8601: `1996-08-08`.

## Directory layout

```
leagues.csv
{league}/conferences.csv                    optional
{league}/seasons/{season}/season.csv
{league}/seasons/{season}/teams.csv
{league}/seasons/{season}/players.csv
{league}/seasons/{season}/player_stats.csv
```

`{league}` is a league code from `leagues.csv`. `{season}` is the season label, which must
match the `label` inside `season.csv`.

## Identifiers

| Thing | Key | Format | Scope |
|-------|-----|--------|-------|
| League | `code` | lowercase slug, e.g. `wnba` | global |
| Team | `team` | 2–8 uppercase letters/digits, e.g. `LVA` | per league |
| Conference | `code` | 2–8 uppercase letters/digits, e.g. `WEST` | per league |
| Season | `label` | e.g. `2025`, or `2025-26` for seasons spanning two years | per league |
| Player | `player_id` | lowercase slug, e.g. `aja-wilson` | **global**: the same person in two leagues uses the same slug |

Slugs are permanent: they appear in public URLs, and renaming one creates a new player. Keep
the mapping from each source's player IDs to slugs in the converter, so a player keeps the
same slug across seasons and leagues.

## Files

### `leagues.csv`

| Column | Required | Notes |
|--------|----------|-------|
| `code` | yes | lowercase slug, unique |
| `name` | yes | display name |
| `sport` | yes | must match a registered sport module (v1: `basketball`) |
| `country` | no | |
| `season_types` | no | `\|`-separated list; default `REGULAR`. v1 accepts only `REGULAR` |
| `is_default` | no | `true` for the league the site opens on; at most one |
| `attribution` | no | credit for the data source, shown with the league's stats (≤ 300 characters) |
| `attribution_url` | no | link for the credit; must be an `http(s)://` URL |

Leagues and conferences are upserted. An import never deletes them, because historical data
refers to them; to remove what a dataset no longer contains, see `app.import.prune` below.

### `{league}/conferences.csv` (optional)

| Column | Required | Notes |
|--------|----------|-------|
| `code` | yes | e.g. `EAST` |
| `name` | yes | e.g. `Eastern Conference` |

If a league has conferences, every team row must name one. If it has none, leave the
`conference` column blank or omit it.

### `season.csv`

Exactly one row.

| Column | Required | Notes |
|--------|----------|-------|
| `label` | yes | must equal the directory name |
| `start_year` | yes | calendar year the season starts; used for ordering |
| `games_scheduled_regular` | no | regular-season games per team; team records may not exceed it |

### `teams.csv`

One row per team per season type.

| Column | Required | Notes |
|--------|----------|-------|
| `team` | yes | abbreviation |
| `city` | yes | |
| `name` | yes | nickname, e.g. `Aces` |
| `conference` | if the league has conferences | conference code for this season (leagues realign) |
| `wins`, `losses` | yes | ≥ 0 |
| `ties` | no | for sports with draws |
| `season_type` | no | default `REGULAR` |

A team left out of a later version of the file is removed from that season, but not from the
league or from other seasons.

### `players.csv`

One row per player appearing in the season.

| Column | Required | Notes |
|--------|----------|-------|
| `player_id` | yes | global slug |
| `display_name` | yes | e.g. `A'ja Wilson` |
| `first_name`, `last_name` | no | |
| `height_in` | no | inches, 48–100 |
| `birth_date` | no | ISO date |
| `college`, `country` | no | |

Bio merge rule: a non-blank value replaces the stored one, and a blank never erases a stored
value. So a league whose source lacks bios can't wipe out bios from another league.

### `player_stats.csv`

One row per **stint**: one player's time with one team in the season. A player traded
mid-season has one row per team, numbered with `stint` in chronological order.
**Season-total rows (`team = TOT`) are rejected**: totals are always computed from the stints.

Core columns:

| Column | Required | Notes |
|--------|----------|-------|
| `player_id` | yes | must appear in `players.csv` |
| `team` | yes | must appear in `teams.csv` for the same season type |
| `stint` | no | 1, 2, ... (default 1); unique per player and season type |
| `position` | no | must be valid for the sport (see below) |
| `g` | yes | games played, ≥ 0 |
| `gs` | no | games started, 0 to `g` |
| `season_type` | no | default `REGULAR` |

The rest of the columns depend on the league's sport.

## Sport: basketball

Positions: `G`, `F`, `C`, `G-F`, `F-G`, `F-C`, `C-F`.

Stat columns (all required, totals for the stint, never per-game):

| Column | Meaning | Checks |
|--------|---------|--------|
| `min` | minutes played (decimal) | ≥ 0 and ≤ 65 × `g` |
| `pts` | points | must equal `2*fgm + fg3m + ftm` |
| `oreb`, `dreb` | offensive / defensive rebounds | ≥ 0 (total rebounds are derived) |
| `ast`, `stl`, `blk`, `tov`, `pf` | assists, steals, blocks, turnovers, personal fouls | ≥ 0 |
| `fgm`, `fga` | field goals made / attempted (including threes) | `fgm ≤ fga` |
| `fg3m`, `fg3a` | three-pointers made / attempted | `fg3m ≤ fg3a`, `fg3m ≤ fgm`, `fg3a ≤ fga` |
| `ftm`, `fta` | free throws made / attempted | `ftm ≤ fta` |

Per-game averages and percentages (PPG, FG%, TS%, ...) are not imported. They are
calculated from these totals in the database, so they can never disagree with them.

Example:

```csv
player_id,team,stint,position,g,gs,min,pts,oreb,dreb,ast,stl,blk,tov,pf,fgm,fga,fg3m,fg3a,ftm,fta
jane-doe,LVA,1,G,20,20,640.5,312,10,60,95,25,4,48,40,110,245,32,90,60,70
jane-doe,SEA,2,G,18,15,520.0,240,8,51,80,22,3,40,35,86,198,25,75,43,50
```

## Running an import

The import runs at startup when `app.import.enabled=true`. Unchanged seasons are skipped by
checksum, so restarts are cheap.

```bash
# Dev profile: imports backend/sample-data/ (fictional) automatically
./mvnw spring-boot:run

# Dev profile on the real dataset instead (backend/data/)
APP_IMPORT_LOCATION=file:./data/ ./mvnw spring-boot:run

# One-off CLI run against a directory, re-importing even unchanged seasons, then exit
java -jar app.jar --app.import.enabled=true --app.import.location=file:/path/to/data/ \
  --app.import.force=true --app.import.exit-after=true
```

| Property | Default | Meaning |
|----------|---------|---------|
| `app.import.enabled` | `false` (`true` in `dev`) | import on startup |
| `app.import.location` | `classpath:data/` | import root (`classpath:` or `file:`) |
| `app.import.leagues` | all | comma-separated league codes |
| `app.import.seasons` | all | comma-separated season labels |
| `app.import.force` | `false` | re-import unchanged seasons |
| `app.import.exit-after` | `false` | exit when done (exit code 1 on any failure) |
| `app.import.fail-on-error` | `true` | stop startup if any season fails |
| `app.import.prune` | `false` (`true` in `prod`) | afterwards, delete leagues, seasons, teams and players the dataset no longer contains |

**Prune** makes the database match the dataset exactly, e.g. when a deployment switches from the
sample data to real data. It deletes leagues missing from `leagues.csv`, seasons with no directory,
and teams and players left with no seasons or stints. For safety it only runs after a complete,
clean import of every league and season: never after a failure, or when `leagues`/`seasons`
filters are set.

## Adding a sport

A new sport defines its own stat columns. Its module's `statColumns()` and `parseStats()`
decide what `player_stats.csv` contains beyond the core columns above. Document them in a new
"Sport: …" section here.
