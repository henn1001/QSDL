# Generators

QSDL provides six built-in generators plus support for custom Python generator plugins. All generators share the same parsed and validated schema model and respect [configuration precedence](../cli.md#qsdl-config) and [`.qsdl` output rules](../cli.md#output-configuration).

## Built-in generators

| Generator | Output | Configurable | Best used for |
| --- | --- | --- | --- |
| **[OpenAPI](./openapi/README.md)** | `openapi.yaml` (OpenAPI 3.1.0) | Yes (`id_type`) | API-first contracts, Swagger UI, client SDK generation |
| **[Spring Boot](./spring/README.md)** | Full Maven Java application | Yes (23 options) | Production-structured REST backend with Hibernate or DB-free mode |
| **[PostgreSQL](./postgres/README.md)** | Baseline `.sql` DDL script | Yes (`file_name`, `table_prefix`) | Flyway baseline migrations and relational schema inspection |
| **[PlantUML](./plantuml/README.md)** | `plantuml.md` + 3 PNGs | No | Domain class, base, and enum diagrams |
| **[i18n](./i18n/README.md)** | Locale YAML/JSON files | Yes (13 options) | Frontend translation scaffolding with merge preservation |
| **[Void](./void/README.md)** | No artifacts | No | Testing the full generation pipeline without emitting files |

## Extending QSDL

If none of the built-in targets match your stack, you can load a local `.py` file or Python package directory directly as `GENERATOR`:

- **[Custom Generator Plugins](./plugins.md)** — Contract, `DirectiveSpec` binding, configuration dataclasses, and caching behavior
