import re

import pytest

from .spring_test_utils import SpringTestUtils


class TestSpringSpecifics:
    """Direct Spring output checks for configured and default layouts."""

    PROJECT_SCHEMA = """
        type Project { name: String! }
    """

    @pytest.mark.parametrize("database", ["HIBERNATE", "NO"])
    @pytest.mark.parametrize("include_get", [False, True])
    def test_generated_patch_read(self, database: str, include_get: bool) -> None:
        selection = '"GET", "UPDATE"' if include_get else '"UPDATE"'
        files = SpringTestUtils.generate(
            f"type Project {{ name: String! extend api @generate({selection}) {{}} }}", config={"database": database}
        )
        root = "src/main/java/app/api/general"
        assert files.text(f"{root}/ProjectService.java").count("Project getProject(Long id)") == 1
        controller = files.text(f"{root}/web/ProjectController.java")
        assert "projectService.getProject(id)" in controller
        assert ("ResponseEntity<Project> getProject(" in controller) == include_get
        assert ("@GetMapping" in files.text(f"{root}/web/ProjectApi.java")) == include_get
        assert ("operationId: getProject" in files.text("src/main/resources/openapi.yaml")) == include_get

    def test_custom_folder_layout(self) -> None:
        config = {
            "base_package": "com.supertest",
            "api_path": "generated.iface",
            "config_path": "shared.config",
            "controller_path": "generated.api",
            "domain_path": "generated.object",
            "enum_path": "generated.constants",
            "exception_path": "shared.exceptions",
            "model_path": "shared.models",
            "repository_path": "generated.repositorys",
            "service_path": "generated.service",
            "util_path": "shared.utils",
        }
        files = SpringTestUtils.generate(self.PROJECT_SCHEMA, config=config)
        api_content = SpringTestUtils.read_file(files, "src/main/java/com/supertest/generated/iface/ProjectApi.java")
        SpringTestUtils.assert_contains(api_content, "package com.supertest.generated.iface;")
        assert SpringTestUtils.file_exists(files, "src/main/java/com/supertest/generated/api/ProjectController.java")
        assert SpringTestUtils.file_exists(files, "src/main/java/com/supertest/generated/object/Project.java")

    def test_controller_directive_sets_controller_name(self) -> None:
        schema = """
            extend api @spring-controller("Buzzword") {
                submitQuery(arg: String): Object @path("query") @method(PATCH)
            }
            type Buzzword @namespace("incident") { name: String! }
        """
        files = SpringTestUtils.generate(schema)
        controller_content = SpringTestUtils.read_file(
            files, "src/main/java/app/api/incident/web/BuzzwordController.java"
        )
        SpringTestUtils.assert_contains(controller_content, "public class BuzzwordController", "submitQuery")
        assert "current =" not in controller_content.split("submitQuery(", 1)[1].split("}", 1)[0]
        api_content = SpringTestUtils.read_file(files, "src/main/java/app/api/incident/web/BuzzwordApi.java")
        SpringTestUtils.assert_contains(api_content, '@PatchMapping(value = "/query",', "submitQuery")

    def test_controller_response_statuses(self) -> None:
        files = SpringTestUtils.generate("""
            type Project {
                tasks: [Task]! @composition
                tags: [Tag]! @aggregation
                extend api @generate("CREATE", "GET_ALL", "GET", "UPDATE", "DELETE") {
                    submit(): Project @path("projects/submit") @method(POST) @status(202)
                }
            }
            type Task { title: String }
            type Tag { label: String }
        """)
        controllers = "\n".join(
            files.text(f"src/main/java/app/api/general/web/{name}Controller.java")
            for name in ("Project", "Task", "Tag")
        )
        api = files.text("src/main/java/app/api/general/web/ProjectApi.java")
        for method, response in {
            "createProject": "ResponseEntity.status(201).body(response)",
            "createTask": "ResponseEntity.status(201).body(response)",
            "getProjects": "ResponseEntity.status(200).body(response)",
            "getProject": "ResponseEntity.status(200).body(response)",
            "updateProject": "ResponseEntity.status(200).body(response)",
            "deleteProject": "ResponseEntity.status(204).build()",
            "deleteTask": "ResponseEntity.status(204).build()",
            "addTagToProject": "ResponseEntity.status(204).build()",
            "removeTagFromProject": "ResponseEntity.status(204).build()",
            "submit": "ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build()",
        }.items():
            assert re.search(rf"\b{method}\([^\n]*\) \{{[^}}]*return {re.escape(response)};", controllers), method
        assert re.search(
            r"\bsubmit\([^\n]*\) \{\s*return ResponseEntity.status\(HttpStatus.NOT_IMPLEMENTED\).build\(\);", api
        )

    @pytest.mark.parametrize("database", ["HIBERNATE", "NO"])
    def test_error_response_is_constructed_in_advice(self, database: str) -> None:
        files = SpringTestUtils.generate(self.PROJECT_SCHEMA, config={"database": database})
        root = "src/main/java/app/shared/exception"
        assert SpringTestUtils.file_exists(files, f"{root}/AppExceptionUtil.java")
        helper = files.text(f"{root}/AppExceptionUtil.java")
        assert "e.getMessage()" not in helper
        assert "request(ThrowingSupplier<T> operation, ErrorCode code, String detail)" in helper
        assert "request(ThrowingConsumer<Void> operation, ErrorCode code, String detail)" in helper
        assert "isTrue(boolean expression, ErrorCode error, String detail)" in helper
        assert "AppError" not in files.text(f"{root}/AppException.java")
        handler = files.text(f"{root}/GlobalExceptionHandler.java")
        assert "AppErrorBuilder.builder()" in handler
        assert "import org.slf4j.spi.LoggingEventBuilder;" in handler
        assert '.addKeyValue("http", http)' in handler
        assert '.addKeyValue("diagnostics", logDiagnostics)' in handler
        assert 'logDiagnostics.put(\n                    "response",' in handler
        assert 'diagnostics.put(\n                    "application",' in handler
        assert "return frame.toString();" in handler
        assert "log.atDebug()" in handler
        assert "log.atWarn()" in handler
        assert "log.atError()" in handler
        assert "error.toString()" not in handler
        assert "@RecordBuilder" in files.text("src/main/java/app/shared/model/AppError.java")

    def test_string_ids_use_external_uid_in_services(self) -> None:
        files = SpringTestUtils.generate(self.PROJECT_SCHEMA, config={"id_type": "STRING"})
        service_content = SpringTestUtils.read_file(files, "src/main/java/app/api/general/ProjectService.java")
        SpringTestUtils.assert_contains(
            service_content, "ProjectEntity fetchProjectFromDb(String id)", "projectRepository.findByUid(id)"
        )

    @pytest.mark.parametrize("auditing", [False, True])
    def test_no_database_omits_persistence_artifacts(self, auditing: bool) -> None:
        files = SpringTestUtils.generate(self.PROJECT_SCHEMA, config={"database": "NO", "use_auditing": auditing})
        for path in (
            "src/main/java/app/api/general/web/ProjectApi.java",
            "src/main/java/app/api/general/web/ProjectController.java",
            "src/main/java/app/api/general/contract/Project.java",
            "src/main/resources/openapi.yaml",
        ):
            assert files.exists(path)
        mapper = files.text("src/main/java/app/api/general/mapping/ProjectMapper.java")
        service = files.text("src/main/java/app/api/general/ProjectService.java")
        assert "ProjectEntity" not in mapper
        assert "return null;" in service and "Transactional" not in service
        assert not any("/db/migration/" in str(path) or "/persistence/" in str(path) for path in files.paths())
        for path, forbidden in {
            "pom.xml": ("jpa", "querydsl", "flyway", "postgresql", "h2database", "hibernate", "testcontainers"),
            "src/main/resources/application.yaml": ("datasource", "profiles", "envers", "flyway"),
            "docker-compose.yml": ("postgres", "depends_on", "  db:"),
        }.items():
            SpringTestUtils.assert_not_contains(files.text(path), *forbidden)
        configuration_content = SpringTestUtils.read_file(
            files, "src/main/java/app/shared/config/AppConfiguration.java"
        )
        SpringTestUtils.assert_not_contains(configuration_content, "@EnableJpaRepositories")
        assert not SpringTestUtils.file_exists(files, "src/main/java/app/api/general/persistence/ProjectEntity.java")
        assert not SpringTestUtils.file_exists(
            files, "src/main/java/app/api/general/persistence/ProjectRepository.java"
        )

    def test_package_placeholders_use_directives_and_namespace(self) -> None:
        schema = """
            type Project @namespace("project") { name: String! }
            type User @namespace("user") { name: String! }
            type Ticket @namespace("incident") { name: String! }
        """
        config = {
            "api_path": "{package}.api",
            "controller_path": "{package}.api",
            "domain_path": "{package}.dto",
            "entity_path": "{package}.db",
            "mapper_path": "{package}.mapper",
            "repository_path": "{package}.db",
            "service_path": "{package}.service",
            "enum_path": "common.constants",
            "exception_path": "common.exceptions",
            "model_path": "common.models",
            "config_path": "common.config",
            "util_path": "common.util",
        }
        files = SpringTestUtils.generate(schema, config=config)
        for relative_path in (
            "src/main/java/app/project/dto/Project.java",
            "src/main/java/app/user/dto/User.java",
            "src/main/java/app/incident/dto/Ticket.java",
            "src/main/java/app/project/db/ProjectEntity.java",
        ):
            assert SpringTestUtils.file_exists(files, relative_path)
        ticket_content = SpringTestUtils.read_file(files, "src/main/java/app/incident/dto/Ticket.java")
        SpringTestUtils.assert_contains(ticket_content, "package app.incident.dto;")
