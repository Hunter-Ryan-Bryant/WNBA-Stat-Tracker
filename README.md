# WNBA Stats

[![CI](https://github.com/Hunter-Ryan-Bryant/WNBA-Stat-Tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/Hunter-Ryan-Bryant/WNBA-Stat-Tracker/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A full-stack sports statistics site for the WNBA, 2022–2026: sortable leaderboards, player
profiles with season-by-season trends, teams and standings, and side-by-side player comparisons.

**Live site: [wnba-stats-web.onrender.com](https://wnba-stats-web.onrender.com)** · API docs:
[wnba-stats-api.onrender.com](https://wnba-stats-api.onrender.com)

> The demo runs on free hosting that sleeps when idle. The first visit after a quiet spell
> wakes the API, which takes about 15 seconds; the site says so while it waits.

![Home page: league leaders for the 2026 season](docs/images/home.png)

| Player stats | Player profile | Compare players | Team (dark mode) |
|---|---|---|---|
| ![Sortable stats table](docs/images/stats.png) | ![Player profile with trend chart](docs/images/player.png) | ![Three players compared over their careers](docs/images/compare.png) | ![Team page in dark mode](docs/images/team-dark.png) |

## Features

- **Leaderboards and a full stats table:** sort by any stat (per-game averages, totals,
  shooting percentages, true shooting), filter by season, team and position, switch to career
  numbers, and apply qualifying minimums. All filtering, sorting and paging happens in SQL.
- **Player profiles:** bio, every season with per-team splits for traded players, a career line
  labelled with the seasons it covers, and a trend chart for any stat.
- **Teams and standings:** records, standings placement, rosters with stats, and win percentage
  across seasons.
- **Compare:** two to four players for one season or their careers, with the best value in each
  row marked (and "lower is better" respected for stats like turnovers).
- **Shareable views:** every filter, sort and page lives in the URL.

## How it works

```mermaid
flowchart LR
  subgraph data [Data pipeline]
    src[(wehoop / ESPN<br/>box scores)] --> conv[tools/convert<br/>wehoop.mjs]
    conv --> csv[(canonical CSV<br/>backend/data)]
  end
  subgraph api [API: Spring Boot]
    imp[Importer<br/>validate, then write] --> core[Core<br/>leagues · seasons · teams · players · stints]
    core <--> spi{{SportModule SPI}}
    spi --- bb[Basketball module]
    rest[REST API /api/v1<br/>OpenAPI contract] --> core
  end
  csv --> imp
  core --> pg[(PostgreSQL<br/>totals + derived-stat views)]
  web[React SPA<br/>static site] -->|typed client| rest
```

- **One canonical data format.** A converter turns the source's per-game box scores into season
  stints in a documented CSV format; the API imports it on startup, validating everything before
  writing anything. Nothing in the app depends on one provider's column names.
- **Sports are plug-ins.** The core knows nothing about basketball. Each sport implements one
  interface and describes its stats with metadata (`/stats/fields`); the API and the frontend
  render any sport from that. A test registers a made-up second sport to prove it.
- **Derived stats live in the database.** Only box-score totals are stored. Postgres views compute
  averages and percentages, so sorting on PPG or TS% is correct across pages, and a traded
  player's season is always the sum of their stints.
- **Typed end to end.** The API's OpenAPI contract is committed and checked by a test; the
  frontend's TypeScript client is generated from it, and CI fails if they drift.

More detail: [architecture](docs/architecture.md) · [decision records](docs/adr/) ·
[data format](docs/data-format.md) · [adding a league or sport](docs/adding-a-league.md).

## Tech stack

| Layer | Tech |
|-------|------|
| Backend | Java 25, Spring Boot 4, Spring Data JPA (Hibernate 7), Flyway, PostgreSQL 17, GraalVM native image |
| Frontend | React 19, TypeScript, Vite, React Router, TanStack Query and Table, Recharts, Tailwind CSS |
| Testing | JUnit 5, Testcontainers, ArchUnit, Vitest, React Testing Library, MSW, Playwright, axe |
| Infra | Docker, GitHub Actions, Render, Neon (Postgres) |

## Quality

- **Backend:** 108 tests, including integration tests against real Postgres (Testcontainers),
  architecture rules (ArchUnit), and a contract test on the OpenAPI spec.
- **Frontend:** 63 unit and component tests, with the API mocked at the network level.
- **End to end:** Playwright drives the production build against the production Docker image,
  covering the main journeys plus an automated WCAG 2.1 AA scan (axe) of every page in light
  and dark mode.
- **Lighthouse:** 100 for accessibility, best practices and SEO on every page; performance 100
  on desktop and 92–98 on mobile.
- **Fast cold starts:** the API ships as a GraalVM native executable. A visit that wakes the sleeping free-tier
  service gets data in about 13 s in production, where the JVM image took over 3 minutes.
- **CI** runs all of it on every push, builds and smoke-tests the native image under the hosting
  plan's memory limit, and publishes it; Render deploys that exact image only after CI passes.

## Data

Stats are ESPN box scores published by the [wehoop project](https://github.com/sportsdataverse/wehoop-wnba-data)
under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The converter
([tools/convert](tools/convert/)) sums them into season totals, excludes games that don't count
(the Commissioner's Cup final and the All-Star game), and cross-checks the result, for example
that every team's player points add up to its score. The site credits the source in its footer.

Development and tests use a separate, fictional dataset ([backend/sample-data](backend/sample-data/))
with deliberate edge cases: a traded player, a missed season, an expansion team, and a second
league sharing a player.

## Running locally

Prerequisites:

| Tool | Version | Notes |
|------|---------|-------|
| JDK | 25+ | e.g. Eclipse Temurin. Maven isn't needed: the wrapper (`./mvnw`, or `mvnw.cmd` on Windows) downloads it. |
| Node.js | 24+ | `frontend/.node-version` pins the version CI uses. |
| Docker | any recent | Docker Desktop on Windows/macOS. It must be running: the API starts Postgres in a container, and the backend tests use Testcontainers. |

For the end-to-end tests, also install the browser once: `cd frontend && npx playwright install chromium`.

```bash
cd backend && ./mvnw spring-boot:run      # starts Postgres in Docker, imports the sample data, serves :8080
cd frontend && npm install && npm run dev # http://localhost:5173 (proxies /api to :8080)
```

To run on the real dataset instead: `APP_IMPORT_LOCATION=file:./data/ ./mvnw spring-boot:run`.

```bash
cd backend && ./mvnw verify               # backend tests, architecture rules, coverage
cd frontend && npm test                   # unit and component tests
cd frontend && npm run e2e                # end-to-end + accessibility (needs the API on :8080)
```

## API

A read-only REST API under `/api/v1`. Interactive docs are at `/swagger-ui.html`, and the contract
is committed as [api/openapi.json](api/openapi.json).

| Endpoint | What it returns |
|----------|-----------------|
| `GET /leagues`, `/leagues/{league}`, `/leagues/{league}/seasons` | Leagues, their sport, coverage and data attribution |
| `GET /leagues/{league}/stats/players` | Ranked, filterable, paginated stat lines (season or career) |
| `GET /leagues/{league}/stats/leaders` | Top players for several stats at once |
| `GET /leagues/{league}/stats/fields` | Metadata for every stat the league's sport exposes |
| `GET /leagues/{league}/standings` | Standings by conference, with sport-defined columns |
| `GET /leagues/{league}/teams[/{team}[/roster\|/history]]` | Teams, records, rosters, season history |
| `GET /leagues/{league}/compare?players=a,b` | 2–4 players side by side, plus trend series |
| `GET /players`, `/players/{slug}`, `/players/{slug}/trend` | Global player search, profiles, chart data |

```bash
curl "https://wnba-stats-api.onrender.com/api/v1/leagues/wnba/stats/players?sort=ts_pct&size=5"
```

Errors follow RFC 9457 (problem details) with per-parameter messages; responses carry ETags and
short cache headers.

## Repository layout

```
backend/              Spring Boot API (Java), Flyway migrations, Dockerfile
backend/data/         Real WNBA dataset (generated by tools/convert)
backend/sample-data/  Fictional dataset for development and tests
frontend/             React single-page app, unit tests and Playwright e2e tests
api/openapi.json      The committed API contract
tools/                Data converter (wehoop) and sample-data generator
docs/                 Architecture, decisions, data format, deployment, adding a league
```

## Deployment

The API ships as one Docker image (a GraalVM native executable, built by CI) that needs only a
`DATABASE_URL`; it migrates its schema and imports its bundled data on startup. The frontend is a static build on Render's CDN, and the
database is Postgres on Neon. Both apps deploy from a [Render Blueprint](render.yaml) after CI passes. See [docs/deployment.md](docs/deployment.md).

## License

Code: [MIT](LICENSE). Data in `backend/data`: CC BY 4.0, from ESPN via the wehoop project.
