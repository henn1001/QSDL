# Library Generation

QSDL's Python API separates schema parsing and generation from filesystem writes. Use `qsdl.core.build()` when generated files should stay in memory, and `DirectoryWriter` (or `qsdl.core.generate()`) when writing to disk.

## Build in memory

Pass a schema string with `raw_schema`:

```python
from qsdl.core import build

files = build(
    generator_name="openapi",
    raw_schema="type User { name: String }",
)

openapi_yaml = files.text("openapi.yaml")
```

Or read from a file path (required when the schema uses `import`). Optional `config_path` and `config` arguments mirror `-c` and `-S`, with `config` taking precedence:

```python
from pathlib import Path

from qsdl.core import build

files = build(
    generator_name="spring",
    input_path=Path("schema.qsdl"),
    config_path=Path("generator.json"),
    config={"database": "NO"},
)
```

Inspect `GeneratedFiles` without touching disk:

```python
if files.exists("openapi.yaml"):
    yaml_text = files.text("openapi.yaml")

for path in files.paths():
    print(path)
```

Use `files.text(path)` for text artifacts and `files.bytes(path)` for binary artifacts (such as PlantUML PNGs):

```python
files = build(generator_name="plantuml", raw_schema="type User { name: String }")
png = files.bytes("plantuml.overview.png")
```

## Invoke a generator directly

`build()` and `generate()` activate the selected generator's `directive_specs` automatically. On schema validation errors, they raise `qsdl.dsl.diagnostics.SchemaValidationError`, whose `.diagnostics` tuple contains all collected core and generator-specific diagnostics (or a single blocking diagnostic if reading, parsing, or linking failed).

When calling a generator instance directly, pass its `directive_specs` to `parse_schema()`. Direct calls fail fast by default; pass `collect_errors=True` to collect diagnostics like `build()`:

```python
from qsdl.dsl.textx import parse_schema
from qsdl.generators.openapi import generator

schema = parse_schema(
    raw_schema='scalar Token @openapi("string, format: uuid")\ntype User { token: Token }',
    directive_specs=generator.directive_specs,
)
files = generator.generate(schema, generator.config_class())
```

Without `directive_specs`, `parse_schema()` binds only core directives; generator annotations remain accessible by name as opaque nodes, but typed lookups return `None`. Definitions apply only to that parse and its imports. See [Directive definitions](../generators/plugins.md#directive-definitions) for custom plugin specs.

## Inspect a completed schema

`parse_schema()` attaches directive nodes with origin metadata (`"source"` vs `"synthetic"`):

```python
from qsdl.dsl.textx import get_children_of_operation, parse_schema

schema = parse_schema(raw_schema='extend api { run(): String @path("run") }')
(run,) = get_children_of_operation(schema)
assert run.directive.path.value == "/run"
assert run.directive.path.origin == "source"
assert run.directive.method.value == "GET"
assert run.directive.method.origin == "synthetic"
```

### Choose a field view

`Base.fields` and `Object.fields` contain **only** source-declared fields, including fields marked `@ignore`. Use `effective_fields` for resolved inherited fields plus generated Object IDs before `@ignore` filtering, and `generation_fields` for the filtered view that generators render. Both views are ordered tuples pointing to the original declaration nodes:

```python
from qsdl.dsl.textx import get_children_of_object, parse_schema

schema = parse_schema(
    raw_schema="""
base Named { label: String }
type Item extends Named {
    notes: String @ignore
    count: Int
}
"""
)
(item,) = get_children_of_object(schema)
assert [field.name for field in item.fields] == ["notes", "count"]
assert [field.name for field in item.effective_fields] == ["id", "label", "notes", "count"]
assert [field.name for field in item.generation_fields] == ["id", "label", "count"]
assert item.effective_fields[1].parent is item.supertypes[0]
```

If an `@override` field is marked `@ignore`, `generation_fields` omits the field rather than falling back to the inherited declaration.

## Materialize output

Use `DirectoryWriter` to write an in-memory `GeneratedFiles` collection to disk:

```python
from pathlib import Path

from qsdl.writer import DirectoryWriter

report = DirectoryWriter(Path("srcgen")).write(files)
```

`write()` returns a `WriteReport` with `written` and `skipped` tuples of `PurePosixPath`.

For one-step generation to disk, `qsdl.core.generate()` combines `build()` and `DirectoryWriter` (note that `output_path` is positional and `generate()` returns `None`):

```python
from pathlib import Path

from qsdl.core import generate

generate(Path("srcgen"), generator_name="openapi", raw_schema="type User { name: String }")
```

## Output rules

- Artifact paths are relative POSIX paths, independent of the host OS.
- Adding duplicate artifact paths to `GeneratedFiles` (`add()` / `extend()`) raises an error rather than silently overwriting.
- `DirectoryWriter` reads `ignore` from `<context>/.qsdl` and writes `version` there after a successful write. Pass `context_path` to `DirectoryWriter` or `core.generate()` when `.qsdl` lives in an enclosing directory; see [Output configuration](../cli.md#output-configuration).
- Pass `prune_orphans=True` to `write()` or `core.generate()` to remove obsolete files matching the generator's `OrphanPolicy` (supported by [Spring](../generators/spring/README.md#regeneration-and-orphan-cleanup)).
- Every `build()` call instantiates a fresh generator configuration so calls never share config mutations.
