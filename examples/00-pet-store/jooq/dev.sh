#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")"

IMAGE_NAME=pet-store
REGISTRY=${REGISTRY:-registry}

jooq_fingerprint() {
  { printf '%s\0' pom.xml dev.sh; find src/main/resources/db/migration -type f -name '*.sql' -print0; } |
    sort -z | xargs -0 sha256sum | sha256sum | cut -d ' ' -f 1
}

case "${1:-}" in
  build)
    mvn spring-boot:build-image -DskipTests \
      "-Dspring-boot.build-image.imageName=$REGISTRY/$IMAGE_NAME:latest"
    ;;
  run)
    docker compose up -d --wait db
    mvn package -DskipTests
    export SPRING_DATASOURCE_URL="${SPRING_DATASOURCE_URL:-jdbc:postgresql://localhost:${PETSTORE_POSTGRES_PORT:-5432}/postgres}"
    exec java -jar target/pet-store-0.0.0-SNAPSHOT.jar
    ;;
  jooq)
    fingerprint=$(jooq_fingerprint)
    container=$(docker run --detach --rm --publish 127.0.0.1::5432 \
      --env POSTGRES_PASSWORD=codegen postgres:16)
    trap 'docker stop "$container" >/dev/null' EXIT
    for ((attempt = 0; attempt < 60; attempt++)); do
      if docker exec "$container" pg_isready -h 127.0.0.1 -U postgres >/dev/null; then
        address=$(docker port "$container" 5432/tcp)
        export JOOQ_JDBC_URL="jdbc:postgresql://$address/postgres"
        rm -f .jooq-codegen.sha256
        mvn -Pjooq-codegen -Djooq.check.skip=true generate-sources
        if [[ "$fingerprint" != "$(jooq_fingerprint)" ]]; then
          printf 'Code generation inputs changed during generation; run ./dev.sh jooq again.\n' >&2
          exit 1
        fi
        printf '%s\n' "$fingerprint" > .jooq-codegen.sha256
        exit 0
      fi
      sleep 1
    done
    printf 'Code-generation PostgreSQL did not become ready\n' >&2
    exit 1
    ;;
  jooq-check)
    if [[ ! -f .jooq-codegen.sha256 ]] || [[ "$(< .jooq-codegen.sha256)" != "$(jooq_fingerprint)" ]]; then
      printf 'jOOQ bindings may be stale. Run ./dev.sh jooq.\n' >&2
      exit 1
    fi
    ;;
  push)
    docker push "$REGISTRY/$IMAGE_NAME:latest"
    ;;
  clean)
    docker compose down
    ;;
  *)
    printf 'Usage: bash dev.sh {build|run|jooq|push|clean}\n'
    exit 2
    ;;
esac
