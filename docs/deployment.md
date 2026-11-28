# Deployment

Two pieces: the API (a Docker image) and the frontend (a static build). Both deploy from one
Render Blueprint, [render.yaml](../render.yaml).

The API ships as one Docker image ([backend/Dockerfile](../backend/Dockerfile)) that needs
only a PostgreSQL connection. On startup it runs the Flyway migrations, then imports the CSV
dataset bundled in the image. Seasons whose files haven't changed are skipped by checksum, so
an empty database fills itself and restarts are cheap. Production also turns on **prune**
(`app.import.prune`): after a complete, clean import it deletes leagues, seasons, teams and players
the bundled dataset no longer contains, so switching datasets leaves nothing stale behind.

## The image

- **Build:** Maven on Temurin 25. The Spring Boot jar is split into layers, so a code-only change
  rebuilds a small layer.
- **Runtime:** Temurin 25 JRE on Alpine, running as an unprivileged user.
- **Bundled data:** the `DATA_DIR` build arg is copied to `/app/data`. The default, `data`, is the
  real WNBA dataset ([backend/data/](../backend/data/)); `--build-arg DATA_DIR=sample-data` builds
  the fictional one.
- **Tuned for small hosts** (512 MB, fractional CPU): heap capped at 75% of the container, Serial GC,
  C1-only JIT, and a **Java 25 AOT cache** recorded at build time. The cache halved startup in
  local measurements: 59 s to 29 s at 0.5 CPU, with memory down from 293 MB to 225 MB.

```bash
docker build -t wnba-stats-api backend
docker run --rm -p 8080:8080 -e DATABASE_URL=postgres://user:pass@host:5432/db wnba-stats-api
```

## Configuration

| Variable | Purpose |
|----------|---------|
| `DATABASE_URL` | `postgres://user:pass@host:port/db[?sslmode=require]`, the format Render, Neon and Railway provide |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | Alternative to `DATABASE_URL` (JDBC form); these take precedence |
| `APP_CORS_ALLOWED_ORIGINS` | Frontend origin(s), comma-separated |
| `PORT` | Listen port (default 8080; set by most hosts) |
| `JAVA_TOOL_OPTIONS` | JVM flags (the image sets sensible defaults) |

The image uses the `prod` profile ([application-prod.yml](../backend/src/main/resources/application-prod.yml)).

## The frontend

`npm run build` in `frontend/` produces a static site in `frontend/dist`. Its one setting is
fixed at build time:

| Variable | Purpose |
|----------|---------|
| `VITE_API_BASE_URL` | The API's public URL, e.g. `https://wnba-stats-api.onrender.com` (no trailing slash) |

The site is a single-page app, so the host must serve `index.html` for every path that isn't a
file. In development the variable is unset and Vite proxies `/api` to `localhost:8080`.

## Render (Blueprint)

[render.yaml](../render.yaml) defines the API as a Docker web service and the frontend as a static
site. Each deploys from `main` only after CI passes, and only when its own directory changes. The
database is Postgres on [Neon](https://neon.com)'s free plan, outside the Blueprint.

1. In Neon, create a project (Postgres 17, a region near Render's Oregon services, e.g. AWS
   us-west-2). On the dashboard, choose **Connect**, turn **Connection pooling off**, and copy the
   connection string. Use the direct one: Flyway migrations need a direct connection, and the API
   pools its own connections. It looks like
   `postgresql://neondb_owner:...@ep-....us-west-2.aws.neon.tech/neondb?sslmode=require&channel_binding=require`.
2. In the Render dashboard: **New → Blueprint**, then choose this repository. When it's created,
   open the API service's **Environment** and set `DATABASE_URL` to the Neon string. It's a
   secret, so it's not in `render.yaml`. The app translates it to JDBC, including
   `channel_binding` → `channelBinding`.
3. `APP_CORS_ALLOWED_ORIGINS` is set in `render.yaml` to the frontend's URL,
   `https://wnba-stats-web.onrender.com`. If Render gave the site a different URL, change it there:
   without the right origin, browsers block the frontend's API calls.
4. If Render gave the API a different URL than `wnba-stats-api.onrender.com`, update
   `VITE_API_BASE_URL` in `render.yaml` to match.
5. Open the frontend URL. The API docs are at `https://<api>.onrender.com/` (it redirects to
   Swagger UI).

### Free-tier limits

From [Render's docs](https://render.com/docs/free):

- **The web service sleeps after 15 minutes without traffic.** The next request triggers a cold
  start. Free instances get 0.1 CPU, and a JVM is CPU-hungry at startup, so a cold start takes
  minutes rather than seconds (see the measurements below). The frontend shows a "waking up the
  API" notice for this. Any paid instance (0.5 CPU and up) starts in under 30 seconds.
- **Why Neon rather than Render Postgres:** Render's free database expires 30 days after creation
  and is deleted 14 days later. Neon's free plan doesn't expire. Its compute scales to zero after
  5 minutes idle and wakes in well under a second, which is negligible next to the API's own cold
  start. The dataset is a few MB, far below the free plan's 1 GB.
- **Moving databases loses nothing:** the API migrates and re-imports its bundled data into
  whatever `DATABASE_URL` points at.

### Startup measurements

Measured locally with `docker run --memory 512m --cpus <n>`, from container start to a healthy
`/actuator/health`, with a fresh database (migrations and a full import):

| CPU | Startup |
|-----|---------|
| 0.5 | 59 s without the AOT cache, 29 s with it |
| 0.1 (hard cap) | 194 s with the AOT cache; 178 s on a restart with unchanged data |
| 0.1, plus lazy init and no schema validation | 193 s (no gain, so not used) |

At 0.1 CPU the time goes to the JVM itself, not to application work. Once started, requests
are fast even at 0.1 CPU: about 4 s for the first request and about 0.25 s after that. For
near-instant cold starts on the free tier, the next step would be a GraalVM native image
(Spring Boot supports it), traded against a much slower build.

## CI

[.github/workflows/ci.yml](../.github/workflows/ci.yml) runs four jobs:

- **backend:** `mvnw verify` (unit and Testcontainers tests, ArchUnit, OpenAPI contract, coverage).
- **frontend:** regenerates the API types and fails on drift, then lint, format check, typecheck,
  tests and a production build.
- **docker:** builds the image and smoke-tests it like production: the `prod` profile,
  `DATABASE_URL` only, a 512 MB limit, a healthy check, and real data served.
- **e2e:** runs the production image with the sample data mounted, then Playwright drives the
  production frontend build against it: user journeys plus an axe accessibility scan of every page
  in light and dark mode.
