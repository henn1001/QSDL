# CLI Reference

This document describes the QSDL command-line interface, options, input/output handling, and configuration.

## Overview

Use the QSDL CLI to validate schemas, generate code and specifications, and manage generator configuration.

```
qsdl generate GENERATOR -i INPUT [OPTIONS]
qsdl validate -i INPUT
qsdl config (show | init | validate) GENERATOR [...]
qsdl list
```

Where:

- **GENERATOR** — A builtin generator name (`openapi`, `spring`, `postgres`, `plantuml`, `i18n`, `void`) or a path to a custom generator (a `.py` file or a package directory with an `__init__.py`). Unknown names fail with the list of available generators.
- **INPUT** — Path to a `.qsdl` schema file (required for generation and validation).

## Installation

The `qsdl` command is installed automatically when you install the QSDL package:

```bash
# Via uv
uv tool install git+https://github.com/henn1001/QSDL

# Via pip/pipx
pip install git+https://github.com/henn1001/QSDL
pipx install git+https://github.com/henn1001/QSDL
```

After installation, the `qsdl` command is available in your PATH.

## Usage

### Basic Example

Generate OpenAPI specification from a schema:

```bash
qsdl generate openapi -i myschema.qsdl
```

This outputs files to `srcgen/` next to the input file.

### Validate a Schema

From the repository root, run:

```bash
qsdl validate -i examples/05-complex/17-multifile-imports/schema.qsdl
```

`validate` checks the root file and its relative imports without loading a generator or writing artifacts. It ignores generator-specific directive payload rules and validates `servers` URLs only in the root file.

Both `validate` and `generate` log schema-loading and validation progress and report independent schema errors in file and source-position order on standard error. Diagnostics use color in a terminal and keep the same text format when redirected. If QSDL cannot read, parse, or link the schema, both commands report a single blocking diagnostic and skip downstream validation. Schema errors exit with status `1` and prevent generator invocation and artifact writes. A valid schema exits with status `0` from `validate`.

`generate` also checks the selected generator's directive definitions. Use `validate` to check core rules without entering the generation pipeline. See [language rules](./core/rules.md) for the constraints checked by both commands.

### Show a Generator's Default Configuration

Print the default configuration for a generator as formatted JSON:

```bash
qsdl config show spring
```

Write it directly to a file to use as a starting point:

```bash
qsdl config init spring -o config.json
qsdl generate spring -i myschema.qsdl -c config.json
```

### Specifying Output Directory

```bash
qsdl generate spring -i myschema.qsdl -o ./src/
```

### Using Configuration Files

Config files are JSON. `-c` is repeatable; later files override earlier ones:

```bash
qsdl generate spring -i myschema.qsdl -c base.json -c override.json -o ./generated/
```

### Overriding Single Fields with --set

`-S/--set KEY=VALUE` overrides one generator config field without a file. It is repeatable and always wins over `-c` files:

```bash
qsdl generate spring -i myschema.qsdl -S title=MyApp -S database=NO
qsdl generate postgres -i myschema.qsdl -S table_prefix=app_
```

Keys are the generator's config field names; values are coerced to the declared type (`true`/`false` for booleans, member names for enums). Unknown keys fail and list the valid keys. Validate a combination without generating:

```bash
qsdl config validate spring -c config.json -S database=NO
```

## Options

```
qsdl generate GENERATOR -i INPUT [OPTIONS]

Arguments:
  GENERATOR                   Builtin generator name or path to a custom generator
                              (.py file or package directory).

Options:
  -i, --input PATH            Schema definition file (required).
  -o, --output PATH           Output folder. Default: 'srcgen/' next to the input file.
  -c, --config PATH           JSON config file. Repeatable; later files win.
  -S, --set KEY=VALUE         Override one config field. Repeatable; wins over files.
  --context PATH              Directory containing .qsdl. Defaults to the output directory.
  --prune-orphans             Remove obsolete generated Java files (Spring only).
  --help                      Show this message and exit.
```

### Arguments

**`GENERATOR`** — Which generator to use: a builtin name or a path to a custom generator file/directory. Custom generators must export `generator`, an instance of `qsdl.generators.Generator`; loading a path executes that code.

**`INPUT`** — Path to your `.qsdl` schema file, via `-i/--input`. Required for generation and validation.

### Options

**`-o, --output PATH`** — Where to write generated files. Defaults to `srcgen/` next to the input file.

**`-c, --config PATH`** — Path to a JSON configuration file with generator-specific options. Repeatable; later files override earlier ones. See [Configuration](#configuration) for details.

**`-S, --set KEY=VALUE`** — Override a single config field. Repeatable; overrides everything from `-c` files. Values are coerced to the field's declared type.

**`--context PATH`** — Directory containing the shared `.qsdl` file. Defaults to the output directory. See [Output configuration](#output-configuration).

**`--prune-orphans`** — Remove obsolete generated Java files after a successful Spring write. Off by default; this is a per-run flag, not a `--set` value. Generators without a cleanup policy reject it before writing output or updating `.qsdl`.

**`qsdl config show GENERATOR`** — Print the default JSON configuration. Enums are printed using their JSON values.

**`qsdl config init GENERATOR -o FILE`** — Write the default JSON configuration to a file.

**`qsdl config validate GENERATOR [-c ...] [-S ...]`** — Validate config files and overrides without generating.

**`qsdl list`** — List available builtin generators.

**`--version`** — Print the installed QSDL version and exit. Builds from an exact release tag report the release number (for example, `6.6.0`). Builds from later commits report a development version with the commit distance and short hash (for example, `6.6.1.dev12+gd850e89e9`).

**`--help`** — Show help text and exit.

## Input Files

### Schema File Format

QSDL schema files use the `.qsdl` extension. A minimal valid schema:

```qsdl
type User {
  name: String!
  email: String
}
```

Schema files may contain:

- **Type definitions** (`type`, `base`, `enum`)
- **API definitions** (`api`, `extend api`)
- **Directives** (annotations like `@readOnly`, `@namespace`)
- **Imports** (reference other `.qsdl` files)
- **Schema metadata** (title, version, description, servers)

For complete syntax, see [Language overview](./core/language.md).

### File Imports

QSDL schemas can be modular. Use `import` to include types from other files:

```qsdl
import "./common.qsdl"
import "./domain/users.qsdl"

type Order {
  user: User!  # Type defined in common.qsdl
}
```

When you provide a schema file with imports, QSDL resolves all imports automatically.

## Output

### File Overwriting and Protection

By default, QSDL **overwrites** existing output files on regeneration. This is intentional—it ensures your generated code stays synchronized with your schema.

However, you may want to **protect certain files** from being overwritten after you've added custom code to them.

### Pruning obsolete Spring files

```bash
qsdl generate spring -i schema.qsdl -o app --prune-orphans
```

QSDL removes only obsolete `.java` files under the selected output directory that start with the [current Spring ownership header](./generators/spring/README.md#regeneration-and-orphan-cleanup). Ignore patterns protect current artifacts from overwrites, but do not protect retired marked Java files from pruning.

### Output configuration

QSDL reads `<context>/.qsdl` before writing artifacts. `--context PATH` selects the generation context; relative paths resolve from the working directory. The output must be inside the context or equal to it. When omitted, the context is the resolved output directory.

The optional `ignore` list contains gitignore-style patterns relative to the context. Order matters: in this example, QSDL skips files under `<context>/src/test/` except `SmokeTest.java`. If output is in a subdirectory of the context, include the subdirectory in the pattern (for example, `app/src/test/**`).

```yaml
ignore:
  - 'src/test/**'
  - '!src/test/SmokeTest.java'
version: '6.8.0'
```

After successful generation, QSDL creates or refreshes `version` with the running version, even if every artifact was ignored. The update preserves the ignore list but may change YAML formatting or remove comments. QSDL does not protect concurrent access to `.qsdl`; serialize generation and edits if you need that guarantee. The version is not a batch-success marker.

#### Upgrade from legacy metadata files

Before regenerating, copy the active patterns from `.qignore` (or `.qsdl-ignore` if you used that instead) into the `ignore` list in the same order. Use one YAML string per pattern; single-quote patterns such as `*.java`, `!src/test/SmokeTest.java`, or any pattern YAML could interpret as syntax or a non-string value. Skip blank lines and comments. QSDL does not read or migrate the legacy files. Drop `--write-version` from scripts; `.qversion` is no longer written.

## Configuration

Generators support configuration via JSON files and `--set` overrides. Precedence is: defaults < `-c` files in order < `--set`. Pass config files with `-c`:

```bash
qsdl generate spring -i schema.qsdl -c config.json -o ./generated/
```

QSDL loads the JSON file, merges it with defaults, and applies the configuration to the generator.

For generator-specific configuration options, see the documentation for each generator:

- **[OpenAPI Configuration](./generators/openapi/README.md)** — Options for OpenAPI spec generation
- **[Spring Boot Configuration](./generators/spring/README.md)** — Packages, database, auditing, and more
- **[PostgreSQL Configuration](./generators/postgres/README.md)** — Schema file names and table prefixes
- **[PlantUML Configuration](./generators/plantuml/README.md)** — (No configuration options)
- **[i18n Configuration](./generators/i18n/README.md)** — (No configuration options)
- **[Void Configuration](./generators/void/README.md)** — (No configuration options)

### Custom Generators

Any `GENERATOR` argument that looks like a path (contains a separator, ends in `.py`, or exists on disk) loads as a custom generator instead of a builtin. A single `.py` file or a package directory (with `__init__.py`) must export one `generator`: a `qsdl.generators.Generator` instance. The supplied adapter makes the contract concise:

```python
from qsdl.generators import Generator


class MyGenerator(Generator):
    config_class = Config

    def generate(self, schema: Schema, config: Config, output_path: Path | None) -> GeneratedFiles: ...


generator = MyGenerator()
```

`Config` must be a `BaseConfig` dataclass. `generate` must accept exactly `schema`, that exact `Config` type, and `output_path`, and be annotated to return `GeneratedFiles`. `-c` and `-S` validate against `Config`.

```bash
qsdl generate ./my_gen.py -i schema.qsdl -S greeting=hi
qsdl generate ./my_gen/ -i schema.qsdl -c my_gen.json
qsdl config show ./my_gen.py
```

A custom generator whose file stem matches a builtin name is rejected. Loading a path executes arbitrary code; only reference paths you trust. See [Custom generator plugins](./generators/plugins.md) for the complete contract, loading behavior, configuration, and error policy.

## Next Steps

- [Overview](./overview.md) — Understand QSDL concepts
- [Language overview](./core/language.md) — Learn the QSDL syntax
- [Generators overview](./generators/README.md) — Detailed generator documentation
