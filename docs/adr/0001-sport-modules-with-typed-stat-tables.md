# 1. Sport modules with typed per-sport stat tables

Status: accepted

## Context
The site launches with the WNBA but should take more leagues later, including other sports.
Sports share structure (leagues, seasons, teams, players, records) but not stats: basketball has
rebounds and three-pointers, soccer has goals and clean sheets, and standings rules differ.

## Decision
A sport-agnostic core plus one `SportModule` per sport. Each module owns a **typed** stat table
(e.g. `bb_stint_stats` with one column per stat), its derived-stat views, CSV parsing, queries and
standings rules. The core never imports a sport package; ArchUnit enforces it.

We rejected a generic key/value (EAV) stat table. It would make one schema serve every sport, but
lose CHECK constraints, typed views, and SQL sorting on derived stats such as TS%.

## Consequences
- Adding a sport means new migrations and a module, not core changes (see `docs/adding-a-league.md`).
- Each sport writes some SQL of its own. `FakeSportModuleTest` keeps the contract honest.
