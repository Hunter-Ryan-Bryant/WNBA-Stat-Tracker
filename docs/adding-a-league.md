# Adding a league or a sport

The app was built so that adding a league is a data change, and adding a sport is one module plus
its migrations, with no changes to the core, the API or the shared frontend components.

## A. Another basketball league (no code changes)

Say you want to add a hypothetical league with code `xbl`.

1. **Get the data into the canonical format** ([data-format.md](data-format.md)). Write a
   converter for your source, in the style of [tools/convert/wehoop.mjs](../tools/convert/wehoop.mjs),
   that produces:

   ```
   xbl/conferences.csv                    (optional)
   xbl/seasons/2025/season.csv
   xbl/seasons/2025/teams.csv
   xbl/seasons/2025/players.csv
   xbl/seasons/2025/player_stats.csv      (one row per stint, basketball stat columns)
   ```

   **Player slugs are global.** If a player already exists in another league (e.g. a WNBA player
   who also plays in `xbl`), use the **same** slug, and they get one profile with a section per
   league. Keep your source-id → slug map in the converter, as `player-ids.csv` does.

2. **Register the league** with a row in `leagues.csv`:

   ```csv
   code,name,sport,country,season_types,is_default,attribution,attribution_url
   wnba,WNBA,basketball,USA,REGULAR,true,Stats from ESPN via the wehoop project (CC BY 4.0),https://github.com/sportsdataverse/wehoop-wnba-data
   xbl,Example Basketball League,basketball,,REGULAR,false,Stats from Example Source,https://example.org
   ```

3. **Import it.** Locally: `./mvnw spring-boot:run` with `APP_IMPORT_LOCATION` pointing at the
   dataset. In production, put the files in `backend/data/` and deploy; the image imports them on
   startup.

What you get automatically:

- the league appears in `/api/v1/leagues`, and a league switcher appears in the site header;
- `/xbl`, `/xbl/stats`, `/xbl/teams`, `/xbl/standings` and `/xbl/compare` work;
- shared players' profiles show both leagues, and career totals are kept per league.

Qualifying minimums for leaderboards (`app.basketball.qualifiers.*`) are shared by all basketball
leagues today. If a league needs different ones, that's the place to add a per-league override.

## B. A new sport

Say soccer, with code `soccer`. The working model to copy is
[FakeSportModuleTest](../backend/src/test/java/com/hunterbryant/wnbastats/sport/FakeSportModuleTest.java),
which plugs a made-up goals-based sport into the unchanged core.

1. **Migrations** (`backend/src/main/resources/db/migration/`):
   - `V{n}__soccer_stats.sql`: a typed stat table keyed by stint, like `bb_stint_stats`
     (`stint_id` primary key, references `player_stint` with `ON DELETE CASCADE`), with CHECK
     constraints for what must always hold.
   - `V{n+1}__soccer_views.sql`: per-stint, per-season and career views that add derived stats
     (goals per 90, shot accuracy, ...), following `V3__basketball_views.sql`.

2. **The module**, in a new package `com.hunterbryant.wnbastats.sport.soccer`. It must not import
   anything from `sport.basketball` (an ArchUnit rule checks this):
   - a `@Component` implementing `SportModule`;
   - `statFields()` describes every stat: key, label, abbreviation, kind (`COUNT`, `DECIMAL`,
     `PER_GAME`, `PERCENTAGE`), group, and whether higher is better;
   - `statColumns()` / `parseStats()` / `saveStats()` define and import the extra
     `player_stats.csv` columns;
   - `queryStatLines()` / `playerSeasons()` / `playerCareer()` read the views, sorting and paging
     in SQL;
   - `standingsColumns()` / `rankStandings()` define the table, e.g. 3 points for a win and 1 for
     a draw, using the `ties` column in `teams.csv`.

3. **Document** the sport's CSV columns in a "Sport: soccer" section of
   [data-format.md](data-format.md).

4. **Frontend (optional).** Everything renders from field metadata already. To offer named column
   sets (like basketball's Per game / Totals / Shooting), add `frontend/src/sports/soccer.ts` and
   register it in `src/sports/index.ts`. Without it, tables show one "All stats" view.

5. **Test:** a module unit test for parsing and standings rules, an integration test like
   `FakeSportModuleTest` against a small fixture league, and `./mvnw verify` (the ArchUnit rules
   and the OpenAPI contract test run there too).

At startup, `LeagueSportValidator` refuses to start if any league in the database names a sport
with no module, so a missing module fails fast rather than at the first request.
