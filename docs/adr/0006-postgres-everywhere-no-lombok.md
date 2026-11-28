# 6. Postgres everywhere, and no Lombok

Status: accepted

## Context
The project started from an Initializr skeleton with H2 and Lombok.

## Decision
Use PostgreSQL in every environment: Docker Compose in development, Testcontainers in tests, a
managed instance in production. Drop H2, because the derived-stat views and Postgres-specific SQL
must behave identically in tests. Drop Lombok: records serve as DTOs, and entities are plain
classes with explicit, Hibernate-safe `equals`/`hashCode` (natural keys where they exist).

## Consequences
- Tests need Docker, which CI provides. They're slower than H2 but test the real thing.
- A little more boilerplate in entities, but no annotation processing and no `@Data`-on-entity
  pitfalls.
