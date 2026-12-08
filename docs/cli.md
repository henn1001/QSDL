# CLI Reference

Use the `qsdl` command-line interface to validate schemas, generate code and specifications, inspect generator configuration, and manage custom generator plugins.

## Requirements and installation

QSDL requires **Python 3.13+**.

```bash
# Recommended: install with uv
uv tool install git+https://github.com/henn1001/QSDL

# Update an existing uv installation
uv tool upgrade qsdl

# Alternative: pipx or pip
pipx install git+https://github.com/henn1001/QSDL
pip install git+https://github.com/henn1001/QSDL
```

For local development from a clone, run `bash dev.sh init` (or `uv sync --all-extras`).

## Command synopsis

```text
qsdl generate GENERATOR -i INPUT [-o OUTPUT] [-c CONFIG ...] [-S KEY=VALUE ...]
                                [--context PATH] [--prune-orphans]
qsdl validate -i INPUT
qsdl config show GENERATOR
qsdl config init GENERATOR [-o FILE]
qsdl config validate GENERATOR [-c CONFIG ...] [-S KEY=VALUE ...]
qsdl list
qsdl --version
```

- **`GENERATOR`** — Builtin generator name (`openapi`, `spring`, `postgres`, `plantuml`, `i18n`, `void`) or a path to a custom generator (`.py` file or package directory with `__init__.py`). Unknown names fail with the list of available generators.
- **`-i, --input PATH`** — Path to the root `.qsdl` schema file (required for `generate` and `validate`).

## Commands

### `qsdl generate`

Parse and validate a schema, run the selected generator, and write artifacts to disk:

```bash
# Default output goes to srcgen/ next to the input file
qsdl generate openapi -i project.qsdl

# Write to a specific directory with inline config overrides
qsdl generate spring -i project.qsdl -o ./app -S title=MyApp -S database=NO
```

Options for `generate`:

| Option | Description |
| --- | --- |
| `-i, --input PATH` | Root `.qsdl` schema file (required). |
| `-o, --output PATH` | Output directory. Defaults to `srcgen/` next to the input file. |
| `-c, --config PATH` | JSON config file. Repeatable; later files override earlier ones. |
| `-S, --set KEY=VALUE` | Override one config field. Repeatable; last duplicate wins and always overrides `-c` files. |
| `--context PATH` | Directory containing `.qsdl`. Defaults to the resolved output directory. |
| `--prune-orphans` | Remove obsolete QSDL-marked Java files after a successful Spring write. |
| `--help` | Show command help and exit. |

### `qsdl validate`

Validate a schema and its relative imports without loading a generator or writing any files:

```bash
qsdl validate -i examples/05-complex/17-multifile-imports/schema.qsdl
```

`validate` checks all core syntax, semantic, and logical rules, ignoring generator-specific directive payload rules and validating `servers` URLs only in the root file.

Both `validate` and `generate` log progress and report independent schema errors on standard error, sorted by file and source position. If QSDL cannot read, parse, or link the schema, it reports a single blocking diagnostic and skips downstream checks. Schema errors exit with status `1` and prevent generator execution; a valid schema exits with `0` from `validate`.

Use `qsdl generate` when you also want to validate target-specific directive payloads (such as `@openapi`, `@spring`, or `@postgres`).

### `qsdl config`

Inspect, scaffold, and validate generator configurations without running a schema:

```bash
# Print default configuration as formatted JSON (enums use their JSON values)
qsdl config show spring

# Write defaults to a file (defaults to <generator>.json if -o is omitted)
qsdl config init spring -o config.json

# Validate config files and --set overrides together
qsdl config validate spring -c config.json -S database=NO
```

Configuration precedence is always:

```text
generator defaults < -c/--config files in command order < -S/--set overrides
```

With `-S KEY=VALUE`, scalar values are coerced to the field's declared type (`true`/`false` for booleans, member names or values for enums); container values (`list`, `dict`, etc.) must be JSON. Unknown keys fail and list valid keys.

See each generator's documentation for available options:

- [OpenAPI](./generators/openapi/README.md#configuration)
- [Spring Boot](./generators/spring/configuration.md)
- [PostgreSQL](./generators/postgres/README.md#configuration)
- [i18n](./generators/i18n/README.md#configuration)
- [PlantUML](./generators/plantuml/README.md), [Void](./generators/void/README.md) (no configuration options)

### `qsdl list` and `--version`

```bash
qsdl list       # Print builtin generator names
qsdl --version  # Print installed version (e.g. 6.8.0 or 6.8.1.dev12+gd850e89e9)
```

## Input files

QSDL schemas use the `.qsdl` extension and may include schema metadata (`title`, `version`, `description`, `servers`), `import` statements, `scalar`, `enum`, `base`, `type`, and `extend api` declarations.

```qsdl
import "./common.qsdl"

type Order {
  user: User!  // Type defined in common.qsdl
}
```

Import paths resolve relative to the importing file. See [Language Tour: Import](./core/language.md#import) for whole-file vs selective imports.

## Output

By default, QSDL **overwrites** existing output files on regeneration so generated code stays synchronized with your schema. Use `.qsdl` ignore rules to protect files you customize by hand.

### Pruning obsolete Spring files

```bash
qsdl generate spring -i schema.qsdl -o app --prune-orphans
```

After a successful Spring generation, `--prune-orphans` removes obsolete `.java` files under the output directory that begin with the [Spring ownership header](./generators/spring/README.md#regeneration-and-orphan-cleanup). Ignore patterns protect current artifacts from overwrites, but do not protect retired marked Java files from pruning. Generators without an orphan policy reject `--prune-orphans` before writing output or updating `.qsdl`.

### Output configuration

QSDL reads `<context>/.qsdl` before writing artifacts. `--context PATH` selects the context directory (relative paths resolve from the working directory), and the output directory must equal or lie inside the context. When `--context` is omitted, the resolved output directory is the context.

The optional `ignore` list takes gitignore-style patterns relative to the context. Pattern order matters: in the example below, QSDL skips files under `<context>/src/test/` except `SmokeTest.java`. If output goes into a subdirectory of the context, include that subdirectory in the pattern (for example, `app/src/test/**`).

```yaml
ignore:
  - 'src/test/**'
  - '!src/test/SmokeTest.java'
version: '6.8.0'
```

After a successful generation, QSDL creates or refreshes `version` in `<context>/.qsdl` with the running QSDL version—even if every generated artifact was ignored. Updating `version` preserves `ignore` entries, though YAML formatting and comments may not be preserved. QSDL does not lock `.qsdl` against concurrent writes; serialize runs if needed.

#### Upgrade from legacy metadata files

Before regenerating an older project, copy active patterns from `.qignore` (or `.qsdl-ignore`) into the `ignore` list of `.qsdl` in the same order:

- Use one YAML string per pattern.
- Single-quote patterns such as `*.java`, `!src/test/SmokeTest.java`, or anything YAML might interpret as syntax or a non-string value.
- Skip blank lines and comments.

QSDL does not read or auto-migrate `.qignore`, `.qsdl-ignore`, or `.qversion`. Drop `--write-version` from scripts; `.qversion` is no longer written.

## Custom generators

Any `GENERATOR` value that looks like a path (contains `/` or `\`, ends with `.py`, or exists on disk) loads as a custom generator instead of a builtin. A `.py` file or package directory (`__init__.py`) must export `generator`, an instance of `qsdl.generators.Generator`:

```bash
qsdl generate ./my_gen.py -i schema.qsdl -S greeting=hi
qsdl generate ./my_gen/ -i schema.qsdl -c my_gen.json
qsdl config show ./my_gen.py
```

A custom generator whose stem matches a builtin name (such as `./spring.py`) is rejected. Loading a plugin path executes Python code in the QSDL process; only reference paths you trust. See [Custom Generator Plugins](./generators/plugins.md) for the full contract.
