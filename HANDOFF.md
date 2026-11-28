# Handoff

## Goal

Use the checked-in PetStore jOOQ spike to decide which persistence code jOOQ should supply and which code QSDL should generate. The spike is complete. Its implementation is in `examples/00-pet-store/jooq/`; it preserved the HTTP and persistence contract, kept binding refresh explicit via `./dev.sh jooq`, and did not change QSDL, the DSL, or other examples. A generator implementation has not been requested or approved.

## Background / Context

- `48399df` migrated PetStore to jOOQ. `90e98bf` established checked-in bindings and the explicit regeneration workflow. `20b35bc` (`spike`) contains the follow-up prototype described here.
- `openspec/changes/add-jooq-spring-backend/` documents the earlier **example-only** migration despite its directory name. Its design predates the checked-in binding workflow; the current `examples/00-pet-store/jooq/README.md`, `dev.sh`, and `pom.xml` define the actual build.
- PetStore is maintained in place. Do not run `qsdl generate spring` into it, hand-edit the bindings, or run the entire integration suite without authorization.

## Decisions Made

| Recommendation | Evidence and rationale |
| --- | --- |
| **Keep jOOQ's schema bindings and the explicit refresh workflow.** | Generate typed tables, records, keys, and paths from the full Flyway migration chain on disposable PostgreSQL. Check in bindings and `.jooq-codegen.sha256` together. Normal Maven builds validate the fingerprint and compile the bindings without a generation database. |
| **Keep the scalar enum converter; generate its configuration with QSDL.** | `PetStatus` maps to the existing `t_pet.status` text column and CHECK labels. `setStatus(request.status().name())` became `setStatus(request.status())`, the filter passes enums directly to `in(...)`, and the mapper reads `row.getStatus()` without parsing. QSDL knows the Java enum package and physical column mapping, so it can emit the qualified forced-type rule rather than generating conversions in every query and mapper. The proven case is scalar text with labels matching enum names; arrays, JSONB, custom scalars, and other label conventions are unverified. |
| **Keep the Category record-update spike as evidence, not the default write strategy.** | It replaces the explicit `WHERE id = ? AND iv = ?` and version increment with `record.update(NAME, MODIFICATION_DATE)`. But it still requires a fresh record seeded from the caller's snapshot, scoped optimistic-lock/touched/return-all settings, application timestamp assignment, and exception translation. The existing call to shared `VersionedTable.update` is shorter. QSDL can generate a reusable guarded SQL helper plus the field and scope arguments; consider the record path only if a shared generated adapter is demonstrably smaller. |
| **Keep insert and scoped writes explicit.** | Native record insert starts at version `1` and does not generate an application UID. PetStore starts at `0`, assigns UID and UTC creation time, allows the PostgreSQL identity default, and returns persisted values. Updates must preserve explicit nulls, exclude untouched fields, and return the persisted row. Parent-scoped updates require a parent predicate in the write itself; PK/version alone is insufficient. |
| **Use DAOs and paths selectively, not as the repository API.** | The pre-existing Category DAO deletion participates in Spring transactions, but returns no affected-row result and applies no version or parent predicate. The repository still owns the locked existence check. On the pinned OSS build both explicit path joins and the nullable Pet-to-Category implicit to-one join rendered; the explicit Pet–Tag join rendered, while implicit to-many traversal failed with default settings. Retain the correlated `EXISTS` for Tag membership: it avoids multiplying rows before paging/counting. No runtime path rewrite was needed or tested. |

**Easier in QSDL:** generate explicit SQL over the typed bindings where behavior depends on the DSL. `VersionedTable` separates generic row mechanics (find, lock, insert, guarded update, delete) from cursor policy (descending ID, first omitted row as the inclusive next cursor, count with the filters but without the cursor). QSDL also knows which fields are writable/defaulted, PUT versus PATCH behavior, which parent scopes reads and writes, which children are owned and must be cleaned up, and which edges are independent aggregation membership. A PostgreSQL catalog, generated DAO, or FK path does not encode those policies. Generate transaction boundaries and exception/HTTP mappings at the repository/service boundary; keep custom application behavior such as order placement and media storage out of binding generation.

## Agreed Plan

1. **Done:** Inspect PetStore repositories, `VersionedTable`, jOOQ configuration, and PostgreSQL tests; separate generic CRUD from QSDL semantics.
2. **Done:** Prototype native optimistic locking on Category; retain explicit insert and preserve stale-write translation, timestamps, field selection, returned values, and version semantics.
3. **Done:** Compare generated DAOs and relationship paths; implement only the additional scalar enum converter with demonstrated savings.
4. **Done:** Inspect Spring generator integration points without changing them. Regenerate bindings explicitly, run scoped tests, and verify normal Maven builds do not generate code.
5. **Not agreed / requires authorization:** Implement a QSDL backend or change the PetStore spike beyond its current commit.

## Progress So Far

- `examples/00-pet-store/jooq/pom.xml`: exact codegen rules for `public.t_category.iv` (`recordVersionFields`) and `public.t_pet.status` (forced `PetStatus` enum type). Regeneration updated five binding classes and `.jooq-codegen.sha256`.
- `examples/00-pet-store/jooq/src/main/java/app/api/catalog/persistence/CategoryRepository.java`: derive settings from Spring's jOOQ configuration for Category updates only. Use `TOUCHED` dirty tracking and return all columns; leave the caller snapshot unchanged. Translate `DataChangedException` to `OptimisticLockingFailureException`; leave SQL constraint translation with Spring. Keep `VersionedTable.insert` and the existing DAO deletion.
- `examples/00-pet-store/jooq/src/main/java/app/api/catalog/{persistence/PetRepository.java,mapping/PetMapper.java}`: bind/read enum values directly; no DDL or HTTP change.
- `examples/00-pet-store/jooq/src/test/java/app/api/catalog/persistence/{JooqCrudTest,PetRepositoryTest}.java`: exercise stale/deleted writes, repeated same-value updates, persisted metadata and timestamps, native insert defaults versus existing inserts, explicit null updates, required-column exception translation, and enum text/null round trips. Existing repository and HTTP tests cover cursor filters/counts, composition, membership, orders, and media.

## Current State

- `HEAD` was `20b35bc` and the worktree was clean before this handoff. This file is the only handoff change. No generator implementation is pending.
- `./dev.sh jooq` succeeded from `examples/00-pet-store/jooq/`. The scoped PetStore Maven run passed **54 tests, 0 failed/errors/skipped** against PostgreSQL 16.15. Retained artifacts: `/tmp/maven-test-rcvrcjcq/{maven.log,tests.json,summary.json}`.
- `mvn clean package -DskipTests` succeeded, ran `check-jooq-bindings`, did not run jOOQ generation or Flyway's Maven migration goal, and left binding sources and fingerprint unchanged. Logs: `/tmp/pet-jooq-codegen.log`, `/tmp/pet-jooq-normal-build.log`.
- `uv run pytest -m integration tests/e2e/c1_basics/test_enum_usage.py` passed its one integration case; it is a baseline for existing QSDL, not a test of a new backend. `git diff --check` passed. The full integration suite was not run.

## Next Steps (for the receiving agent)

1. Confirm whether the user wants a generator implementation or only the completed spike. Preserve the existing commits and keep the PetStore experiment separate.
2. If approved, settle the PostgreSQL/jOOQ support matrix first. Prototype an opt-in PostgreSQL backend without changing the existing Hibernate default or current HTTP contracts.
3. Generate the build workflow, metadata and scalar enum rules first. Use a disposable migrated catalog for bindings; prove cache-free normal compilation without codegen. Then generate a small explicit-SQL repository with parity tests for CRUD, cursor counts, parent scope, null updates, and errors before considering broader coverage.
4. Revisit `UpdatableRecord` only after comparing a shared implementation on a second simple entity. Keep parent-scoped or relationship mutations explicit. Validate converters beyond the scalar enum case separately.

## Open Questions / Blockers

- **Support policy:** jOOQ OSS 3.21.9 warns `Database version is older than what dialect SQLDialect.POSTGRES supports: 16.15.` The source marks PostgreSQL 18 as the dialect baseline. Passing tests do not establish supported compatibility. The user must decide on an aligned version pair before promoting the backend.
- **Backend scope:** Unknown whether a future backend must support both public ID modes, audit parity, or converter types beyond scalar text enums. Verify those independently; do not infer them from PetStore.

## Key Files & References

- `examples/00-pet-store/jooq/{README.md,dev.sh,pom.xml}`; Java support: `examples/00-pet-store/jooq/src/main/java/app/shared/persistence/VersionedTable.java` and its sibling `jooq/`.
- `src/qsdl/generators/spring/config.py` and `generate.py`: backend configuration and artifact selection. `template/{pom.j2,dev.j2,src/main/resources/application.j2}`: explicit profile/helper/runtime configuration, separate from the existing JPA/QueryDSL/H2 path.
- `src/qsdl/generators/postgres/{generate.py,models/table.py,models/column.py,template/schema.j2}`: source for physical names, PK/FK constraints and storage types. Pair with Spring `models/{model_class,parent,enum_class}.py` for semantic ownership, enum types, and fields. Codegen needs qualified column names, enum labels and fully qualified Java types, version/timestamp columns, and public ID versus physical key mappings.
- `src/qsdl/generators/spring/template/src/main/java/`: `repository/{Repository,BaseRepositoryImpl}.j2` (scoped lookups/cursor queries), `model/AbstractEntity.j2` (version and timestamps), `domain/Mapper.j2` (keep contracts separate), `service/Service.j2` and `template/_macro/Operation.j2` (service transactions and operation semantics). `docs/generators/spring/README.md` documents the existing backend.

## How to Verify / Resume

```bash
git status --short
git show --stat 20b35bc
git diff --check

# From the repository root; regenerate only when codegen inputs change.
cd examples/00-pet-store/jooq
./dev.sh jooq-check
# ./dev.sh jooq  # Docker required; review bindings and fingerprint together.
uv run /home/hendrik/.pi/agent/skills/coding/java/maven-test-compact/mvn-test-compact.py \
  clean test '-Dtest=*RepositoryTest,JooqCrudTest,CategoryControllerTest,PetControllerTest,PetContractIntegrationTest,TagControllerTest,OrderControllerTest,OrderItemControllerTest,OrderPlacementControllerTest,PetMediaOverlayIntegrationTest'
mvn -B clean package -DskipTests
# Expect check-jooq-bindings, no jOOQ generate or Flyway Maven migrate, and no tracked binding diff.
```
