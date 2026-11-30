# Architecture

## The pieces

```mermaid
flowchart TB
  browser[Browser] --> site[Static site on CDN<br/>React SPA]
  site -->|HTTPS, CORS, typed client| api
  subgraph api [API container: Spring Boot]
    direction TB
    web[Controllers + ProblemDetail errors<br/>ETag / Cache-Control]
    services[Core services<br/>league · season · team · player · standings · stats · compare]
    registry[SportRegistry]
    bb[sport/basketball<br/>BasketballModule]
    importer[Importer<br/>catalog → seasons → prune]
    web --> services --> registry --> bb
    importer --> services
  end
  api --> db[(PostgreSQL<br/>core tables · bb_stint_stats · v_bb_* views)]
  data[(/app/data<br/>canonical CSV)] --> importer
```

- **Frontend:** a static single-page app. It knows the API only through the TypeScript client
  generated from `api/openapi.json`.
- **API:** one Spring Boot service, shipped as a GraalVM native executable so it starts in seconds
  on a small host (development and tests use the JVM). On startup it runs Flyway migrations,
  imports the CSV dataset baked into its image (skipping unchanged seasons by checksum), then
  serves a read-only REST API.
- **Database:** PostgreSQL. Tables hold facts (leagues, seasons, teams, players, stints, box-score
  totals); views hold everything derived from them.

## Core and sport modules

The core models what every team sport shares: leagues, seasons and season types, conferences,
teams and their seasons, win-loss(-tie) records, global players, and **stints** (one player's
time with one team in one season). It knows nothing about points, goals or rebounds.

Each sport is a module implementing `SportModule` (`backend/.../sport/SportModule.java`):

| Responsibility | Methods |
|----------------|---------|
| Describe the sport | `sportCode`, `displayName`, `positions`, `statFields`, `standingsColumns`, `defaultSortKey`, `leaderStatKeys` |
| Import | `statColumns`, `parseStats`, `saveStats` (its own typed stat table) |
| Query | `queryStatLines` (leaderboards and tables, sorted and paged in SQL), `playerSeasons`, `playerCareer` |
| Standings | `rankStandings` (ordering rules and columns, e.g. games behind) |

Stat values cross the boundary as `Map<String, Number>` keyed by field, described by
`StatFieldDescriptor` (label, abbreviation, kind, group, whether higher is better). The API
passes these through unchanged, and the frontend renders tables, leader cards, comparisons and
charts from the metadata.

ArchUnit enforces the boundary (`ArchitectureTest`):

- core packages never depend on `sport.*` implementations;
- sport modules never depend on each other;
- the importer never depends on the web layer;
- controllers never return entities.

`FakeSportModuleTest` registers a made-up sport with one extra bean and checks that the
unchanged core serves its stats, leaderboards, standings, team pages and profiles.

## Storage: totals in tables, everything else in views

`bb_stint_stats` stores one row of box-score **totals** per stint, with CHECK constraints
(made ≤ attempted, points = 2·FGM + 3PM + FTM, ...). Postgres views derive the rest:

| View | One row per | Adds |
|------|-------------|------|
| `v_bb_player_stint` | stint | per-game averages, FG%, 3P%, FT%, eFG%, TS% |
| `v_bb_player_season` | player, season, season type | stints summed (traded players), teams in order |
| `v_bb_player_career` | player, league, season type | seasons summed; never mixes leagues |

Percentages come from summed makes and attempts, never from averaging percentages, and are null
when there were no attempts. Because the derived columns are real columns, the API sorts and
pages on them in SQL, so a PPG leaderboard is correct on page 3. The views are mapped to
read-only entities that share one column mapping.

## The data pipeline

```mermaid
flowchart LR
  espn[(ESPN box scores<br/>via wehoop)] -->|tools/convert/wehoop.mjs| csv[(canonical CSV)]
  sample[tools/sample-data/generate.mjs] --> scsv[(sample CSV)]
  csv --> imp[Importer]
  scsv --> imp
  imp -->|one transaction per season| db[(Postgres)]
```

1. **Convert.** Each source gets a converter that writes the canonical format
   ([data-format.md](data-format.md)). The wehoop converter sums per-game rows into stints,
   derives records, drops games that don't count, and cross-checks totals before writing.
2. **Validate.** The importer parses every file of a season and collects every problem (file,
   line, column) before touching the database. A season with any problem is skipped whole.
3. **Write.** Each season is replaced atomically: upsert season, teams and players, delete the
   season's stints (stat rows cascade), insert the new ones, and record a checksum so unchanged
   seasons are skipped next time. Player bios merge: a blank never erases a known value.
4. **Prune** (production only). After a complete, clean import, delete leagues, seasons, teams
   and players the dataset no longer contains.

## The API

- League-scoped resources under `/api/v1/leagues/{league}/...`; players are global
  (`/api/v1/players/{slug}`) because one person can play in several leagues.
- Errors are RFC 9457 problem details. Bad parameters list every problem in `errors[]`.
- Every response property is present (nulls included), and nullable fields are marked in the
  OpenAPI spec, so the generated TypeScript types are exact.
- Responses get an ETag and `Cache-Control: max-age=300, public`; data only changes on deploy.

## The frontend

- **Routing:** `/:league/...` for league pages (home, stats, teams, team, standings, compare),
  `/players` and `/players/:slug` for global pages. `/` redirects to the API's default league.
- **Data:** TanStack Query with one query definition per endpoint (`src/api/queries.ts`). Retries
  back off for network errors and 5xx, which covers the free host's cold start, and never retry a
  4xx.
- **Rendering by metadata:** `StatTable`, leader cards, standings, the compare table and charts
  take their columns, labels and number formats from field metadata. The only sport-specific
  frontend code is a list of column presets (`src/sports/basketball.ts`).
- **State in the URL:** filters, sort, page and view are search parameters.
- **Code splitting:** pages with charts load Recharts on demand.
