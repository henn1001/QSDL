# QSDL

**A Schema-Definition Language and code/spec generator inspired by GraphQL.**

QSDL is a minimal, expressive language for defining domain models and APIs. Write a clean schema once, generate OpenAPI specs, Spring Boot code, PostgreSQL schema scripts, and UML diagrams—all from a single source of truth.

## What is QSDL?

QSDL (Schema-Definition Language) lets you define your domain model and API contracts in a concise, GraphQL-inspired syntax. It handles the repetitive scaffolding and keeps your API definitions consistent across tools and frameworks.

**Key features:**

- 📋 **Domain-centric**: Define types, relationships, and constraints in one place
- 🔄 **Multi-target generation**: Generate OpenAPI, Spring Boot, PostgreSQL, PlantUML, and more
- 🚀 **Auto CRUD**: A `type` without an explicit API block gets default list, get, create, update (PATCH), and delete operations
- 🎯 **Type-safe**: Built-in scalars, enums, composition, and validation rules
- 🔗 **Relationship modeling**: Express parent-child dependencies and composition patterns naturally

## Quick Start

### Requirements

- **Python 3.13+**

### Installation

**Using uv (recommended):**

```bash
# Install latest unreleased version directly from the repository
uv tool install git+https://github.com/henn1001/QSDL

# Update an existing installation
uv tool upgrade qsdl
```

**For development:**

```bash
git clone https://github.com/henn1001/QSDL && cd QSDL && bash dev.sh init
```

## Usage

### Basic Example

```bash
echo "type Project { name: String }" > project.qsdl
qsdl generate openapi -i project.qsdl -o srcgen/
```

### `qsdl generate`

```text
qsdl generate GENERATOR -i INPUT [-o OUTPUT] [-c CONFIG ...] [-S KEY=VALUE ...]
                                [--context PATH] [--prune-orphans]

Arguments:
  GENERATOR                 Built-in generator name or path to a custom generator.

Options:
  -i, --input PATH          Schema definition file (required).
  -o, --output PATH         Output directory. Defaults to srcgen/ next to the input.
  -c, --config PATH         JSON config file. Repeatable; later files win.
  -S, --set KEY=VALUE        Override one config field. Repeatable; wins over config files.
  --context PATH            Directory containing .qsdl. Defaults to the output directory.
  --prune-orphans           Remove obsolete QSDL-marked Java files (Spring only).
```

```bash
# Override config fields directly, no file needed
qsdl generate spring -i project.qsdl -S title=MyApp -S database=NO
```

Generation records the QSDL version in `.qsdl` automatically.

### Other commands

```bash
# List built-in generators
qsdl list

# Validate a schema and its imports without writing files
qsdl validate -i project.qsdl

# Inspect and author configuration
qsdl config show spring
qsdl config init spring -o config.json
qsdl config validate spring -c config.json
```

See the [CLI reference](./docs/cli.md) for detailed usage and [legacy metadata migration](./docs/cli.md#upgrade-from-legacy-metadata-files).

## Generator Overview

| Generator       | Purpose                  | Output                                        |
| --------------- | ------------------------ | --------------------------------------------- |
| **OpenAPI**     | REST API specification   | OpenAPI 3.1.0 YAML document               |
| **Spring Boot** | Java backend scaffolding | Spring entities, DTOs, services, repositories |
| **PostgreSQL**  | Database schema          | SQL schema scripts                            |
| **PlantUML**    | Architecture diagrams    | PlantUML class/ER diagrams                    |
| **i18n**        | Internationalization     | Language resource files                       |
| **Void**        | Parse & validate only    | No generated artifacts             |

## Documentation

Complete documentation is available in the [`docs/`](./docs/) folder. Start with:

- **[Overview](./docs/overview.md)** — Comprehensive guide to QSDL concepts and workflows (start here!)
- **[Full Documentation Index](./docs/README.md)** — Complete navigation for all topics

**Quick links to key topics:**

- [Language overview](./docs/core/language.md) — Syntax and type definitions
- [CLI usage](./docs/cli.md) — Command-line reference
- [Basic data modeling](./docs/guides/basic-data-modeling.md) — Design best practices

## Contributing

See [CONTRIBUTING.md](./CONTRIBUTING.md) for local setup, validation, documentation conventions, and pull-request expectations.

## Examples

Find the canonical generated Spring example in [`examples/00-pet-store/`](examples/00-pet-store/) and the source-only Spring compilation matrix in [`examples/README.md`](examples/README.md).

## Formal Specification

The complete QSDL grammar is specified in the TextX definition file:
[`src/qsdl/dsl/definition/entity.tx`](src/qsdl/dsl/definition/entity.tx)
