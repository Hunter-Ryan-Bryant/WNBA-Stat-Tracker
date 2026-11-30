# Architecture decision records

Short records of the decisions that shape this project: the context, what was decided, and what follows from it.

- [1. Sport modules with typed per-sport stat tables](0001-sport-modules-with-typed-stat-tables.md)
- [2. Generic stat lines described by field metadata](0002-generic-stat-lines-with-field-metadata.md)
- [3. Store per-team stints, never season-total rows](0003-store-stints-not-season-totals.md)
- [4. Compute derived stats in Postgres views](0004-derived-stats-in-postgres-views.md)
- [5. A canonical CSV format, validated before anything is written](0005-canonical-csv-import.md)
- [6. Postgres everywhere, and no Lombok](0006-postgres-everywhere-no-lombok.md)
- [7. A committed OpenAPI contract and a generated TypeScript client](0007-openapi-first-typed-client.md)
- [8. ESPN data via the wehoop project as the data source](0008-wehoop-espn-as-data-source.md)
- [9. Ship the API as a GraalVM native image, built by CI](0009-native-image.md)
