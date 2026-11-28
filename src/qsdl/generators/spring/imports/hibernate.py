"""Import rules for Hibernate-backed Spring Java templates."""

from .. import models as spring
from .. import util
from .shared import get_enum_package


def _get_entity_imports(model_class: spring.ModelClass | None) -> list[str]:
    if not model_class:
        return []

    imports = set()

    for field in model_class.entity_fields:
        if field.type == "ObjectNode":
            converter = "ObjectNodeListConverter" if field.source.is_array else "ObjectNodeConverter"
            imports.add(f"import {util.Store.package.util}.{converter};")
        if field.is_enum:
            imports.add(f"import {get_enum_package(field.type)}.{field.type};")
        elif field.is_object:
            nested = util.get_model_for(field.type)
            if nested and nested.package.entity != model_class.package.entity:
                imports.add(f"import {nested.package.entity}.{nested.name}Entity;")
        elif field.is_base:
            nested = util.get_model_for(field.type)
            if nested and nested.package.domain != model_class.package.entity:
                imports.add(f"import {nested.package.domain}.{field.type};")

    return list(imports)


def _get_repo_test_imports(model_class: spring.ModelClass | None) -> list[str]:
    """Collect explicit imports for repository tests (replaces wildcards)."""
    if not model_class:
        return []

    imports: set[str] = set()

    imports.add(f"import {model_class.package.entity}.{model_class.name}Entity;")
    imports.add(f"import {model_class.package.repository}.{model_class.name}Repository;")
    imports.add(f"import {util.Store.package.model}.CursorPage;")
    imports.add(f"import {util.Store.package.model}.CursorPageable;")
    imports.add(f"import {model_class.package.entity}.Q{model_class.name}Entity;")

    for parent in model_class.parents:
        imports.add(f"import {parent.model.package.entity}.{parent.model.name}Entity;")
        imports.add(f"import {parent.model.package.repository}.{parent.model.name}Repository;")

    for field in model_class.fields:
        if not field.is_relation:
            continue
        rel_model = util.get_model_for(field.type)
        if rel_model:
            imports.add(f"import {rel_model.package.entity}.{rel_model.name}Entity;")

    return list(imports)


def imports_for_template(
    template: str, api: spring.ApiClass | None, model: spring.ModelClass | None
) -> list[str | None]:
    if template == "AppConfiguration.j2":
        return [
            f"import {util.Store.package.shared_repository}.BaseRepositoryImpl;",
            "import org.springframework.data.jpa.repository.config.EnableJpaRepositories;",
        ]
    if template == "Request.j2" and model and model.is_query_filter:
        return [f"import {util.Store.package.util}.PredicateBuilder.QueryFilter;"]
    if template == "Mapper.j2" and model:
        return [f"import {model.package.entity}.{model.name}Entity;"]
    if template != "Service.j2" or not api:
        return _artifact_imports(template, model)
    imports = [
        f"import {util.Store.package.util}.PredicateBuilder;",
        "import org.springframework.transaction.annotation.Transactional;",
    ]
    if api.model:
        package, name = api.model.package, api.model.name
        imports.extend(
            [
                f"import {package.entity}.{name}Entity;",
                f"import {package.entity}.Q{name}Entity;",
                f"import {package.mapper}.{name}Mapper;",
                f"import {package.repository}.{name}Repository;",
            ]
        )
        for parent in api.model.parents:
            package, name = parent.model.package, parent.model.name
            imports.extend(
                [
                    f"import {package.domain}.{name};",
                    f"import {package.entity}.{name}Entity;",
                    f"import {package.mapper}.{name}Mapper;",
                    f"import {package.repository}.{name}Repository;",
                ]
            )
    return imports


def _artifact_imports(template: str, model_class: spring.ModelClass | None) -> list[str | None]:
    match template:
        case "Entity.j2":
            return [
                *_get_entity_imports(model_class),
                f"import {util.Store.package.model}.AbstractEntity;",
                "import com.fasterxml.jackson.annotation.JsonIgnore;",
                "import tools.jackson.databind.node.ObjectNode;",
                "import org.hibernate.annotations.JdbcTypeCode;",
                "import org.hibernate.type.SqlTypes;",
                "import org.hibernate.envers.Audited;" if util.Store.config.use_auditing else None,
                "import lombok.Getter;",
                "import lombok.Setter;",
                "import jakarta.persistence.CollectionTable;",
                "import jakarta.persistence.Column;",
                "import jakarta.persistence.CascadeType;",
                "import jakarta.persistence.Convert;",
                "import jakarta.persistence.ElementCollection;",
                "import jakarta.persistence.Entity;",
                "import jakarta.persistence.EnumType;",
                "import jakarta.persistence.Enumerated;",
                "import jakarta.persistence.FetchType;",
                "import jakarta.persistence.JoinColumn;",
                "import jakarta.persistence.JoinTable;",
                "import jakarta.persistence.OneToOne;",
                "import jakarta.persistence.OneToMany;",
                "import jakarta.persistence.ManyToMany;",
                "import jakarta.persistence.ManyToOne;",
                "import jakarta.persistence.PreRemove;",
                "import jakarta.persistence.Table;",
                "import jakarta.validation.constraints.NotNull;",
                "import java.time.LocalDate;",
                "import java.time.OffsetDateTime;",
                "import java.util.LinkedHashSet;",
                "import java.util.Set;",
                "import java.util.List;",
            ]
        case "Repository.j2":
            return [
                f"import {model_class.package.entity}.{model_class.name}Entity;" if model_class else None,
                f"import {util.Store.package.shared_repository}.AbstractRepository;" if model_class else None,
                f"import {util.Store.package.shared_repository}.BaseRepository;" if model_class else None,
                "import org.springframework.stereotype.Repository;",
                "import java.util.Optional;",
            ]
        case "RepositoryTest.j2":
            return [
                *_get_repo_test_imports(model_class),
                f"import {util.Store.package.util}.JsonUtil;",
                f"import {util.Store.config.base_package}.AbstractDataJpaTest;",
                f"import {util.Store.config.base_package}.TestUtils;",
                "import com.querydsl.core.BooleanBuilder;",
                "import com.querydsl.core.types.dsl.BooleanExpression;",
                "import java.util.List;",
                "import org.json.JSONObject;",
                "import org.junit.jupiter.api.Test;",
                "import org.skyscreamer.jsonassert.JSONAssert;",
                "import org.springframework.beans.factory.annotation.Autowired;",
                "import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;",
                "import static org.junit.jupiter.api.Assertions.assertEquals;",
            ]
        case "ServiceTest.j2":
            return [
                f"import {util.Store.config.base_package}.TestUtils;",
                f"import {util.Store.package.enum}.ErrorCode;",
                f"import {util.Store.package.exception}.AppException;",
                f"import {util.Store.package.model}.AppError;",
                f"import {util.Store.package.model}.CursorPage;",
                f"import {util.Store.package.model}.CursorPageable;",
                f"import {util.Store.package.util}.JsonUtil;",
                f"import {model_class.package.domain}.{model_class.name}Request;" if model_class else None,
                f"import {model_class.package.domain}.{model_class.name};" if model_class else None,
                f"import {model_class.package.entity}.{model_class.name}Entity;" if model_class else None,
                f"import {model_class.package.mapper}.{model_class.name}Mapper;" if model_class else None,
                f"import {model_class.package.repository}.{model_class.name}Repository;" if model_class else None,
                *(
                    [
                        *[
                            f"import {parent.model.package.entity}.{parent.model.name}Entity;"
                            for parent in model_class.parents
                        ],
                        *[
                            f"import {parent.model.package.repository}.{parent.model.name}Repository;"
                            for parent in model_class.parents
                        ],
                    ]
                    if model_class
                    else []
                ),
                "import static org.junit.jupiter.api.Assertions.assertEquals;",
                "import static org.junit.jupiter.api.Assertions.assertThrows;",
                "import static org.mockito.ArgumentMatchers.any;",
                "import static org.mockito.ArgumentMatchers.eq;",
                "import static org.mockito.Mockito.when;",
                "import com.querydsl.core.types.Predicate;",
                "import java.util.List;",
                "import java.util.Optional;",
                "import org.json.JSONArray;",
                "import org.json.JSONObject;",
                "import org.junit.jupiter.api.BeforeEach;",
                "import org.junit.jupiter.api.extension.ExtendWith;",
                "import org.junit.jupiter.api.Test;",
                "import org.mapstruct.factory.Mappers;",
                "import org.mockito.Mock;",
                "import org.mockito.junit.jupiter.MockitoExtension;",
                "import org.skyscreamer.jsonassert.JSONAssert;",
            ]
        case "AbstractEntity.j2":
            return [
                f"import {util.Store.package.util}.IdGenerator;",
                f"import {util.Store.package.util}.TimeUtil;",
                "import lombok.extern.slf4j.Slf4j;",
                "import jakarta.persistence.Column;",
                "import jakarta.persistence.GeneratedValue;",
                "import jakarta.persistence.GenerationType;",
                "import jakarta.persistence.Id;",
                "import jakarta.persistence.MappedSuperclass;",
                "import jakarta.persistence.PrePersist;",
                "import jakarta.persistence.PreUpdate;",
                "import jakarta.persistence.Version;",
                "import java.time.OffsetDateTime;",
            ]
        case "AbstractRepository.j2":
            return [
                f"import {util.Store.package.model}.AbstractEntity;",
                "import org.springframework.data.repository.NoRepositoryBean;",
                "import java.io.Serializable;",
                "import java.util.Optional;",
            ]
        case "BaseRepository.j2":
            return [
                f"import {util.Store.package.model}.AbstractEntity;",
                f"import {util.Store.package.model}.CursorPage;",
                f"import {util.Store.package.model}.CursorPageable;",
                "import com.querydsl.core.types.Predicate;",
                "import com.querydsl.jpa.impl.JPAQuery;",
                "import com.querydsl.jpa.impl.JPAQueryFactory;",
                "import org.springframework.data.jpa.repository.JpaRepository;",
                "import org.springframework.data.repository.NoRepositoryBean;",
                "import jakarta.persistence.EntityManager;",
                "import java.io.Serializable;",
                "import java.util.List;",
            ]
        case "BaseRepositoryImpl.j2":
            return [
                f"import {util.Store.package.model}.AbstractEntity;",
                f"import {util.Store.package.model}.CursorPage;",
                f"import {util.Store.package.model}.CursorPageable;",
                "import com.querydsl.core.types.Predicate;",
                "import com.querydsl.core.types.dsl.PathBuilder;",
                "import com.querydsl.jpa.impl.JPAQuery;",
                "import com.querydsl.jpa.impl.JPAQueryFactory;",
                "import org.springframework.data.jpa.repository.support.JpaEntityInformation;",
                "import org.springframework.data.jpa.repository.support.SimpleJpaRepository;",
                "import org.springframework.data.querydsl.SimpleEntityPathResolver;",
                "import jakarta.persistence.EntityManager;",
                "import java.io.Serializable;",
                "import java.util.Base64;",
                "import java.util.List;",
            ]
        case "AbstractDataJpaTest.j2":
            return [
                f"import {util.Store.package.shared_repository}.BaseRepositoryImpl;",
                "import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;",
                "import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;",
                "import org.springframework.data.jpa.repository.config.EnableJpaRepositories;",
                "import org.springframework.test.context.ActiveProfiles;",
            ]
    return []
