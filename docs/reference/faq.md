# FAQ

## Why does QSDL look like GraphQL?

QSDL borrows GraphQL's concise `type`, `enum`, `scalar`, `!` (required), and `[...]` (array) notation because domain models are much easier to read and review in a compact DSL than in hundreds of lines of OpenAPI YAML or Java boilerplate. Unlike GraphQL, QSDL targets REST APIs, relational databases, and backend code generation rather than a runtime query engine.

## Why does QSDL distinguish between `base` and `type`?

`type` declarations represent domain entities with independent identity (`id`), database tables, relationships, and automatic CRUD APIs. `base` declarations represent reusable value shapes (such as addresses, audit fields, or filter payloads) that inherit cleanly and flatten into parent tables—or store as `JSONB` with `@opaque`—without spawning extra tables or CRUD endpoints.

## Does QSDL generate incremental database migrations?

No. The PostgreSQL generator (and Spring's bundled Flyway file) emits a single baseline `V1_0_0__baseline.sql` script representing the current schema. Add incremental migrations (`V1_0_1__...sql`) manually alongside it as your production database evolves (see `examples/00-pet-store/hibernate/src/main/resources/db/migration/` for an example).

## How do I customize generated Spring code without losing changes on regeneration?

Add file paths or globs relative to the generation context to the `ignore` list in `<context>/.qsdl` (for example, `'src/main/java/app/api/media/PetMediaStorageService.java'`). QSDL skips ignored paths on regeneration while continuing to update non-ignored contracts, DTOs, mappers, and entities.

## Why do custom `extend api` operations return `501 Not Implemented` in Spring?

QSDL generates the OpenAPI contract, `<Api>Api` interface, request/response DTOs, and controller routing for custom operations, while leaving the domain logic to you. Implementing the controller or service method and protecting it in `.qsdl` keeps your custom behavior safe across schema updates.

## When should I use `qsdl validate` vs `qsdl generate void`?

Use `qsdl validate -i schema.qsdl` to check core DSL syntax and rules without loading a generator or writing `.qsdl` metadata. Use `qsdl generate void` only when you intentionally want to exercise the full `generate` pipeline and `DirectoryWriter` without producing target artifacts.
