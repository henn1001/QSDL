# OpenAPI Generator

The OpenAPI generator produces an OpenAPI 3.1.0 specification in `openapi.yaml`, ready for Swagger UI, client code generation, and contract testing.

## Output

`openapi.yaml` contains:

- **Metadata & servers:** `title`, `version`, `description`, and `servers` from the schema header (defaults to `Untitled API`, `'0.1.0'`, and `['/api/v1']` when omitted).
- **Security:** Default `ApiKeyAuth` header scheme (`Authorization`).
- **Tags:** Distinct `@namespace` values in API declaration order.
- **Paths & operations:** Auto-generated CRUD routes and custom `extend api` operations, with `default` error responses referencing `AppError`.
- **Component schemas:** All referenced `enum`, `base`, and `type` models plus `<Type>List` wrappers for `@pagination` operations.

## Configuration

| Name | Type | Default | Description |
| --- | --- | --- | --- |
| `id_type` | `LONG` \| `STRING` | `LONG` | Schema type for generated `id` fields and path IDs (`integer` with `int64`, or `string`). |

## Type mapping

| QSDL Scalar | OpenAPI `type` | OpenAPI `format` | Default constraints |
| --- | --- | --- | --- |
| `Int` | `integer` | `int32` | `minimum: 0` |
| `Long` | `integer` | `int64` | `minimum: 0` |
| `Float` | `number` | `float` | `minimum: 0` |
| `Double` | `number` | `double` | `minimum: 0` |
| `String` | `string` | — | `maxLength: 255` |
| `Boolean` | `boolean` | — | — |
| `ID` (generated) | `integer` or `string` | `int64` or — | `minimum: 0` when `LONG` (`id_type`) |
| `Date` | `string` | `date` | — |
| `Datetime` | `string` | `date-time` | — |
| `Object` | `object` | — | — |

Field names in component schemas are rendered in `camelCase`. Override default string/numeric bounds with `@minSize` and `@maxSize`.

### Custom scalars with `@openapi(...)`

On a `scalar` declaration, pass a non-empty quoted string with the OpenAPI type first, followed by optional `format: value` and `pattern: value` segments separated by `, ` (comma + space):

```qsdl
scalar Token @openapi("string, format: uuid")
scalar Label @openapi("string, pattern: ^[A-Z]{1,38}$")
```

A comma without a trailing space (such as `{1,38}`) stays inside the pattern. Empty option values, unknown keys, and duplicate keys are rejected when `openapi` is selected. Built-in type/format mappings still apply when not overridden.

## Default CRUD and status codes

A `type` without an `extend api` block gets five CRUD operations (or a subset via `@generate(...)`):

| Operation | Method & Path | Default status | Notes |
| --- | --- | --- | --- |
| List | `GET /<types>` | `200` | Paginated (`@pagination`), adds `filter` query param if `@query`/`@queryList` fields exist |
| Create | `POST /<types>` | `201` | Request body `<Type>`, returns `<Type>` |
| Read | `GET /<types>/{id}` | `200` | Returns `<Type>` |
| Update | `PATCH /<types>/{id}` | `200` | `application/merge-patch+json` request body `<Type>` |
| Delete | `DELETE /<types>/{id}` | `204` | No response body |

Composition and aggregation relationships generate nested routes with the same defaults (`201` create, `204` delete/add/remove, `200` get/list/update); see [Relationships](../../guides/relationships.md).

## Custom operations

Custom operations in `extend api` default to `200` unless [`@status`](../../core/directives.md#operation-directives) sets another code. OpenAPI emits the code as a quoted response key alongside the declared body and `@headers`, and always retains `default: $ref: '#/components/responses/DefaultError'`. A typed return value keeps its schema even on `204` or `205`; use `Void` for bodyless responses.

See [`examples/04-apis/14-custom-operation-matrix/schema.qsdl`](../../../examples/04-apis/14-custom-operation-matrix/schema.qsdl) for a `@status(202)` example.

```qsdl
type Buzzword {
  name: String!

  extend api {
    getBuzzwords(name: String): [Buzzword] @path("/buzzwords") @pagination
    createBuzzword(body: Buzzword): Buzzword @path("/buzzwords") @method(POST) @status(201)
    getBuzzword(): Buzzword @path("/buzzwords/{id}")
    deleteBuzzword(): Void @path("/buzzwords/{id}") @method(DELETE) @status(204)
  }
}
```

Generated paths (excerpt):

```yaml
paths:
  '/buzzwords':
    get:
      summary: getBuzzwords
      operationId: getBuzzwords
      parameters:
        - name: name
          in: query
          required: false
          schema:
            type: string
        - $ref: '#/components/parameters/cursor'
        - $ref: '#/components/parameters/limit'
        - $ref: '#/components/parameters/count'
      responses:
        '200':
          description: OK
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/BuzzwordList'
        default:
          $ref: '#/components/responses/DefaultError'
    post:
      summary: createBuzzword
      operationId: createBuzzword
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/Buzzword'
      responses:
        '201':
          description: Created
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/Buzzword'
        default:
          $ref: '#/components/responses/DefaultError'
  '/buzzwords/{id}':
    get:
      summary: getBuzzword
      operationId: getBuzzword
      parameters:
        - name: id
          in: path
          required: true
          schema:
            type: integer
            format: int64
      responses:
        '200':
          description: OK
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/Buzzword'
        default:
          $ref: '#/components/responses/DefaultError'
    delete:
      summary: deleteBuzzword
      operationId: deleteBuzzword
      parameters:
        - name: id
          in: path
          required: true
          schema:
            type: integer
            format: int64
      responses:
        '204':
          description: No Content
        default:
          $ref: '#/components/responses/DefaultError'
```

## Directives & modifiers

| Directive | Context | OpenAPI effect |
| --- | --- | --- |
| `@query`, `@queryList` | Field | Adds property to the `filter` query parameter on auto-generated list operations. |
| `@readOnly` | Field | Emits `readOnly: true` on the property in `#/components/schemas`. |
| `@writeOnly` | Field | Emits `writeOnly: true` on the property in `#/components/schemas`. |
| `@hidden` | Field | Excludes the property from OpenAPI component schemas. |
| `@minSize`, `@maxSize`, `@default` | Field | Emits `minLength`/`maxLength` (strings), `minimum`/`maximum` (numbers), and `default`. |
| `@composition`, `@aggregation` | Field | Excluded from component properties; drives nested CRUD paths instead. |
| `@namespace` | Enum, Base, Object, Api | Adds OpenAPI `tags` to operations and top-level tag list. |
| `@pagination` | Operation | Adds `cursor`, `limit`, `count` query params and wraps response in `<Type>List`. |
| `@path`, `@method`, `@status` | Operation | Sets path, HTTP verb, and response status key. |
| `@consumes`, `@produces` | Operation | Overrides request/response media types. |
| `@headers` | Operation | Emits response `headers` under the operation's status entry. |

## Pagination

Any operation marked `@pagination` injects a `<Type>List` component schema containing `items`, `next_cursor`, and `total_count`, and adds `cursor`, `limit`, and `count` query parameters:

```yaml
components:
  schemas:
    BuzzwordList:
      required:
        - items
      type: object
      properties:
        items:
          type: array
          items:
            $ref: '#/components/schemas/Buzzword'
        next_cursor:
          type: string
        total_count:
          type: integer
          format: int64
```

## Inheritance, bases, and enums

Base types become component schemas when referenced as nested fields or operation payloads. Types extending a `base` inherit all flattened base properties directly in their own schema:

```qsdl
base Metadata {
  createdBy: String @readOnly
}

type User extends Metadata {
  name: String!
  email: String!
}
```

```yaml
components:
  schemas:
    User:
      required:
        - id
        - name
        - email
      type: object
      properties:
        id:
          type: integer
          format: int64
          readOnly: true
          minimum: 0
        createdBy:
          type: string
          maxLength: 255
          readOnly: true
        name:
          type: string
          maxLength: 255
        email:
          type: string
          maxLength: 255
```

Enums render as `type: string` with an `enum` list. Values that YAML could interpret as booleans (`YES`, `NO`, `TRUE`, `FALSE`, `ON`, `OFF`) are automatically single-quoted.

## Security

All generated specifications declare a global `ApiKeyAuth` header requirement:

```yaml
security:
  - ApiKeyAuth: []

components:
  securitySchemes:
    ApiKeyAuth:
      type: apiKey
      in: header
      name: Authorization
```
