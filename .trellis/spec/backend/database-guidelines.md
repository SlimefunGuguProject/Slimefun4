# Database Guidelines

> Database patterns and conventions for this project.

---

## Overview

<!--
Document your project's database conventions here.

Questions to answer:
- What ORM/query library do you use?
- How are migrations managed?
- What are the naming conventions for tables/columns?
- How do you handle transactions?
-->

(To be filled by the team)

---

## Query Patterns

<!-- How should queries be written? Batch operations? -->

(To be filled by the team)

---

## Migrations

<!-- How to create and run migrations -->

(To be filled by the team)

---

## Naming Conventions

<!-- Table names, column names, index names -->

(To be filled by the team)

---

## Common Mistakes

<!-- Database-related mistakes your team has made -->

(To be filled by the team)

## Block identity and world metadata loading

- `BlockStorage.getLocationInfo(Location, "id")`, `checkID`, and `check` read block identity, not KV or inventory. Keep content reads on the full loading path.
- Live entries, deletion markers and known empty positions take precedence. For unknown positions, only consult tile PDC on the main thread in an already loaded chunk. Accept registered non-universal IDs only.
- Only `LOAD_WITH_CHUNK` may fall back to a `BLOCK_RECORD` lookup. Do not load physical chunks, populate chunk caches or cache misses during identity lookups.
- `IDataSourceAdapter#getWorldData(RecordKey projection, String worldName)` reads `CHUNK_DATA` or `BLOCK_RECORD`; include `FieldKey.CHUNK` in both projections. Chunk keys use `world;x:z`. SQLite binds the binary range `[world + ";", world + "<")`; the common SQL adapter uses a bound, escaped `LIKE` prefix. The controller accepts historical case variants without claiming keys owned by another loaded world.
- Fetch both metadata projections before publishing either. Populate the cache by chunk key without calling `World.getChunkAt`, then fire the synchronous load events. Listeners can still explicitly resolve the physical chunk; eager block content remains a separate asynchronous step.

`BlockDataLoadingTest` verifies query scopes, cache precedence, chunk generation, and event timing. `SqliteWorldDataTest` checks world isolation and asserts that `EXPLAIN QUERY PLAN` reports index range `SEARCH` for both projections.
