"""Hibernate persistence metadata and artifact planning."""

from pathlib import Path

from qsdl.artifacts import GeneratedFiles
from qsdl.dsl import Schema
from qsdl.generators.directive_payloads import embedded_scalar_mappings
from qsdl.generators.postgres import generator as postgres_generator
from qsdl.generators.postgres.config import POSTGRES_SCALAR, PostgresConfig

from .. import models as spring
from ..artifact_plan import TemplateArtifact, java_artifact
from ..config import IDTYPE, SpringConfig
from ..imports.hibernate import imports_for_template


class Hibernate:
    """Plan Hibernate source and test artifacts."""

    template_root = "_backend/hibernate"
    imports = staticmethod(imports_for_template)

    @staticmethod
    def context(config: SpringConfig) -> dict[str, object]:
        return {
            "use_auditing": config.use_auditing,
            "launch_configurations": [("Run H2", "h2"), ("Run PostgreSQL", "postgres")],
        }

    @staticmethod
    def bundle_sql(files: GeneratedFiles, schema: Schema, config: SpringConfig, output_path: Path | None) -> None:
        postgres_config = PostgresConfig(table_prefix=config.table_prefix)
        with embedded_scalar_mappings(schema, POSTGRES_SCALAR):
            files.extend(
                postgres_generator.generate(schema, postgres_config, output_path),
                prefix="src/main/resources/db/migration",
            )

    @staticmethod
    def enrich(models: list[spring.ModelClass], config: SpringConfig) -> None:
        numeric_id = config.id_type == IDTYPE.LONG
        for model in models:
            if model.is_object:
                model.hibernate = spring.HibernateModelInfo(model.source, numeric_id)
            for parent in model.parents:
                parent.hibernate = spring.HibernateParentInfo(parent.child_field, numeric_id)

    @staticmethod
    def service_files(service: spring.ServiceClass) -> list[TemplateArtifact]:
        return [
            java_artifact(
                "service/ServiceTest",
                service.package.service,
                f"{service.model.name}ServiceTest",
                test=True,
                service=service,
                model=service.model,
            )
        ]

    @staticmethod
    def model_files(model: spring.ModelClass) -> list[TemplateArtifact]:
        if not model.is_object:
            return []
        return [
            java_artifact("domain/Entity", model.package.entity, f"{model.name}Entity", model=model),
            java_artifact("repository/Repository", model.package.repository, f"{model.name}Repository", model=model),
            java_artifact(
                "repository/RepositoryTest",
                model.package.repository,
                f"{model.name}RepositoryTest",
                test=True,
                model=model,
            ),
        ]

    @staticmethod
    def supporting_files(package: spring.Package) -> list[TemplateArtifact]:
        return [
            java_artifact("util/ObjectNodeConverter", package.util),
            java_artifact("util/ObjectNodeListConverter", package.util),
            java_artifact("util/PredicateBuilder", package.util),
            java_artifact("model/AbstractEntity", package.model),
            java_artifact("repository/AbstractRepository", package.shared_repository),
            java_artifact("repository/BaseRepository", package.shared_repository),
            java_artifact("repository/BaseRepositoryImpl", package.shared_repository),
            java_artifact("AbstractDataJpaTest", package.base, test=True),
            java_artifact("AbstractIntegrationTest", package.base, test=True),
        ]
