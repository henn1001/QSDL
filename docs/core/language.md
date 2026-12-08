# QSDL Language Tour

QSDL is a GraphQL-inspired DSL implemented with TextX. The formal grammar lives in [`src/qsdl/dsl/definition/entity.tx`](../../src/qsdl/dsl/definition/entity.tx); this page tours every language construct with examples. For exact validation and naming constraints, see [Rules & Requirements](./rules.md).

## File structure and comments

A `.qsdl` file consists of optional imports, an optional metadata header, and any number of top-level declarations:

```qsdl
import "./common.qsdl"

title: "Project API"
version: "1.0"
description: "Manage projects and tasks."
servers: ["https://api.example.com/v1"]

// Line comments start with //
type Project {
    name: String!
}
```

### Schema header

All header fields are optional, and when provided must appear in the order `title`, `version`, `description`, `servers`:

- **`title`** — Human-readable schema or API title (`"..."`).
- **`version`** — Version string (for example `"1.0"`).
- **`description`** — Single-line (`"..."`) or triple-quoted multiline (`"""..."""`) text. The same description syntax can precede `enum`, `base`, `type`, `field`, `extend api`, and operations anywhere in QSDL.
- **`servers`** — List of base paths starting with `/` or absolute `http://` / `https://` URLs. Trailing slashes are stripped (except `/`). Defaults to `["/api/v1"]` when omitted.

```qsdl
description: """
A multiline
schema description.
"""
```

## Import

```text
import STRING
import { Name, Other } from STRING
```

Split larger schemas across files with `import`:

- **Whole-file import (`import "./common.qsdl"`):** Exposes all visible declarations from the target file, respecting any named imports inside that file.
- **Selective import (`import { Order } from "./orders.qsdl"`):** Exposes only the listed `scalar`, `enum`, `base`, or `type` declarations owned by the target file. References inside those declarations (including typed `@headers`) still resolve against the target file's own visibility, without leaking transitive dependencies into the importer's scope. Standalone `extend api` blocks are never selected by a named import.

Import rules to keep in mind:

- Paths resolve relative to the importing file, must end in `.qsdl`, and are merged once per canonical physical file.
- Circular imports are rejected with an error showing the import chain.
- Unused `base` and `enum` declarations are pruned during processing unless marked with `@force-generate`.
- Because imports resolve relative to a file path, `parse_schema(raw_schema=...)` rejects `import`; use `parse_schema(input_path=...)` or the CLI instead.

## Top-level declarations

A schema mixes five declaration kinds:

| Keyword | Purpose | Naming |
| --- | --- | --- |
| `scalar` | Primitive leaf type | `PascalCase` |
| `enum` | Closed set of string constants | `PascalCase` (values `ALL_CAPS`) |
| `base` | Reusable field shape / value object | `PascalCase` |
| `type` | Primary domain entity (`Object`) | `PascalCase` |
| `extend api` | Custom HTTP endpoints (`Api`) | — |

### `scalar`

Built-in scalars cover most schemas:

`Int`, `Long`, `Float`, `Double`, `String`, `Boolean`, `Date`, `Datetime`, `Object`, `Void`

Declare custom scalars when you need domain-specific primitives, and attach generator directives to map them to target types:

```qsdl
scalar UUID @openapi("string, format: uuid") @spring("UUID") @postgres("UUID")
```

Without a target directive, generators typically fall back to the scalar name as-is.

### `enum`

Enums define a closed set of unquoted `ALL_CAPS` constants (at least one value required):

```qsdl
"Task lifecycle state."
enum Status @namespace("Core") {
    OPEN
    IN_PROGRESS
    CLOSED
}
```

Unused enums are pruned unless marked `@force-generate`.

### `base`

A `base` groups reusable fields without creating a top-level domain entity or automatic CRUD endpoints. Use bases to:

- Share common fields across entities via `extends` (multiple bases allowed: `extends Audit, Owned`)
- Embed nested value objects as fields (`address: Address`)
- Define request or response payloads for custom operations

```qsdl
base AuditFields {
    created_at: Datetime @readOnly
    updated_at: Datetime @readOnly
}

base Address {
    street: String!
    zip: String!
    city: String!
}

base AuditedAddress extends AuditFields {
    address: Address
}
```

Like enums, unused bases are pruned unless annotated with `@force-generate`.

### `type` (Object)

`type` declares a primary domain entity (`Object`). Each object automatically receives an `id` field (do not declare `id`, `uid`, or `iv` on an object or its inherited bases) and default CRUD endpoints unless an `extend api` block customizes or suppresses them.

```qsdl
type Project extends AuditFields @namespace("Projects") {
    name: String! @query
    archived: Boolean @readOnly
}
```

For `Project`, automatic CRUD creates five operations:

| Operation | HTTP | Route | Default status |
| --- | --- | --- | --- |
| `getProjects` | `GET` | `/projects` | `200` (paginated) |
| `createProject` | `POST` | `/projects` | `201` |
| `getProject` | `GET` | `/projects/{id}` | `200` |
| `updateProject` | `PATCH` | `/projects/{id}` | `200` |
| `deleteProject` | `DELETE` | `/projects/{id}` | `204` |

When another `type` references `Project` via `@composition` or `@aggregation`, additional parent-scoped routes are generated automatically; see [Relationships](../guides/relationships.md).

#### Custom API operations on an object

Add an `extend api { ... }` block inside a `type` to customize its endpoints:

- **Empty block (`extend api {}`):** Explicitly suppresses all automatic CRUD operations for that object.
- **Custom operations only:** Retains only the custom operations listed in the block.
- **Selective CRUD (`@generate(...)`):** Combines selected implicit CRUD operations (`GET_ALL`, `CREATE`, `GET`, `UPDATE`, `DELETE`, `ADD`, `REMOVE`) with any custom operations in the block.

```qsdl
type Project {
    name: String!

    extend api @generate("CREATE", "GET", "UPDATE") {
        "Archive a project."
        archive(): Project @path("projects/{id}/archive") @method(PATCH)
    }
}
```

## Field

Fields belong to `base` and `type` declarations (`camelCase` or `snake_case` names):

```text
"Description"?
name: Type | [Type] (!) [directives...]
```

A field's type can be any `scalar`, `enum`, `base`, or `type`.

- **`!`** marks a field as non-null / required.
- **`[...]`** marks a field as an array / collection.

```qsdl
type User {
    "Searchable unique email."
    email: String! @query @unique

    "Write-only password, never returned in responses."
    password: String! @writeOnly

    "Nested value object."
    address: Address

    "Parent-child relationship."
    owned_projects: [Project]! @composition
}
```

When a child `base` or `type` redefines an inherited field name, `@override` is required. Changing the field's type on override logs a warning. See [Directives](./directives.md#field-directives) for all field annotations.

## `extend api` and operations

`extend api` defines custom HTTP endpoints either at the top level of a schema or inside a `type`. An empty top-level `extend api {}` is a valid no-op.

```text
"Description"?
name(arg: Type, ...): ReturnType | [ReturnType] (!) [directives...]
```

Every custom operation requires `@path("...")`. If `@method(...)` is omitted, it defaults to `GET`; if `@status(...)` is omitted, it defaults to `200`. Use `Void` for operations with no response body.

```qsdl
extend api @namespace("Catalog") {
    "Retrieve an item by ID."
    getItem(): Item @path("items/{id}") @method(GET)

    "Create a new item."
    createItem(body: Item!): Item @path("items") @method(POST) @status(201)

    "Search items with cursor pagination."
    searchItems(name: String?): [Item] @path("items/search") @method(GET) @pagination

    "Return custom response headers."
    exportItems(): [Item] @path("items/export")
        @headers(X-Total-Count: Int, X-Export-Id: String)
}
```

Core operation directives: `@path`, `@method`, `@status`, `@pagination`, `@consumes`, `@produces`, `@headers`. See [Directives: Operation](./directives.md#operation-directives) for payload syntax.

## Argument

Operation arguments define request inputs (`camelCase` or `snake_case`):

```text
name: Type        // scalar, enum, base, or type
name: Type!       // required
name: [Type]      // array
name: Type?       // explicit query parameter
name: Type^       // explicit header parameter
```

How an unlocated argument is bound depends on the HTTP method, while explicit modifiers override the method default:

| Modifiers | `GET` | `POST` / `PUT` / `PATCH` | `DELETE` |
| --- | --- | --- | --- |
| `(none)` | Query parameter | Request body field | Rejected (`SEM-908`) |
| `!` | Required query parameter | Required body field | Rejected (`SEM-908`) |
| `?` | Query parameter | Query parameter | Query parameter |
| `^` | Header parameter | Header parameter | Header parameter |
| `[...]` | Array query parameter | Array in request body | Rejected unless `?` or `^` |

Key argument constraints:

- **Path parameters are implicit:** Placeholders such as `{id}` in `@path("items/{id}")` automatically create string/ID path parameters. Do not declare an argument with the same name as a path placeholder.
- **Query vs header:** `?` and `^` are mutually exclusive and may be combined with `!` and `[...]` (for example, `limit: Int!?`).
- **Query `base` flattening:** A `base` passed as a query parameter (explicit `?`, or unlocated on a `GET` operation) may contain only `scalar` or `enum` fields (`SEM-906`).
- **Single body model:** An operation with a `base` or `type` body argument may have at most one unlocated argument (`SEM-907`).

```qsdl
extend api {
    getItem(): Item @path("items/{id}") @method(GET)
    createBulk(items: [Item]!, dryRun: Boolean?): [Item] @path("items/bulk") @method(POST)
    deleteItems(filter: String?, requestId: String^): Void @path("items") @method(DELETE)
}
```

## Directives

Directives use `@name` or `@name(payload)` to attach metadata and generator hints to declarations. A single declaration can carry any combination of core, generator-specific, and custom directives, as long as each exact directive name appears at most once per declaration.

- [Directives Reference](./directives.md) — All built-in directives and their payloads
- [Rules & Requirements](./rules.md) — Complete rule table (`SYN-*`, `SEM-*`, `LOG-*`)
- Generator directives: [OpenAPI](../generators/openapi/README.md#custom-scalars-with-openapi), [Spring](../generators/spring/README.md#generator-specific-directives), [PostgreSQL](../generators/postgres/README.md#custom-scalars-with-postgres)
