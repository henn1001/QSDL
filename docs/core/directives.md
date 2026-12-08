# Directives Reference

Directives annotate scalars, enums, bases, objects, fields, APIs, and operations.

> Target-specific scalar directives (`@openapi`, `@spring`, `@postgres`) and Spring routing directives (`@spring-package`, `@spring-controller`) are documented under their respective pages in `docs/generators/`.

## Syntax and binding rules

Use `@name` for bare flags or `@name(payload)` for parameterized directives:

- Closing parentheses inside single- or double-quoted strings stay part of the string; unquoted nested parentheses are not supported.
- Core flags (such as `@readOnly`, `@unique`, `@pagination`) reject parentheses. `@force-generate` is the single exception, interpreted purely by presence.
- Core and custom directives may appear in any order on a declaration.
- Each exact directive name may appear at most once per declaration (`LOG-203`).
- Unknown directive names remain opaque unless the selected generator declares them on a different owner (`LOG-202`).

For programmatic directive inspection and custom generator `DirectiveSpec` definitions, see [Custom Generator Plugins: Directive definitions](../generators/plugins.md#directive-definitions).

---

## General directives

| Directive | Payload | Purpose | Applies to |
| --- | --- | --- | --- |
| `@namespace` | `("Identifier")` | Group declarations into packages, API tags, or PlantUML namespaces. | `enum`, `base`, `type`, `extend api` |
| `@force-generate` | (flag) | Keep an unreferenced `enum` or `base` in the processed schema. | `enum`, `base` |
| `@openapi` | `("...")` | Map a custom `scalar` to an OpenAPI type/format/pattern. | `scalar` |
| `@spring` | `("...")` | Map a custom `scalar` to Java DTO/entity types and regex pattern. | `scalar` |
| `@postgres` | `("...")` | Map a custom `scalar` to a PostgreSQL column type. | `scalar` |

```qsdl
scalar UUID @openapi("string, format: uuid") @spring("UUID") @postgres("UUID")

enum FutureStatus @namespace("Domain") @force-generate {
    PLANNED
    ACTIVE
}
```

---

## Field directives

### Query and I/O visibility

| Directive | Payload | Purpose |
| --- | --- | --- |
| `@query` | (flag) | Expose a scalar or enum field as a filter parameter on auto-generated list endpoints. |
| `@queryList` | (flag) | Same as `@query`, accepting a list of filter values. |
| `@readOnly` | (flag) | Returned in responses; omitted or ignored in write requests. Cannot combine with `@writeOnly`. |
| `@writeOnly` | (flag) | Accepted in write requests; omitted from responses. Cannot combine with `@readOnly`. |

```qsdl
type User {
    email: String! @query
    status: Status @queryList
    created_at: Datetime @readOnly
    password: String! @writeOnly
}
```

### Relationships

| Directive | Payload | Purpose |
| --- | --- | --- |
| `@composition` | (flag) | Parent-child ownership on a `[Object]!` field. Deleting parent cascades to children; generates nested CRUD routes. |
| `@aggregation` | (flag) | Independent many-to-many link on a `[Object]!` field. Generates nested list, `/add`, and `/remove` routes. |

Both directives apply only to required array fields (`[Object]!`) declared on `type` (not `base`), cannot reference the declaring type, and cannot repeat the same `(target, kind)` pair on one object (`SEM-701`–`SEM-707`). See [Relationships](../guides/relationships.md).

### Constraints, storage, and inheritance

| Directive | Payload | Purpose |
| --- | --- | --- |
| `@unique` | (flag) | Mark field values as unique (adds SQL `UNIQUE` and JPA `@Column(unique = true)`). |
| `@default` | `("value")` | Default value in generated DTOs and OpenAPI schemas. |
| `@minSize` | `(int)` | Minimum string length or numeric minimum. |
| `@maxSize` | `(int)` | Maximum string length or numeric maximum. |
| `@opaque` | (flag) | Persist a single `base` field as JSONB instead of flattening its columns (`SEM-611`). |
| `@hidden` | (flag) | Exclude field from the API/DTO layer while keeping it in persistence. |
| `@transient` | (flag) | Exclude field from the database layer while keeping it in API/DTOs. |
| `@ignore` | (flag) | Exclude field from `generation_fields` across all generators. |
| `@override` | (flag) | Required when redefining a field inherited from a `base` (`LOG-102`). |

```qsdl
base AuditFields {
    created_at: Datetime @readOnly
}

type Project extends AuditFields {
    created_at: Datetime! @readOnly @override
    slug: String! @unique @minSize(3) @maxSize(64)
    status: String @default("draft")
    internal_code: String @hidden
    preview_token: String @transient
}
```

---

## Api directives

`extend api` accepts `@namespace` (above), Spring routing directives (`@spring-package`, `@spring-controller`), and `@generate`:

### `@generate("OP", ...)`

Controls which implicit CRUD operations are generated for an `extend api` block inside a `type`:

- **Valid quoted tokens:** `GET_ALL`, `CREATE`, `GET`, `UPDATE`, `DELETE`, `ADD`, `REMOVE`.
- An empty `@generate()` requests no implicit CRUD operations.
- An empty `extend api {}` without `@generate` also suppresses automatic CRUD; an empty top-level `extend api {}` is a valid no-op.

```qsdl
type Project {
    name: String!

    extend api @generate("GET_ALL", "GET", "UPDATE") {
        archive(): Project @path("projects/{id}/archive") @method(PATCH)
    }
}
```

---

## Operation directives

| Directive | Payload | Required | Purpose |
| --- | --- | --- | --- |
| `@path` | `("uri")` | **Yes** | Endpoint route template; use `{name}` for path parameters. Normalized to lowercase with a leading `/`. |
| `@method` | `(VERB)` | No | Unquoted `GET`, `POST`, `PUT`, `PATCH`, or `DELETE`; defaults to `GET`. |
| `@status` | `(int)` | No | Unquoted HTTP status code `100`–`599`; custom operations default to `200`. |
| `@pagination` | (flag) | No | Wrap a `type` or `base` list response in a cursor-paginated envelope (`SEM-805`). |
| `@consumes` | `("media")` | No | Override request media type (defaults to `application/json`, or `application/merge-patch+json` on generated `PATCH`). |
| `@produces` | `("media")` | No | Override response media type (defaults to `application/json` when a non-`Void` return type is present). |
| `@headers` | `(Name: Type, ...)` | No | Declare additional response headers (`Scalar`, `Enum`, `Base`, `Object`, or `[Type]`). |

`@status` documents the status code without changing the return type—use `Void` as the return type for bodyless responses. Generated operations default to `201` for `CREATE`, `204` for `DELETE`/`ADD`/`REMOVE`, and `200` for `GET_ALL`/`GET`/`UPDATE`.

```qsdl
extend api {
    "Create an item."
    createItem(body: Item!): Item @path("items") @method(POST) @status(201)

    "Search items with cursor pagination and custom headers."
    searchItems(name: String?): [Item]
        @path("items/search") @method(GET) @pagination
        @headers(X-Total-Count: Int, X-Cursor-Id: String)
}
```

## Argument modifiers

Arguments use inline modifiers (`!`, `[...]`, `?`, `^`) rather than `@` directives; see [Language Tour: Argument](./language.md#argument).
