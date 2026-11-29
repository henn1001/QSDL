 # Pet Store example

 This example generates two Spring Boot projects from the same QSDL schema:

 - [`hibernate/`](./hibernate/) — Hibernate/JPA persistence, with the hand-maintained Pet media and order overlays.
 - [`no-database/`](./no-database/) — database-free web scaffold.

 The shared schema and imports are in [`domain/`](./domain/). Each generated app has its own `pom.xml`; the root `pom.xml` aggregates both in one Maven reactor.

 ## Regenerate

 Run from the repository root:

 ```bash
 qsdl generate spring \
   -i examples/00-pet-store/domain/pet-store.qsdl \
   -o examples/00-pet-store/hibernate \
   -S title=PetStore -S group_id=app -S artifact_id=app -S database=HIBERNATE

 qsdl generate spring \
   -i examples/00-pet-store/domain/pet-store.qsdl \
   -o examples/00-pet-store/no-database \
   -S title=PetStoreNoDatabase -S group_id=app \
   -S artifact_id=pet-store-no-database -S database=NO
 ```

 Review generated changes before committing. QSDL overwrites generated files but does not remove obsolete ones; keep the two variants in separate output directories. The
 Hibernate app's `.qignore` protects its hand-maintained overlays.

 ## Build and run

 Build and test both modules from this directory:

 ```bash
 mvn test
 ```

 Run either app independently:

 ```bash
 cd hibernate && mvn spring-boot:run
 cd no-database && mvn spring-boot:run
 ```

 The Hibernate app uses H2 by default; see [`hibernate/README.md`](./hibernate/README.md) for PostgreSQL and overlay details. The database-free app needs no database service;
 see [`no-database/README.md`](./no-database/README.md).