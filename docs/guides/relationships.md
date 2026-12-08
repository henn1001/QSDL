# Relationships in QSDL

QSDL supports both direct object references and explicit `@composition` / `@aggregation` relationships between `type` declarations. How you declare a field determines its API routes, DTO shape, JPA annotations, and SQL foreign keys.

## Quick comparison

| Declaration | Target kind | OpenAPI & DTOs | Nested CRUD routes | PostgreSQL | Spring / Hibernate |
| --- | --- | --- | --- | --- | --- |
| `address: Address` | `base` | Nested `Address` property | None | Flattened columns (or `JSONB` with `@opaque`) | Flattened columns (or `@JdbcTypeCode(SqlTypes.JSON)`) |
| `tags: [Tag]` | `base` | Array of `Tag` | None | `JSONB` column | `@JdbcTypeCode(SqlTypes.JSON)` `List<Tag>` |
| `category: Category` | `type` | Nested `Category` property | None | `category_category_id BIGINT` FK on parent | `@OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)` |
| `notes: [Note]` | `type` | Array of `Note` | None | `notes_<parent>_id BIGINT` FK on child (`Note`) | `@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)` |
| `tasks: [Task]! @composition` | `type` | Excluded from parent DTOs | `/<parents>/{parent_id}/tasks` CRUD | `tasks_<parent>_id BIGINT` FK on child (`Task`) | `@OneToMany(mappedBy, cascade = ALL)` / `@ManyToOne` on child |
| `tags: [Tag]! @aggregation` | `type` | Excluded from parent DTOs | `/<parents>/{parent_id}/tags` list, `/add`, `/remove` | Join table `<parent>_to_<tag>` | `@ManyToMany` + `@JoinTable` + `@PreRemove` unlink hook |

## Direct references (no directive)

A field referencing another `type` without `@composition` or `@aggregation` stays part of the parent's request and response DTOs and does not generate nested parent routes:

```qsdl
type Category {
    name: String!
}

type Pet {
    name: String!
    category: Category
}
```

In Spring and PostgreSQL, `category: Category` creates a `category_category_id BIGINT` foreign key on `t_pet` and maps it with `@OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)`.

## `@composition` (parent-child ownership)

Use `@composition` when children belong exclusively to a parent lifecycle and should be managed through nested parent routes:

```qsdl
type Order {
    reference: String!
    items: [OrderItem]! @composition
}

type OrderItem {
    quantity: Int!
}
```

What QSDL generates:

- **API routes:** `OrderItem` operations nest under `/orders/{order_id}/orderitems` (and `/orders/{order_id}/orderitems/{id}` for `GET`, `PATCH`, `DELETE`), instead of top-level `/orderitems`. `items` is omitted from `Order` schemas and DTOs.
- **PostgreSQL:** `t_order_item` gets an `items_order_id BIGINT` column and an `ALTER TABLE IF EXISTS t_order_item ADD CONSTRAINT ... FOREIGN KEY (items_order_id) REFERENCES t_order(id);`.
- **Spring / Hibernate:** `OrderEntity` holds `Set<OrderItemEntity> orderItems` with `@OneToMany(mappedBy = "order", fetch = FetchType.LAZY, cascade = CascadeType.ALL)` plus `addToOrderItems`/`removeFromOrderItems` helpers. `OrderItemEntity` holds `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "items_order_id")`.

Deleting an `Order` cascades to its `OrderItem` rows. If two different parents compose the same child `type`, QSDL disambiguates the generated operation names with `For<Parent>` (for example `getOrderItemsForOrder`).

## `@aggregation` (shared many-to-many links)

Use `@aggregation` when both sides have independent lifecycles and should be linked/unlinked without cascading deletes:

```qsdl
type Project {
    name: String!
    tags: [Tag]! @aggregation
}

type Tag {
    label: String!
}
```

What QSDL generates:

- **API routes:** `Tag` keeps its own top-level `/tags` CRUD routes, and additionally receives parent-scoped association endpoints:
  - `GET /projects/{project_id}/tags` (list linked tags)
  - `POST /projects/{project_id}/tags/{id}/add` (`204 No Content`)
  - `POST /projects/{project_id}/tags/{id}/remove` (`204 No Content`)
- **PostgreSQL:** Emits a join table `t_project_to_t_tag` with `(project_id, tag_id)` composite primary key and foreign keys to both tables.
- **Spring / Hibernate:** `ProjectEntity` has `@ManyToMany(mappedBy = "projects", fetch = FetchType.LAZY)` plus a `@PreRemove` hook that unlinks tags before deleting a project. `TagEntity` owns the `@JoinTable(name = "t_project_to_t_tag", ...)`.

Deleting a `Project` removes rows from the join table without deleting the `Tag` records.

## Relationship rules

Validation enforces the following rules for `@composition` and `@aggregation` (`SEM-701`–`SEM-707`):

1. **Required array on `type`:** Both directives require a `[Object]!` field declared directly on a `type` (not on a `base`).
2. **Mutually exclusive:** A field cannot carry both `@composition` and `@aggregation`.
3. **No self-references:** A `type` (or `base`) cannot declare a field typed as itself (`SEM-705`).
4. **No duplicate `(target, kind)` pairs:** One `type` cannot declare two `@composition` fields (or two `@aggregation` fields) pointing to the same target `type`.

See [`examples/03-relations/`](../../examples/03-relations/) and [`examples/00-pet-store/`](../../examples/00-pet-store/) for complete schemas and generated output.
