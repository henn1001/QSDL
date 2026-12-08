# Custom Generator Plugins

QSDL can load a generator from a `.py` file or Python package directory in addition to its built-in generators. Loading a plugin executes Python code in the QSDL process; only reference paths you trust.

## Plugin contract

A plugin must export one module-level object named `generator`, an instance of `qsdl.generators.Generator`:

```python
from dataclasses import dataclass
from pathlib import Path

from qsdl.artifacts import GeneratedFiles
from qsdl.dsl import Schema
from qsdl.generators import Generator
from qsdl.generators.base_config import BaseConfig


@dataclass
class GreetingConfig(BaseConfig):
    greeting: str = "Hello"
    enabled: bool | None = None


class GreetingGenerator(Generator):
    config_class = GreetingConfig

    def generate(
        self,
        schema: Schema,
        config: GreetingConfig,
        output_path: Path | None = None,
    ) -> GeneratedFiles:
        files = GeneratedFiles()
        if config.enabled is not False:
            files.add_text("greeting.txt", f"{config.greeting}, {len(schema.types)} types\n")
        return files


generator = GreetingGenerator()
```

QSDL validates this contract when loading the plugin:

- `generator` is an instance of `Generator`.
- `config_class` is a dataclass subclass of `BaseConfig`.
- `generate` accepts `schema`, `config`, and `output_path` in that order.
- The `config` parameter annotation matches `config_class`, and the return annotation is `GeneratedFiles`.
- Optional `directive_specs` is a tuple of valid `DirectiveSpec` objects.

`output_path` is the destination directory for the current run (`None` during `qsdl.core.build()`). Generators normally return a `GeneratedFiles` object and let `DirectoryWriter` handle writes and `.qsdl` ignore rules. A generator that merges with existing destination files (like `i18n`) can read from `output_path` when present.

Never store per-invocation `schema` or `config` state on the generator instance itself; keep request state inside `generate()` arguments or local variables.

## Reading model fields

Use `entity.generation_fields` when rendering `Base` and `Object` fields. `Base.fields` and `Object.fields` hold only source declarations (including `@ignore` fields), whereas `generation_fields` provides resolved inherited fields plus the synthetic Object `id`, with `@ignore` fields filtered out. Use `effective_fields` when you need resolved fields before `@ignore` filtering. See [Choose a field view](../guides/library-generation.md#choose-a-field-view).

## Directive definitions

A generator can declare `directive_specs` as a tuple of `DirectiveSpec` objects. Each spec defines an exact name (following [directive naming rules](../core/rules.md#identifiers--naming-conventions)), a non-empty tuple of supported QSDL owner classes, a decoder, and an optional typed value validator. Spec names must not collide with each other or with core directive names.

```python
from qsdl.dsl import DirectiveSpec, Scalar
from qsdl.dsl.directives import decode_string

LABEL = DirectiveSpec("plugin-label", (Scalar,), decode_string)
GreetingGenerator.directive_specs = (LABEL,)
```

Inside `generate()`, read custom nodes with `scalar.directives.get(LABEL)` and core directives through `owner.directive` (flags return `bool` such as `field.directive.is_read_only`; parameterized directives return a `Directive` node or `None`). For example, `operation.directive.path.value` holds the normalized route, and `operation.directive.method.origin` distinguishes `"source"` from `"synthetic"`. See [Inspect a completed schema](../guides/library-generation.md#inspect-a-completed-schema).

The decoder receives a `RawDirective` containing the directive name, parentheses presence, raw text, and source location, and should raise `ValueError` for invalid payloads. Keep compound decoded values immutable.

QSDL binds `directive_specs` across the root schema and all imports before running `generate()`. Malformed payloads or unsupported owner declarations fail with a semantic diagnostic at the directive. Other generators leave unknown names opaque unless they declare their own spec for them. When invoking a generator directly in Python, pass `directive_specs=generator.directive_specs` to [`parse_schema()`](../guides/library-generation.md#invoke-a-generator-directly).

## File and package plugins

Pass either a `.py` file or a package directory containing `__init__.py` as `GENERATOR`:

```bash
qsdl generate ./greeting.py -i schema.qsdl -o generated
qsdl generate ./greeting_plugin -i schema.qsdl -o generated
```

A plugin whose basename matches a built-in generator name (such as `./spring.py`) is rejected.

QSDL resolves the entry path, loads it under a deterministic SHA-256 module name (supporting relative imports inside package plugins), and caches the loaded definition for the process lifetime. Restart the process after editing plugin code.

## Configuration

`config_class` defines the plugin's configuration schema and works with all `qsdl config` commands and `--set` overrides:

```bash
qsdl config show ./greeting.py
qsdl config init ./greeting.py -o greeting.json
qsdl config validate ./greeting.py -c greeting.json -S greeting=Hi
qsdl generate ./greeting.py -i schema.qsdl -c greeting.json -S enabled=false
```

Precedence is `dataclass defaults < -c files in order < -S overrides`. QSDL resolves postponed annotations with `typing.get_type_hints()` and coerces `--set` values for strings, booleans, integers, floats, enums, `Annotated`, unions (use `none` or `null` for `None`), `Literal`, and JSON-encoded containers (`list`, `set`, `frozenset`, `tuple`, `dict`):

```bash
-S enabled=false
-S retries=3
-S locales='["en", "de"]'
```

## Errors and debugging

Resolution, JSON, config-key, coercion, and `dacite` errors exit cleanly with status `1`. Unhandled exceptions raised inside `generate()` keep their full Python traceback to make plugin debugging straightforward.

See the [CLI Reference](../cli.md) for command options and [Library Generation](../guides/library-generation.md) for the `GeneratedFiles` API.
