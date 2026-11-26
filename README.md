# WNBA Stats

A full-stack sports statistics platform, launching with the WNBA. Browse player
and team stats, sortable leaderboards, league standings, and side-by-side
player comparisons.

The core is league- and sport-agnostic: each sport plugs in as a module, so more
leagues (including other sports) can be added without rewriting the core.

> **Status:** early development. The live demo, screenshots and full docs arrive
> in later milestones.

## Tech stack

| Layer    | Tech |
|----------|------|
| Backend  | Java 25, Spring Boot 4, Spring Data JPA, Flyway, PostgreSQL |
| Frontend | React, TypeScript, Vite, TanStack Query/Table, Recharts, Tailwind CSS |
| Testing  | JUnit 5, Testcontainers, ArchUnit, Vitest, React Testing Library, Playwright |
| Infra    | Docker, GitHub Actions, Render |

## Repository layout

```
backend/    Spring Boot REST API
frontend/   React single-page app (coming soon)
docs/       Data format, architecture notes, ADRs (coming soon)
```

## Running locally

**Prerequisites:** JDK 25+ and Docker (Docker Desktop on Windows/macOS).

```bash
cd backend
./mvnw spring-boot:run    # starts Postgres from compose.yaml automatically, then the API on :8080
curl localhost:8080/actuator/health
```

```bash
cd backend
./mvnw verify             # unit + Testcontainers integration tests, ArchUnit rules, coverage report
./mvnw spring-boot:test-run   # run the API against a throwaway Testcontainers database
```

The dev database keeps running between restarts; stop it with `docker compose down`
from the repo root (add `-v` to wipe its data).

Frontend setup will be documented here when it lands.

## License

[MIT](LICENSE)
