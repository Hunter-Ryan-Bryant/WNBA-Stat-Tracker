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

- **A GraalVM native executable** ([backend/Dockerfile](../backend/Dockerfile)): Spring's
  ahead-of-time processing plus GraalVM 25 `native-image`, built with the `prod` profile because
  profiles and conditions are fixed at build time. It wakes in about 12 seconds at 0.1 CPU, where
  the JVM image took about 3 minutes (measurements below).
- **Runtime:** distroless Debian 12 (glibc, CA certificates, no shell), as an unprivileged user;
  heap capped at 320 MB.
- **Built by CI, not by Render.** The native compile needs about 7 GB of memory and 8 minutes on
  4 CPUs; on a 2 CPU / 6 GB build it ran out of memory after 83 minutes, and Render's free builder
  has 2 CPUs and 8 GB. So CI builds and smoke-tests the image, publishes it to GitHub Container
  Registry as `ghcr.io/hunter-ryan-bryant/wnba-stat-tracker/api:<commit>`, and Render builds
  [backend/Dockerfile.render](../backend/Dockerfile.render), a one-line `FROM` that tag
  (`RENDER_GIT_COMMIT`). Render deploys a commit only after CI passes, so its image exists by then.
- **Bundled data:** the `DATA_DIR` build arg is copied to `/app/data`. The default, `data`, is the
  real WNBA dataset ([backend/data/](../backend/data/)); `--build-arg DATA_DIR=sample-data` builds
  the fictional one.
- **Native-image specifics:** JPA entities get Hibernate's build-time bytecode enhancement (lazy
  loading without runtime proxies), and reflection hints for springdoc's Jackson mixins keep the
  served spec identical to `api/openapi.json` (CI checks this on every build). Development and the
  test suite still run on the JVM.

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
2. **Make the API image public, once.** After CI's first run on `main` publishes it, open the
   repository on GitHub → **Packages** → `wnba-stat-tracker/api` → **Package settings** →
   **Change visibility** → **Public**. Render pulls it without credentials.
3. In the Render dashboard: **New → Blueprint**, then choose this repository. When it's created,
   open the API service's **Environment** and set `DATABASE_URL` to the Neon string. It's a
   secret, so it's not in `render.yaml`. The app translates it to JDBC, including
   `channel_binding` → `channelBinding`.
4. `APP_CORS_ALLOWED_ORIGINS` is set in `render.yaml` to the frontend's URL,
   `https://wnba-stats-web.onrender.com`. If Render gave the site a different URL, change it there:
   without the right origin, browsers block the frontend's API calls.
5. If Render gave the API a different URL than `wnba-stats-api.onrender.com`, update
   `VITE_API_BASE_URL` in `render.yaml` to match.
6. Open the frontend URL. The API docs are at `https://<api>.onrender.com/` (it redirects to
   Swagger UI).

### Free-tier limits

From [Render's docs](https://render.com/docs/free):

- **The web service sleeps after 15 minutes without traffic.** The next request triggers a cold
  start: Render starts the container and the native API starts. Measured end to end in production,
  the first request gets data in about 13 seconds (see the measurements below). The frontend shows a "waking up the
  API" notice meanwhile.
- **Why Neon rather than Render Postgres:** Render's free database expires 30 days after creation
  and is deleted 14 days later. Neon's free plan doesn't expire. Its compute scales to zero after
  5 minutes idle and wakes in well under a second, which is negligible next to the API's own cold
  start. The dataset is a few MB, far below the free plan's 1 GB.
- **Moving databases loses nothing:** the API migrates and re-imports its bundled data into
  whatever `DATABASE_URL` points at.

### Startup measurements

Measured locally with `docker run --memory 512m --cpus 0.1` (the free tier's limits), from container
start to a healthy `/actuator/health`:

| Image | Restart, data unchanged (a normal cold start) | Fresh database (migrations + full import) | Memory |
|-------|------|------|------|
| JVM (Temurin 25, AOT cache, Serial GC, C1) | 178 s | 194 s | ~225–290 MB |
| **GraalVM native image** | **11.9 s** | **26.5 s** | **~105–120 MB** |

On the JVM, almost all of that time went to the JVM itself at 0.1 CPU; lazy initialisation made
no difference.

**In production**, after 18 minutes idle (the service sleeps after 15), the first request returned
data in **12.7 s**, including Render starting the container; the next request took 0.4 s. With
the JVM image the same wake-up took over 3 minutes. If the image ever has to go back to the JVM, `git log -- backend/Dockerfile`
has the tuned JVM version.

## CI

[.github/workflows/ci.yml](../.github/workflows/ci.yml) runs four jobs:

- **backend:** `mvnw verify` (unit and Testcontainers tests, ArchUnit, OpenAPI contract, coverage).
- **frontend:** regenerates the API types and fails on drift, then lint, format check, typecheck,
  tests and a production build.
- **docker:** builds the native image and smoke-tests it like production (the `prod` profile,
  `DATABASE_URL` only, a 512 MB limit, healthy, real data served, and the native binary is what
  started), then on `main` publishes it to GitHub Container Registry for Render.
- **e2e:** runs the production image with the sample data mounted, then Playwright drives the
  production frontend build against it: user journeys plus an axe accessibility scan of every page
  in light and dark mode.
