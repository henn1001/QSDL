 # Pet Store example

 This example generates two Spring Boot projects from the same QSDL schema:

 - [`hibernate/`](./hibernate/) — Hibernate/JPA persistence, with the hand-maintained Pet media and order overlays.
 - [`web/`](./web/) — database-free web scaffold.

 The shared schema and imports are in [`domain/`](./domain/). Each generated app has its own `pom.xml`; the root `pom.xml` aggregates both in one Maven reactor.

 ## Regenerate

 Run from the repository root:

 ```bash
 qsdl generate spring \
   -i examples/00-pet-store/domain/pet-store.qsdl \
   -o examples/00-pet-store/hibernate \
   -S artifact_id=pet-store-hibernate -S database=HIBERNATE --prune-orphans

 qsdl generate spring \
   -i examples/00-pet-store/domain/pet-store.qsdl \
   -o examples/00-pet-store/web \
   -S artifact_id=pet-store-web -S database=NO --prune-orphans
 ```

 These commands match `bash dev.sh generate-spring`. Review the diff before committing. Keep the variants in separate output directories: [pruning](../../docs/generators/spring/README.md#regeneration-and-orphan-cleanup) removes retired marked Java files, even if they match an ignore pattern. The Hibernate app’s `.qsdl` protects current hand-maintained overlays from overwrites.

 ## Build and run

 Build and test both modules from this directory:

 ```bash
 mvn test
 ```

 Run either app independently:

 ```bash
 (cd hibernate && mvn spring-boot:run)
 (cd web && mvn spring-boot:run)
 ```

 The Hibernate app uses H2 by default; see [`hibernate/README.md`](./hibernate/README.md) for PostgreSQL and overlay details. The database-free app needs no database service;
 see [`web/README.md`](./web/README.md).