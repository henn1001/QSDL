# QSDL Documentation

QSDL is a GraphQL-inspired Schema-Definition Language and code/specification generator. Define your domain model and API contracts once in a `.qsdl` file, then generate OpenAPI specs, Spring Boot applications, PostgreSQL schemas, PlantUML diagrams, and i18n resources.

## Start here

- **[Overview](./overview.md)** — What QSDL solves, the generation pipeline, and how targets fit together
- **[CLI Reference](./cli.md)** — Installation, commands, config overrides, `.qsdl` ignore rules, and orphan pruning

## Language

- **[Language Tour](./core/language.md)** — Syntax for headers, imports, scalars, enums, bases, objects, fields, APIs, and arguments
- **[Directives Reference](./core/directives.md)** — Core annotations for types, fields, APIs, and operations
- **[Rules & Requirements](./core/rules.md)** — Authoritative syntax, semantic, and logical validation rules (`SYN-*`, `SEM-*`, `LOG-*`)

## Guides

- **[Guides Index](./guides/README.md)** — Overview of task-oriented modeling and library guides
- **[Data Modeling](./guides/basic-data-modeling.md)** — Choosing between `base` value objects and `type` entities, flattening, and `@opaque`
- **[Relationships](./guides/relationships.md)** — References, `@composition`, `@aggregation`, and how APIs and SQL map them
- **[Library Generation](./guides/library-generation.md)** — In-memory generation with `qsdl.core.build()`, schema inspection, and `DirectoryWriter`

## Generators

- **[Generators Overview](./generators/README.md)** — Built-in targets, configuration precedence, and when to use each
- **[OpenAPI](./generators/openapi/README.md)** — OpenAPI 3.1.0 YAML generation, pagination wrappers, and security schemes
- **[Spring Boot](./generators/spring/README.md)** — Full Spring Boot Maven scaffold, database modes, directives, and orphan cleanup
  - [Spring Configuration](./generators/spring/configuration.md) — Package layout placeholders and all config options
  - [Spring Architecture & Artifacts](./generators/spring/architecture.md) — Entities, record DTOs, MapStruct mappers, services, controllers, and error handling
- **[PostgreSQL](./generators/postgres/README.md)** — Flyway-compatible baseline DDL, flattening, JSONB, and constraints
- **[PlantUML](./generators/plantuml/README.md)** — Markdown and PNG diagrams for enums, bases, and domain objects
- **[i18n](./generators/i18n/README.md)** — YAML/JSON translation files with multi-locale merge support
- **[Void](./generators/void/README.md)** — No-op generator for pipeline checks
- **[Custom Generator Plugins](./generators/plugins.md)** — Writing, configuring, and loading custom `.py` or package generators

## Reference

- **[Glossary](./reference/glossary.md)** — Terms used across QSDL schemas, the CLI, and generated code
- **[Troubleshooting](./reference/troubleshooting.md)** — Common validation, import, Spring, and PlantUML errors and fixes
- **[FAQ](./reference/faq.md)** — Design rationale, customization boundaries, and migration workflow
