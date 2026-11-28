# PetStore jOOQ variant

This standalone Spring Boot variant uses jOOQ and PostgreSQL. It exposes the API in [`src/main/resources/openapi.yaml`](src/main/resources/openapi.yaml). `GET /api/v1/pets/search` intentionally returns `501 Not Implemented`; use `GET /api/v1/pets` for filtered lists. The shared QSDL schema is in [`../domain/`](../domain/).

## Build and run

Install JDK 25, Maven, and Docker with Compose. Run these commands from `examples/00-pet-store/jooq/`:

```bash
mvn clean package                         # Includes tests against disposable PostgreSQL
PETSTORE_POSTGRES_PORT=55432 docker compose up -d --wait db
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:55432/postgres \
  java -jar target/app-0.0.0-SNAPSHOT.jar
```

Flyway applies the migrations to the runtime database on startup. Browse the API at `http://localhost:8080/api/swagger-ui` or request `/api/docs/openapi.yaml`. Use `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` to point the service at a different PostgreSQL instance. This example is verified on a fresh schema; migrating an existing example database is out of scope.

Stop the local database with `docker compose down` after stopping the service. The Compose database is for local runtime use only. The build helper and PostgreSQL tests each provision their own temporary databases; they do not use the runtime credentials or data.

## Refresh bindings without regenerating the application

```bash
./dev.sh jooq
```

The command starts PostgreSQL 16 on a temporary local port, applies the full Flyway chain from [`src/main/resources/db/migration/`](src/main/resources/db/migration/), and generates typed tables, foreign keys, records, and DAOs in [`src/main/java/app/shared/persistence/jooq/`](src/main/java/app/shared/persistence/jooq/). It removes the temporary container on exit. Commit the bindings and `.jooq-codegen.sha256` after regeneration.

Normal Maven builds compile the checked-in bindings without running code generation. During validation, they compare the fingerprint of the migrations, `pom.xml`, and `dev.sh` with the recorded value and fail if it differs; run `./dev.sh jooq` to refresh it. This check also requires regeneration for unrelated changes to those two files, and does not detect manual changes to bindings. It requires Bash and GNU coreutils, but not Docker or PostgreSQL. `mvn clean package -DskipTests` does not need Docker or PostgreSQL; integration tests start their own PostgreSQL container.

Maintain the Java application in place. The QSDL schema in [`../domain/`](../domain/) remains a reference for the model and HTTP contract. **Do not run `qsdl generate spring` into this directory:** it would overwrite migrated Java sources and build configuration. Generate into a scratch directory if you need to compare QSDL output, then review and port intended contract or migration changes by hand. Do not commit `target/`, `storage/`, or runtime logs.

### Generated DAO evaluation

`TCategoryDao` can find a plain category by ID or delete it without handwritten SQL. `CategoryRepository` locks the category row before delegating its ID-only delete to the DAO. The DAO uses Spring's jOOQ configuration and participates in the same transaction. Reads that feed an update use typed records; inserts and updates use explicit SQL to initialize metadata, match the expected version, and return the stored row. Filtered pages, scoped child writes, and membership changes stay in repositories. `JooqCrudTest` exercises the DAO and explicit writes against PostgreSQL, including stale-write rejection and rolling back a DAO delete.

The schema uses `TIMESTAMP` without an offset. The application stores UTC in these columns and maps them back to UTC offsets for API responses.

## Pet media

Set `PET_MEDIA_STORAGE_DIRECTORY` (or `pet-media.storage-directory`) to choose the storage root; the default is `./storage/pet-media`. PostgreSQL stores the storage key, not the file. The media foreign key prevents deleting a pet with existing media.

```bash
curl -F pet_id=42 -F file=@photo.jpg -F media_type=image/jpeg -F filename=photo.jpg \
  http://localhost:8080/api/v1/pets/media/upload
curl 'http://localhost:8080/api/v1/pets/media?pet_id=42'
curl -o photo.jpg 'http://localhost:8080/api/v1/pets/media/download?pet_id=42&media_id=7'
```

Replace the IDs with values from your database. The overlay rejects traversal, symlinked storage paths, unsafe filenames, missing files, and uploads over 10 MiB.
