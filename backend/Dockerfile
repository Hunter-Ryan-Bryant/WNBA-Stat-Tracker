# syntax=docker/dockerfile:1
#
# Production image for the API. Build from the backend/ directory:
#   docker build -t wnba-stats-api backend
#
# DATA_DIR selects the CSV dataset bundled into the image and imported on startup: `data` (the real
# WNBA dataset, built by tools/convert/wehoop.mjs) by default, or `sample-data` for the fictional one.

# ---- Build -------------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace

# Resolve dependencies in their own layer, so source-only changes don't re-download them.
COPY pom.xml .
RUN mvn -B -ntp -q dependency:go-offline -DskipTests || true

COPY src src
RUN mvn -B -ntp -q package -DskipTests -Djacoco.skip=true \
 && cp target/wnba-stats-*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---- Runtime -----------------------------------------------------------------------------------
FROM eclipse-temurin:25-jre-alpine AS runtime

RUN addgroup -S app && adduser -S -G app -h /app app
WORKDIR /app

# Spring Boot layers, least to most frequently changing, for better layer caching.
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

ARG DATA_DIR=data
COPY ${DATA_DIR}/ /app/data/

# Small hosts (Render free: 0.1 CPU / 512 MB): cap heap to the container, use the lightest GC,
# and keep the JIT at C1 so startup isn't spent compiling.
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError -Xss512k"

# Java 25 AOT cache (JEP 514/515): a training run that starts the Spring context and exits,
# recording loaded and linked classes so real starts skip that work. No database is needed:
# Flyway, the import and JDBC metadata lookups are switched off for the training run only.
# The JVM only uses the cache if the run's settings match the training run's. MaxRAM sizes the
# training JVM like the 512 MB production container whatever machine builds the image: on a big
# build machine the heap would exceed 32 GB, turning off compressed pointers and making the cache
# unusable at runtime.
RUN java -XX:MaxRAM=512m -XX:AOTCacheOutput=/app/app.aot \
      -Dspring.context.exit=onRefresh \
      -Dspring.datasource.url=jdbc:postgresql://localhost:5432/aot-training \
      -Dspring.flyway.enabled=false \
      -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -Dapp.import.enabled=false \
      org.springframework.boot.loader.launch.JarLauncher \
 && chown app:app /app/app.aot
ENV JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS} -XX:AOTCache=/app/app.aot"

USER app
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/actuator/health" | grep -q '"UP"' || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
