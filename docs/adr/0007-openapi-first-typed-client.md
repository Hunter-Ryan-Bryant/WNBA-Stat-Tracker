# 7. A committed OpenAPI contract and a generated TypeScript client

Status: accepted

## Context
The frontend and backend are separate deployables. Hand-written client types drift silently.

## Decision
springdoc generates the OpenAPI spec, and it is committed as `api/openapi.json`. A backend test
fails if the code and the committed spec differ. The frontend generates its types from the spec
(`openapi-typescript`) and calls the API through `openapi-fetch`. CI regenerates the types and
fails on any diff. Every property is marked required (Jackson always writes each key), and
nullable fields use JSpecify `@Nullable`, so the generated types are exact.

## Consequences
- An API change is visible as a reviewable diff in one file, and type errors surface in the
  frontend at compile time.
- Changing the API takes two steps: regenerate the spec, then regenerate the client.
