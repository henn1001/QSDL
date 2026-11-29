# Directives

Directives annotate scalars, enums, bases, objects, fields, APIs, and operations.

> Scope note
>
> This page does not attempt to fully document generator-specific behavior. Generator-specific directives/arguments
> should be documented under `docs/generators/<name>/`.

On the same declaration, core and custom directives can appear in any order.
Each exact name can appear only once: QSDL reports a duplicate at the second
occurrence. An invalid payload for a recognized directive is reported at that
directive.

Use `@name` or `@name(payload)`. A closing parenthesis inside a single- or
double-quoted string is part of the string; unquoted nested parentheses are not
supported. Core flags such as `@readOnly` must be bare. `@force-generate` is an
exception: it is interpreted by presence, regardless of its payload.

For Python model access and target-specific binding, see
[Directive definitions](../generators/plugins.md#directive-definitions).

## General directives

Cross-cutting directives apply to enum, base, object, and API declarations for organization and control over generation behavior. Generator-specific scalar directives are listed below.

| Directive            | Purpose                                                                            | Applies to              |
| -------------------- | ---------------------------------------------------------------------------------- | ----------------------- |
| `@namespace(String)` | Organize types and operations into logical groups (packages, API tags, etc.).      | Enum, Base, Object, Api |
| `@force-generate`    | Force generation of an unused type (by default, unused Enum and Base are removed). | Enum, Base              |
| `@openapi(...)`      | Map custom scalar to OpenAPI type (generator-specific).                            | Scalar                  |
| `@spring(...)`       | Map custom scalar to Spring type (generator-specific).                             | Scalar                  |
| `@postgres(...)`     | Map custom scalar to PostgreSQL type (generator-specific).                         | Scalar                  |

### Examples

**Type organization with `@namespace`:**

```qsdl
enum Status @namespace("Domain") {
    OPEN
    CLOSED
}

base AuditFields @namespace("Common") {
    created_at: Datetime @readOnly
}

type Project @namespace("Projects") {
    name: String!
}

extend api @namespace("Admin") {
    archiveAll(): Void @path("admin/archive-all") @method(POST)
}
```

**Custom scalar mapping:**

```qsdl
scalar UUID @openapi("string, format: uuid") @spring("UUID") @postgres("UUID")

enum FutureStatus @force-generate {
    PLANNED
    ACTIVE
    ARCHIVED
}
```

See [OpenAPI](../generators/openapi/README.md), [Spring](../generators/spring/README.md), and [PostgreSQL](../generators/postgres/README.md) for mapping syntax.

---

## Field directives

Field directives control how fields appear in APIs, databases, and responses.

### Query and I/O modifiers

| Directive    | Purpose                                                      |
| ------------ | ------------------------------------------------------------ |
| `@query`     | Create a query parameter for the get-all operation.          |
| `@queryList` | Similar to `@query`, but for list-type fields (filtering).   |
| `@readOnly`  | Field is returned in responses but cannot be set in requests |
| `@writeOnly` | Field is accepted in requests but not returned in responses  |

**Example:**

```qsdl
type Project {
    name: String! @query          // Can filter projects by name
    created_at: Datetime @readOnly // Returned in responses, cannot be set
    password: String! @writeOnly   // Accepted on create/update, never returned
}
```

### Relationship directives

| Directive      | Purpose                                                        |
| -------------- | -------------------------------------------------------------- |
| `@composition` | Parent-child relationship (required array field only).         |
| `@aggregation` | Independent reference relationship (required array field only) |

Use `@composition` when deleting a parent should delete its children. Use `@aggregation` for independent many-to-many or reference relationships.

**Example:**

```qsdl
type User {
    // Children of this user; delete user → delete projects
    owned_projects: [Project]! @composition

    // Independent references; delete user → keep teams
    team_memberships: [Team]! @aggregation
}

type Project { name: String }
type Team { name: String }
```

### Constraint and semantic modifiers

| Directive           | Purpose                                                      |
| ------------------- | ------------------------------------------------------------ |
| `@unique`           | Field values must be unique across all records.              |
| `@default("value")` | Provide a default value (used in schema/documentation).      |
| `@minSize(int)`     | Set minimum length (strings) or value (numbers).             |
| `@maxSize(int)`     | Set maximum length (strings) or value (numbers).             |
| `@opaque`           | Treat field as opaque data (not inspected/decomposed).       |
| `@hidden`           | Exclude field from API data layer.                           |
| `@transient`        | Exclude field from database layer (requests/responses only). |
| `@ignore`           | Exclude field from generation (useful for documentation).    |
| `@override`         | **Required** when redefining an inherited field from a base. |

**Example:**

```qsdl
type User {
    email: String! @unique                          // Must be unique
    birth_date: Date                                // Optional
    status: String @default("active")               // Default value
    internal_id: String @hidden                     // Not exposed in API
    temp_data: String @transient                    // Not persisted
    notes: String @maxSize(500)                     // Length constraint
}

base AuditFields {
    created_at: Datetime @readOnly
}

type Project extends AuditFields {
    created_at: Datetime! @readOnly @override       // Redefine with stricter type
}
```

---

## Api directives

Api blocks support `@namespace` (see [General directives](#general-directives)).

An API block may be empty. An empty top-level `extend api {}` is a valid no-op and produces no endpoints. An empty
object-level `extend api {}` explicitly suppresses automatic CRUD generation for that object. A non-empty object API
retains its custom operations; use `@generate(...)` when selected automatic CRUD operations should also be generated.

### `@generate(String, ...)`

**Applies to:** `Api`

Control which implicit CRUD operations to generate for an object's custom API block.

**Valid quoted values:** `GET_ALL`, `CREATE`, `GET`, `UPDATE`, `DELETE`, `ADD`, `REMOVE`. An empty `@generate()` requests none.

**Example:**

```qsdl
type Project {
    name: String!

    extend api @generate("GET_ALL", "GET", "UPDATE") {
        // Implicit DELETE is skipped due to @generate
        archive(): Project @path("projects/{id}/archive") @method(PATCH)
    }
}
```

---

## Operation directives

Operation directives specify how endpoints are exposed and behave.

### Required directive

| Directive       | Purpose                                                            |
| --------------- | ------------------------------------------------------------------ |
| `@path(String)` | **Required.** Sets the API path; use `{name}` for path parameters. |

### Optional directives

| Directive                   | Purpose                                                         |
| --------------------------- | --------------------------------------------------------------- |
| `@method(HTTP_METHOD)`      | Unquoted `GET`, `POST`, `PUT`, `PATCH`, or `DELETE`; default `GET`. |
| `@status(integer)`          | Declare a response code from `100` through `599`; custom operations default to `200`. |
| `@pagination`               | Convert response into a pageable object.                        |
| `@consumes(String)`         | Override the media type consumed (e.g., `multipart/form-data`). |
| `@produces(String)`         | Override the media type produced.                               |
| `@headers(name: Type, ...)` | Define additional response headers the operation returns.       |

`@status` takes an unquoted integer. It does not change the response type; use `Void` to declare a bodyless response. See [operation rules](./rules.md#api--operation-rules) for generated defaults.

**Example:**

```qsdl
type Item {
    name: String
    extend api {}
}

extend api {
    "Retrieve an item by ID."
    getItem(): Item @path("items/{id}") @method(GET)

    "Create a new item."
    createItem(body: Item): Item @path("items") @method(POST) @status(201)

    "Search items by name with pagination."
    searchItems(name: String?): [Item] @path("items/search") @method(GET) @pagination

    "Get items with custom headers."
    getItemsWithHeaders(): [Item] @path("items")
        @headers(X-Total-Count: Int, X-Page-Number: Int)
}
```

---

## Argument directives

Arguments use **modifiers** (not full directives) to control how they are passed to operations.

See [Language: Argument](./language.md#argument) for details on `!`, `[...]`, `?`, and `^` modifiers.
