# Deployment

The API ships as one Docker image ([backend/Dockerfile](../backend/Dockerfile)) that needs
only a PostgreSQL connection. On startup it runs the Flyway migrations, then imports the CSV
dataset bundled in the image. Seasons whose files haven't changed are skipped by checksum, so
an empty database fills itself and restarts are cheap.

## The image

- **Build:** Maven on Temurin 25. The Spring Boot jar is split into layers, so a code-only change
  rebuilds a small layer.
- **Runtime:** Temurin 25 JRE on Alpine, running as an unprivileged user.
- **Bundled data:** the `DATA_DIR` build arg (default `sample-data`) is copied to `/app/data`.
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

## Render (Blueprint)

[render.yaml](../render.yaml) defines a free Postgres database and the API as a Docker web
service. The service deploys from `main` only after CI passes, and only when `backend/` changes.

1. In the Render dashboard: **New → Blueprint**, then choose this repository.
2. When prompted, leave `APP_CORS_ALLOWED_ORIGINS` blank until the frontend is deployed.
3. Wait for the first deploy, then open `https://<service>.onrender.com/swagger-ui.html`.

### Free-tier limits

From [Render's docs](https://render.com/docs/free):

- **The web service sleeps after 15 minutes without traffic.** The next request triggers a cold
  start. Free instances get 0.1 CPU, and a JVM is CPU-hungry at startup, so a cold start takes
  minutes rather than seconds (see the measurements below). The frontend shows a "waking up the
  API" notice for this. Any paid instance (0.5 CPU and up) starts in under 30 seconds.
- **Free Postgres expires 30 days after creation**, and Render deletes it 14 days after that.
  There's also only one free database per workspace. For a long-lived free demo, use an external
  free Postgres such as Neon:
  1. Create the database there and copy its connection string.
  2. Remove the `databases:` entry and the `fromDatabase` reference from `render.yaml`.
  3. Set `DATABASE_URL` on the service to that connection string (keep `?sslmode=require`).

  Because the API re-imports its bundled data, moving databases loses nothing.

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

[.github/workflows/ci.yml](../.github/workflows/ci.yml) runs two jobs:

- **backend:** `mvnw verify` (unit and Testcontainers tests, ArchUnit, OpenAPI contract, coverage).
- **docker:** builds the image and smoke-tests it like production: the `prod` profile,
  `DATABASE_URL` only, a 512 MB limit, a healthy check, and real data served.
