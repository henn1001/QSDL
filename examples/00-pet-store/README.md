# Pet Store example

This example has three Spring variants that use the shared QSDL schema in [`domain/`](./domain/):

- [`hibernate/`](./hibernate/) — Hibernate/JPA persistence, with the hand-maintained Pet media and order overlays.
- [`web/`](./web/) — database-free web scaffold.
- [`jooq/`](./jooq/) — standalone Spring Boot application using jOOQ and PostgreSQL.

Each variant has its own `pom.xml`. The root `pom.xml` aggregates all three modules.

## Regenerate the QSDL variants

Run from the repository root:

```bash
qsdl generate spring \
  -i examples/00-pet-store/domain/pet-store.qsdl \
  -o examples/00-pet-store/hibernate \
  -S group_id=app -S artifact_id=pet-store-hibernate -S database=HIBERNATE

qsdl generate spring \
  -i examples/00-pet-store/domain/pet-store.qsdl \
  -o examples/00-pet-store/web \
  -S group_id=app -S artifact_id=pet-store-web -S database=NO
```

Review generated changes before committing. QSDL overwrites generated files but does not remove obsolete ones; keep the two variants in separate output directories. The Hibernate app's `.qsdl` protects its hand-maintained overlays. The jOOQ app is maintained separately; see [`jooq/README.md`](./jooq/README.md) for its build and binding workflow.

## Build and run

Build and test all three modules from this directory:

```bash
mvn test
```

Run a variant independently:

```bash
cd hibernate && mvn spring-boot:run
cd web && mvn spring-boot:run
cd jooq && mvn spring-boot:run
```

The Hibernate app uses H2 by default; see [`hibernate/README.md`](./hibernate/README.md) for PostgreSQL and overlay details. The web app needs no database; see [`web/README.md`](./web/README.md). The jOOQ app uses PostgreSQL; see [`jooq/README.md`](./jooq/README.md).
