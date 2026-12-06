import textwrap
from pathlib import Path

import pytest
import yaml

from tests.e2e import assert_mvn, wrapper_generate


@pytest.mark.integration
@pytest.mark.parametrize("database", ["HIBERNATE", "NO"])
def test_update_only(tmp_path: Path, database: str) -> None:
    project = wrapper_generate(
        """
        type Shelf {
          books: [Book]! @composition
          extend api @generate() {}
        }
        type Book {
          title: String!
          notes: String
          extend api @generate("UPDATE") {}
        }
        """,
        tmp_path,
        {"database": database},
    )
    if database == "HIBERNATE":
        (project / "src/test/java/app/UpdateOnlyTest.java").write_text(
            textwrap.dedent('''\
                package app;

                import java.net.URI;
                import java.net.http.HttpClient;
                import java.net.http.HttpRequest;
                import java.net.http.HttpResponse;
                import org.junit.jupiter.api.Test;
                import org.springframework.beans.factory.annotation.Autowired;
                import org.springframework.boot.test.context.SpringBootTest;
                import org.springframework.boot.test.web.server.LocalServerPort;
                import org.springframework.jdbc.core.JdbcTemplate;
                import org.springframework.test.context.ActiveProfiles;

                import static org.junit.jupiter.api.Assertions.assertEquals;

                @ActiveProfiles("h2")
                @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
                class UpdateOnlyTest {
                    @LocalServerPort int port;
                    @Autowired JdbcTemplate jdbc;

                    @Test
                    void patchPreservesOmittedFieldsAndRejectsWrongParent() throws Exception {
                        jdbc.update("insert into t_shelf (id, iv, creation_date) values (101, 0, CURRENT_TIMESTAMP), (102, 0, CURRENT_TIMESTAMP)");
                        jdbc.update("insert into t_book (id, iv, creation_date, title, notes, books_shelf_id) "
                            + "values (103, 0, CURRENT_TIMESTAMP, 'old', 'keep', 101)");

                        assertEquals(404, patch(102));
                        assertEquals("old", jdbc.queryForObject("select title from t_book where id = 103", String.class));
                        assertEquals(200, patch(101));
                        assertEquals("new", jdbc.queryForObject("select title from t_book where id = 103", String.class));
                        assertEquals("keep", jdbc.queryForObject("select notes from t_book where id = 103", String.class));
                    }

                    private int patch(int shelfId) throws Exception {
                        var request = HttpRequest.newBuilder(URI.create(
                            "http://localhost:" + port + "/api/v1/shelfs/" + shelfId + "/books/103"))
                            .header("Content-Type", "application/merge-patch+json")
                            .method("PATCH", HttpRequest.BodyPublishers.ofString("""
                                {"title":"new"}
                                """))
                            .build();
                        try (var client = HttpClient.newHttpClient()) {
                            return client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
                        }
                    }
                }
                '''),
            encoding="utf-8",
        )
    assert_mvn(project)


@pytest.mark.integration
def test_shared_controller_update_only_without_database(tmp_path: Path) -> None:
    project = wrapper_generate(
        """
        type Pet @namespace("catalog") {
          name: String!
          extend api @generate("CREATE", "GET") {}
        }
        type Dog @namespace("dogs") {
          name: String!
          extend api @generate("UPDATE") @spring-controller("Pet") {}
        }
        """,
        tmp_path,
        {"database": "NO"},
    )
    java = project / "src/main/java/app/api"
    controller = (java / "catalog/web/PetController.java").read_text(encoding="utf-8")
    api = (java / "catalog/web/PetApi.java").read_text(encoding="utf-8")
    dog_service = (java / "dogs/DogService.java").read_text(encoding="utf-8")
    pet_service = (java / "catalog/PetService.java").read_text(encoding="utf-8")
    assert "Dog current = dogService.getDog(id);" in controller
    assert "DogRequest target = dogMapper.toRequest(current);" in controller
    assert "dogService.updateDog(id, request)" in controller
    assert "public Dog getDog(Long id)" in dog_service
    assert "public Dog updateDog(Long id, DogRequest request)" in dog_service
    assert "getDog(" not in pet_service
    assert "ResponseEntity<Dog> getDog(" not in controller
    assert "getDog(" not in api
    assert api.count("@GetMapping") == 1  # Pet's item GET only.
    assert not list(java.rglob("DogApi.java"))
    assert not list(java.rglob("DogController.java"))
    openapi = yaml.safe_load((project / "src/main/resources/openapi.yaml").read_text(encoding="utf-8"))
    (item,) = (path for route, path in openapi["paths"].items() if route.startswith("/dogs/{"))
    assert item["patch"]["operationId"] == "updateDog"
    assert "get" not in item
    assert_mvn(project)
