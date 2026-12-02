# QSDL Rules & Requirements

This document defines all constraints, invariants, and validation rules for the QSDL language.
Rules are organized by category and may be referenced by their rule identifier (e.g., `SEM-101`, `LOG-302`).

## Notation

- **[SYN-NNN]** — Syntax/Grammar rules (lexical syntax is enforced by `entity.tx`; naming style is validated by processors)
- **[SEM-NNN]** — Semantic/DSL rules (enforced by processors/validators)
- **[LOG-NNN]** — Logical rules (checked after model construction)

---

## Part 1: Syntax & Naming Rules

### Identifiers & Naming Conventions

| ID      | Element                | Rule                                                          | Reference               |
| ------- | ---------------------- | ------------------------------------------------------------- | ----------------------- |
| SYN-001 | Scalar names           | Must use `PascalCase`                                         | `validate_type_names`   |
| SYN-002 | Enum names             | Must use `PascalCase`                                         | `validate_type_names`   |
| SYN-003 | Base names             | Must use `PascalCase`                                         | `validate_type_names`   |
| SYN-004 | Object names           | Must use `PascalCase`                                         | `validate_type_names`   |
| SYN-005 | Enum values            | Must use `ALL_CAPS`, with optional underscore-separated words | `validate_type_names`   |
| SYN-006 | Field names            | Must use `camelCase` or `snake_case`                          | `validate_member_names` |
| SYN-007 | Operation names        | Must use `camelCase` or `snake_case`                          | `validate_member_names` |
| SYN-008 | Argument names         | Must use `camelCase` or `snake_case`                          | `validate_member_names` |
| SYN-009 | Directive names        | Must use `camelCase`, `snake_case`, or `kebab-case`           | Owner directive binding |
| SYN-010 | Namespace values       | Must be one alphanumeric identifier beginning with a letter   | `validate_namespaces`   |

### Uniqueness Constraints

| ID      | Element                    | Scope    | Rule                                                                                                                        |
| ------- | -------------------------- | -------- | --------------------------------------------------------------------------------------------------------------------------- |
| SEM-101 | Type names                 | Global   | All type names (`Object`, `Base`, `Enum`, `Scalar`) must be unique across the entire schema                                 |
| SEM-102 | Field names within a type  | Per-type | Field names must be unique within a single `Base` or `Object` (including inherited fields)                                  |
| SEM-103 | Enum values within an Enum | Per-enum | Enum values must be unique within a single `Enum` declaration                                                               |
| SEM-104 | Operation names/IDs        | Global   | Operation names (operation IDs) must be unique across all `Api` containers, including generated CRUD operations             |
| SEM-105 | Operation routes           | Global   | Custom and generated operation routes are identified by HTTP method and normalized URI template and must be globally unique |

---

## Part 2: Type-Specific Rules

### Scalar Rules

| ID      | Rule                                                                                                         | Notes                                    |
| ------- | ------------------------------------------------------------------------------------------------------------ | ---------------------------------------- |
| SEM-201 | Scalars are leaf types and cannot be extended                                                                | Scalars do not support `extends`         |
| SEM-202 | Builtin scalars: `Int`, `Long`, `Float`, `Double`, `String`, `Boolean`, `Date`, `Datetime`, `Object`, `Void` | Generators may map these to target types |

### Enum Rules

| ID      | Rule                                                                | Notes                         |
| ------- | ------------------------------------------------------------------- | ----------------------------- |
| SEM-301 | An Enum must contain **at least one value**                         |                               |
| SEM-302 | Enum values are constrained domain values (immutable in generators) |                               |
| SEM-303 | Enums may have optional namespace via `@namespace(...)`             | The value must follow SYN-010 |

### Base Rules

| ID      | Rule                                                                            | Notes                                                                                                |
| ------- | ------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------- |
| SEM-401 | Base types define reusable field collections                                    | Used for inheritance and nested value composition; relationship directives are Object-only (SEM-706) |
| SEM-402 | Base may extend zero or more other Bases (linear inheritance chain recommended) | `extends Base1, Base2, ...`                                                                          |
| SEM-404 | Bases do not receive automatic CRUD generation                                  | Bases may be nested field types or operation request/response schemas                                |
| SEM-405 | Bases may have an optional namespace via `@namespace(...)`                      | The value must follow SYN-010                                                                        |

### Object Rules

| ID      | Rule                                                         | Notes                                 |
| ------- | ------------------------------------------------------------ | ------------------------------------- |
| SEM-501 | Object represents a primary domain entity                    | Typically drives CRUD generation      |
| SEM-502 | Object may extend zero or more Bases                         | `extends Base1, Base2, ...`           |
| SEM-503 | Object may contain an optional `extend api { ... }` block    | Customizes or suppresses default CRUD |
| SEM-505 | Objects may have an optional namespace via `@namespace(...)` | The value must follow SYN-010         |

### Field Rules

| ID      | Rule                                                                            | Notes                                                                |
| ------- | ------------------------------------------------------------------------------- | -------------------------------------------------------------------- |
| SEM-601 | A Field references a `ValueType` (Scalar, Enum, Base, or Object)                | `name : Type` or `name : [Type]` or `name : Type!`                   |
| SEM-602 | A Field may be **required** (`!` suffix)                                        | Indicates non-null in generated schemas                              |
| SEM-603 | A Field may be **array** (`[...]` wrapper)                                      | Indicates a collection type                                          |
| SEM-604 | A Field may be **read-only** (`@readOnly`)                                      | Not settable in input/write contexts                                 |
| SEM-605 | A Field may be **write-only** (`@writeOnly`)                                    | Not visible in output/read contexts                                  |
| SEM-606 | A Field cannot be both `@readOnly` and `@writeOnly`                             | Logically conflicting                                                |
| SEM-607 | A Field may override an inherited field via `@override`                         | Required if parent Base defines the same field name                  |
| SEM-608 | A Field without `@override` cannot redefine an inherited field                  | Will raise validation error                                          |
| SEM-609 | Object fields, including inherited Base fields, cannot use `id`, `uid`, or `iv` | Reserved by generated entity metadata; standalone Bases may use `id` |
| SEM-610 | A Field marked `@query` or `@queryList` must reference a Scalar or Enum         | Query fields cannot expose structured Object or Base values          |
| SEM-611 | `@opaque` may be used only on a Field whose value type is a Base                | Opaque storage applies to reusable Base values                       |

### Relationship Rules

| ID      | Rule                                                                         | Notes                                                      |
| ------- | ---------------------------------------------------------------------------- | ---------------------------------------------------------- |
| SEM-701 | `@composition` marks a parent-child relationship                             | Field value must be `[Object]!` (required array)           |
| SEM-702 | `@aggregation` marks an independent relationship                             | Field value must be `[Object]!` (required array)           |
| SEM-703 | A Field cannot be both `@composition` and `@aggregation`                     | Mutually exclusive                                         |
| SEM-704 | Composition/aggregation fields must reference Objects (not Base or Scalar)   | Relationship targets must be concrete types                |
| SEM-705 | A Field cannot reference the Object or Base that declares it                 | Self-referential model fields are not supported            |
| SEM-706 | Composition and aggregation directives may be declared only on Object fields | Base types cannot declare relationship directives          |
| SEM-707 | An Object may use a given relationship kind and target Object only once      | Duplicate `(target, relationship kind)` pairs are rejected |

### Api & Operation Rules

| ID      | Rule                                                                          | Notes                                                                                   |
| ------- | ----------------------------------------------------------------------------- | --------------------------------------------------------------------------------------- |
| SEM-801 | An Api may contain zero or more Operations                                    | Empty top-level APIs are no-ops; empty object APIs suppress automatic CRUD              |
| SEM-802 | An Operation defines an HTTP endpoint (method, path, parameters, return type) | `name(args) : ReturnType`                                                               |
| SEM-803 | A custom Operation must specify `@path(...)` to define the URI template       | Required; no default path is derived from the operation name                            |
| SEM-804 | An Operation may specify `@method(...)` to define HTTP verb                   | Valid unquoted tokens: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`                                   |
| SEM-805 | An Operation may be marked `@pagination` to indicate list pagination support  | Must return an Object or Base                                                           |
| SEM-806 | An Operation may declare response headers via `@headers(...)`                 | Headers are metadata on the HTTP response                                               |
| SEM-807 | An Api can be used **multiple times** in a schema                             | Multiple Api blocks define separate custom endpoints                                    |
| SEM-808 | An Api can be used **once inside an Object** via `extend api { ... }`         | Customizes or suppresses auto-generated CRUD operations                                 |
| SEM-809 | Api endpoints must specify **unique routes** across all operations            | A route is `(HTTP method, normalized URI template)`; different methods may share a path |
| SEM-810 | APIs may have an optional namespace via `@namespace(...)`                     | The value must follow SYN-010                                                           |
| SEM-811 | A custom Operation may declare one response code with `@status(integer)` | An unquoted integer from 100 through 599 inclusive; no registry, method, or response type restriction |

Custom operations default to `200` when `@status` is absent. Generated operations use the same defaults at root and nested routes: create uses `201`; delete and relationship add/remove use `204`; get, list, and update use `200`. The response code does not change the declared body or headers.

### Argument Rules

| ID      | Rule                                                                                                                       | Notes                                                                                                                                 |
| ------- | -------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| SEM-901 | An Argument defines an Operation parameter                                                                                 | `name : Type`, `name : [Type]`, `name : Type!`                                                                                        |
| SEM-902 | An Argument may be **required** (`!` suffix)                                                                               | Indicates mandatory parameter                                                                                                         |
| SEM-903 | An Argument may be **query** (`?` suffix)                                                                                  | Explicit query location takes precedence over method defaults; cannot be combined with `^`                                            |
| SEM-904 | An Argument may be **header** (`^` suffix)                                                                                 | Explicit header location takes precedence over method defaults; cannot be combined with `?`                                           |
| SEM-905 | An Argument without explicit location (`?` or `^`) is inferred from context                                                | Path placeholders are always path parameters; otherwise GET uses query, POST/PUT/PATCH use body, and DELETE's body default is invalid |
| SEM-906 | A query-marked Base Argument, or a Base Argument on an operation without `@method`, may contain only Scalar or Enum fields | The omitted method defaults to GET; flattened Base fields cannot contain Object or Base values                                        |
| SEM-907 | An Operation with an Object or Base Argument may have at most one unlocated Argument                                       | An unlocated Argument is neither query (`?`) nor header (`^`); explicit locations do not count                                        |
| SEM-908 | A DELETE Operation cannot contain an unlocated/body Argument                                                               | Use a path placeholder, `?`, or `^` instead of a request body                                                                         |

---

## Part 3: Logical & Validation Rules

### Inheritance & Overriding

| ID      | Rule                                                                                                                                                    |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| LOG-101 | All inherited fields from supertypes must appear in the flattened field list of a type                                                                  |
| LOG-102 | If a child type redefines an inherited field name, it **must** use `@override`                                                                          |
| LOG-103 | An `@override` field replaces an inherited field with the same name. A changed value type is allowed, but a warning is emitted during model processing. |

### Directive & Metadata

| ID      | Rule                                                                                                                                     |
| ------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| LOG-201 | Core directives take effect on their supported declarations in any order. The selected generator can declare additional names and supported owners. |
| LOG-202 | Source directives are retained in source order. Names not recognized on a declaration remain opaque, unless the selected generator declares the name but rejects the owner. |
| LOG-203 | Each exact directive name may occur at most once per declaration. The semantic error points to the second occurrence. |
| LOG-204 | Invalid payloads for recognized directives are semantic errors at the offending directive. Core flags reject parentheses, except for the presence-based `@force-generate`. |

See [Inspect a completed schema](../guides/library-generation.md#inspect-a-completed-schema) for directive values and origins.

### Schema Header Ordering

| ID      | Rule                                                                                                                                                                                                                                 |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| LOG-301 | Schema header fields, when provided, must appear in this order: `title`, `version`, `description`, `servers`                                                                                                                         |
| LOG-302 | All schema header fields are **optional**. Omitted `servers` defaults to `["/api/v1"]` in the processed model; provided values may be relative paths or absolute HTTP(S) URLs, with trailing slashes normalized away except for `/`. |

### Import & Composition

| ID      | Rule                                                                                                                                                          |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| LOG-401 | Schemas may import other `.qsdl` files via `import "path/to/file.qsdl"` or `import { Name, Other } from "path/to/file.qsdl"`. Named imports expose only the listed declarations owned by the target file. References use the declaring file's visible names; paths are resolved relative to the importing file and must use the `.qsdl` extension |
| LOG-402 | Imported types are merged into the parent schema namespace once per canonical physical file; duplicates from distinct files cause a validation error          |
| LOG-403 | Circular imports are **not allowed** and are rejected with a semantic error that includes the import chain                                                    |

---

## Summary Table (Cross-Reference)

For quick lookup, here is a subset of high-impact rules:

| Category                 | High-Impact Rules                           |
| ------------------------ | ------------------------------------------- |
| **Naming**               | SYN-001 through SYN-010                     |
| **Uniqueness**           | SEM-101, SEM-102, SEM-103, SEM-104, SEM-105 |
| **Inheritance**          | SEM-402, SEM-502, LOG-102                   |
| **Relationships**        | SEM-701 through SEM-707                     |
| **Required Constraints** | SEM-301 (Enum)                              |
| **Field Directives**     | SEM-604 through SEM-611                     |
| **Operation Arguments**  | SEM-903 through SEM-908                     |

---

## Notes for Implementation

- Rules prefixed **SYN-** describe syntax constraints. Lexical syntax is enforced by the TextX grammar (`src/qsdl/dsl/definition/entity.tx`); naming style checks are performed by processors as noted above.
- Rules prefixed **SEM-** are enforced by DSL processors (`src/qsdl/dsl/processors/`).
- Rules prefixed **LOG-** are enforced by post-processing validators and semantic checks.
- See `src/qsdl/dsl/util.py` for helper functions that implement many of these rules.
- Generator-specific mappings (e.g., how a Scalar maps to OpenAPI type) are **not** constrained here; they belong in generator-specific documentation.
