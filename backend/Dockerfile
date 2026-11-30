# syntax=docker/dockerfile:1
#
# Production image for the API: a GraalVM native executable, which starts in seconds on a small
# host where the JVM took minutes. Build from the repository root:
#   docker build -t wnba-stats-api backend
#
# The native compile needs ~7 GB of memory, more than Render's free builder has, so CI builds this
# image and publishes it to GitHub Container Registry; Render deploys it via Dockerfile.render.
#
# DATA_DIR selects the CSV dataset bundled into the image and imported on startup: `data` (the real
# WNBA dataset, built by tools/convert/wehoop.mjs) by default, or `sample-data` for the fictional one.

# ---- Build -------------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS maven

FROM ghcr.io/graalvm/native-image-community:25 AS build
COPY --from=maven /usr/share/maven /usr/share/maven
ENV PATH="/usr/share/maven/bin:${PATH}"
WORKDIR /workspace

# Resolve dependencies in their own layer, so source-only changes don't re-download them.
COPY pom.xml .
RUN mvn -B -ntp -q -Pnative dependency:go-offline -DskipTests || true

COPY src src
RUN mvn -B -ntp -Pnative native:compile -DskipTests -Djacoco.skip=true

# ---- Runtime -----------------------------------------------------------------------------------
# Distroless: glibc and CA certificates, no shell or package manager, runs as a non-root user.
FROM gcr.io/distroless/base-debian12:nonroot AS runtime
LABEL org.opencontainers.image.source="https://github.com/Hunter-Ryan-Bryant/WNBA-Stat-Tracker"
LABEL org.opencontainers.image.description="WNBA Stats API (GraalVM native image)"
WORKDIR /app

# The executable links zlib dynamically; distroless/base has glibc but not zlib. Same Debian release.
COPY --from=debian:12-slim /lib/x86_64-linux-gnu/libz.so.1 /lib/x86_64-linux-gnu/libz.so.1
COPY --from=build /workspace/target/wnba-stats /app/wnba-stats

ARG DATA_DIR=data
COPY ${DATA_DIR}/ /app/data/

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080

# The heap cap leaves room in a 512 MB container for the rest of the process.
ENTRYPOINT ["/app/wnba-stats", "-Xmx320m"]
