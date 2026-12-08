# Glossary

Core terms used across QSDL schemas, the CLI, and generator output.

- **Aggregation (`@aggregation`):** A many-to-many link between two `type` declarations (`[Target]! @aggregation`) where both sides keep independent lifecycles. Produces nested list, `/add`, and `/remove` routes and a SQL join table.
- **Api (`extend api`):** A container for custom HTTP operations, declared either at top level or inside a `type`. An empty `extend api {}` inside a `type` suppresses automatic CRUD.
- **Argument:** An input parameter on a custom `Operation`. Modifiers (`!`, `[...]`, `?`, `^`) control requiredness, multiplicity, and HTTP location (query, header, or body).
- **Base (`base`):** A reusable field shape / value object without an independent ID or automatic CRUD. Flattened into parent tables by default unless marked `@opaque` or used as an array.
- **Composition (`@composition`):** A parent-child ownership relationship (`[Child]! @composition`). Nests child CRUD routes under the parent and places a foreign key on the child table.
- **Context (`.qsdl`):** The directory containing `.qsdl`, defaulting to the output directory unless overridden via `--context`. Stores `ignore` patterns and the last QSDL `version` used to write artifacts.
- **Directive (`@name`):** An annotation on a declaration, field, API, or operation. Core directives are validated for all targets; target directives (`@openapi`, `@spring`, `@postgres`, `@spring-package`, `@spring-controller`) bind only when that target is selected.
- **Effective fields (`effective_fields`):** Ordered tuple of a `Base` or `Object`'s inherited fields, source fields, and (for objects) generated `id`, before `@ignore` filtering.
- **Enum (`enum`):** A closed set of unquoted `ALL_CAPS` constants.
- **Generation fields (`generation_fields`):** Ordered tuple of `effective_fields` with `@ignore` fields removed. Generators read this view when emitting code and specs.
- **Object (`type`):** A primary domain entity. Receives a generated `id` and automatic CRUD endpoints unless customized or suppressed with `extend api`.
- **Opaque (`@opaque`):** Marks a single `base` field to persist as one `JSONB` column rather than flattening its inner fields into columns.
- **Operation:** A single HTTP endpoint inside `extend api`, requiring `@path` and defaulting to `GET` and status `200`.
- **Orphan pruning (`--prune-orphans`):** Removes obsolete generated `.java` files under a Spring output directory that start with QSDL's ownership header.
- **Scalar (`scalar`):** A primitive leaf type. Built-in scalars are `Int`, `Long`, `Float`, `Double`, `String`, `Boolean`, `Date`, `Datetime`, `Object`, and `Void`.
