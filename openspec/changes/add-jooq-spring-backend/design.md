# Design

## Context

PetStore currently uses Hibernate for writes and QueryDSL for filtered reads. Its Flyway baseline stores Order/OrderItem composition in `items_order_id` and Pet/Tag membership in `t_pet_to_t_tag`. A hand-maintained migration adds the media-to-pet foreign key.

## Goals / Non-Goals

- Keep the existing HTTP contract and transaction boundaries while replacing the persistence implementation in place.
- Do not introduce a QSDL backend, change generator templates, or recreate a JPA persistence context.

## Decisions

1. **Generate bindings from PostgreSQL.** Provide a Maven goal or a small helper that provisions a disposable PostgreSQL database, applies the full Flyway chain, and runs jOOQ code generation into the build directory before compilation. Use the migrated catalog rather than H2 or SQL parsing so the bindings reflect actual PostgreSQL types, constraints, and schema names.
2. **Use generated CRUD only where it fits.** Evaluate jOOQ DAOs for simple single-table operations. Use typed repository methods over the Spring-managed `DSLContext` for filters, cursor pages, relations, and versioned writes. Keep jOOQ records out of HTTP DTOs. Map typed filter values directly and use the same filters for the page and the optional count, without applying the cursor to the count. Retain descending ID order and use the first omitted row as the inclusive next cursor.
3. **Make write behavior explicit.** Preserve insert defaults and metadata, null-inclusive updates, modification timestamps, and optimistic locking. Generate or set metadata on insert and check the expected version and affected row count on update. Use Spring service transactions for multi-statement operations.
4. **Keep ownership separate from membership.** Scope OrderItem queries and mutations by both parent and child identity. Delete owned children and their parent in one transaction when deleting a parent. Use the join table for Pet/Tag membership and its uniqueness constraint to detect duplicate attaches. Remove links when deleting an endpoint without deleting the other endpoint. Leave unrelated foreign key constraints in place.
5. **Maintain the Java example in place.** Keep order placement and media business logic in the application; adapt their repository calls and preserve the file storage behavior. Document that QSDL regeneration into the example would overwrite migrated sources. The jOOQ refresh workflow generates database bindings only.

## Risks / Trade-offs

- PostgreSQL `TIMESTAMP` carries no offset. Define an explicit UTC mapping for the existing columns and verify timestamp and JSONB round trips.
- Generated DAOs do not replace scoped, versioned, or transactional repository operations. Prefer explicit SQL when DAO use would hide or weaken those semantics.
- Application and binding builds now need PostgreSQL. Keep the code-generation database disposable and separate from runtime data.

## Migration Plan

Verify the migrated example from a clean checkout against fresh PostgreSQL. Do not promise an in-place database upgrade. Roll back by restoring the previous example, including its build and runtime configuration.
