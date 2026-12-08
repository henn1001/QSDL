# QSDL Overview

QSDL lets you describe domain models and HTTP APIs in one `.qsdl` schema and generate consistent specifications, backend scaffolding, database DDL, diagrams, and translation files from it.

```qsdl
type User {
  email: String!
  name: String
  posts: [Post]! @composition
}

type Post {
  title: String!
  content: String
}
```

From that schema, QSDL derives:

- An **OpenAPI 3.1.0** contract with pagination wrappers and error models
- A **Spring Boot** Maven project with controllers, DTO records, MapStruct mappers, services, and JPA entities
- A **PostgreSQL** baseline script with tables, check constraints, and foreign keys
- **PlantUML** diagrams and **i18n** translation resources

## How the pipeline works

Every generator consumes the same validated model, so API contracts, Java DTOs, and SQL tables stay aligned whenever the schema changes.

```mermaid
flowchart LR
    S[".qsdl Schema + Imports"] --> P["Parser & Validator<br/>(SYN / SEM / LOG rules)"]
    P --> O["OpenAPI<br/>openapi.yaml"]
    P --> G["PostgreSQL<br/>V1_0_0__baseline.sql"]
    P --> SB["Spring Boot<br/>Java + bundled OpenAPI + Flyway SQL"]
    P --> U["PlantUML<br/>plantuml.md + PNGs"]
    P --> I["i18n<br/>Locale YAML/JSON"]
```

For Spring Boot, the coupling is direct: `spring` bundles the generated `openapi.yaml` under `src/main/resources/` and (when `database=HIBERNATE`) embeds the PostgreSQL baseline under `src/main/resources/db/migration/`.

## Design principles

- **Domain-first modeling:** Define `type` entities, reusable `base` value objects, `enum` constants, and relationships once.
- **Minimal ceremony:** A `type` without an explicit `extend api` block gets default CRUD endpoints (`GET` list, `POST` create, `GET` by ID, `PATCH` update, `DELETE` remove). Add an `extend api` block to customize endpoints or `extend api {}` to suppress automatic CRUD.
- **One source of truth across targets:** Changing a field name, nullability (`!`), or constraint (`@unique`, `@minSize`, `@maxSize`) updates the API schema, validation annotations, and SQL columns together.
- **Explicit customization boundaries:** Keep hand-written application code safe across regenerations using [`.qsdl` ignore rules](./cli.md#output-configuration) and [`--prune-orphans`](./generators/spring/README.md#regeneration-and-orphan-cleanup).

## Generation targets

| Target | Output | Notes |
| --- | --- | --- |
| **[OpenAPI](./generators/openapi/README.md)** | `openapi.yaml` | Canonical REST contract (`id_type` configurable as `LONG` or `STRING`). |
| **[Spring Boot](./generators/spring/README.md)** | Full Maven project | Supports `database=HIBERNATE` (H2/PostgreSQL + Flyway) and `database=NO` (database-free web scaffold). |
| **[PostgreSQL](./generators/postgres/README.md)** | `V1_0_0__baseline.sql` | Baseline `CREATE TABLE` and `ALTER TABLE` foreign-key script, not incremental migrations. |
| **[PlantUML](./generators/plantuml/README.md)** | `plantuml.md` + 3 PNGs | Enums, bases, and domain overview rendered via PlantUML. |
| **[i18n](./generators/i18n/README.md)** | Locale YAML/JSON files | Generates labels for the primary locale and merges new keys into existing files. |
| **[Void](./generators/void/README.md)** | No artifacts | Exercises schema parsing and generation pipeline; still updates `.qsdl` metadata. Use `qsdl validate` for read-only checks. |

Custom generators can also be loaded from any `.py` file or package directory; see [Custom Generator Plugins](./generators/plugins.md).

## Next steps

- Learn the syntax in the [Language Tour](./core/language.md).
- Run your first generation with the [CLI Reference](./cli.md).
- Understand `base` vs `type` storage tradeoffs in [Data Modeling](./guides/basic-data-modeling.md).
- Check the canonical generated project in [`examples/00-pet-store/`](../examples/00-pet-store/).
