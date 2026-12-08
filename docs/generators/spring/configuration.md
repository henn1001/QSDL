# Spring Boot Configuration

All configuration fields are optional. Pass JSON config files with `-c/--config` and individual overrides with `-S/--set KEY=VALUE`. Inspect defaults anytime with `qsdl config show spring`.

## Configuration options

| Name | Type | Default | Description |
| --- | --- | --- | --- |
| `title` | string | `"SpringBootApp"` | Application title (used in generated project metadata/docs). |
| `group_id` | string | `"app"` | Maven `groupId`. |
| `artifact_id` | string | `"app"` | Maven `artifactId`. |
| `base_package` | string | `"app"` | Root Java package. |
| `database` | `HIBERNATE` \| `NO` | `HIBERNATE` | Select Hibernate/JPA persistence or a database-free web scaffold. |
| `use_auditing` | boolean | `false` | Enable Hibernate Envers `@Audited` on entities (ignored when `database=NO`). |
| `table_prefix` | string | `"t_"` | Prefix for JPA `@Table` names and bundled Flyway SQL tables. |
| `id_type` | `LONG` \| `STRING` | `LONG` | API/DTO ID representation (`Long` backed by `id`, or `String` backed by `uid`). |
| `api_path` | string | `"api.{package}.web"` | Package for `<Name>Api` interfaces. |
| `controller_path` | string | `"api.{package}.web"` | Package for `<Name>Controller` and `ControllerTest` classes. |
| `service_path` | string | `"api.{package}"` | Package for `<Type>Service` and `ServiceTest` classes. |
| `domain_path` | string | `"api.{package}.contract"` | Package for DTO records (`<Type>`, `<Type>Request`, filters). |
| `entity_path` | string | `"api.{package}.persistence"` | Package for `<Type>Entity` classes. |
| `mapper_path` | string | `"api.{package}.mapping"` | Package for MapStruct `<Type>Mapper` interfaces. |
| `repository_path` | string | `"api.{package}.persistence"` | Package for `<Type>Repository` interfaces and tests. |
| `enum_path` | string | `"shared.constants"` | Package for generated enums, `Constant`, and `ErrorCode`. |
| `exception_path` | string | `"shared.exception"` | Package for `AppException`, `AppExceptionUtil`, and `GlobalExceptionHandler`. |
| `model_path` | string | `"shared.model"` | Package for `AbstractEntity`, `AppError`, `CursorPage`, and `CursorPageable`. |
| `config_path` | string | `"shared.config"` | Package for `AppConfiguration` and `AppProperties`. |
| `util_path` | string | `"shared.util"` | Package for `JsonUtil`, `PredicateBuilder`, `Validator`, etc. |
| `shared_controller_path` | string | `"shared.web"` | Package for `BaseController` and `HomeController`. |
| `shared_repository_path` | string | `"shared.persistence"` | Package for `AbstractRepository`, `BaseRepository`, and `BaseRepositoryImpl`. |
| `package_placeholder_fallback` | string | `"general"` | Default `{package}` segment when neither `@spring-package` nor `@namespace` is set. |

## Package resolution and layout

1. Any `*_path` value that does not already start with `base_package` is automatically prefixed with `<base_package>.`.
2. `{package}` is resolved per declaration from `@spring-package`, then `@namespace`, then `package_placeholder_fallback`.

With default settings (`base_package="app"`), generated Java sources use this layout:

```text
src/main/java/app/
├── SpringBootApp.java
├── api/<package>/
│   ├── <Type>Service.java
│   ├── contract/       (<Type>.java, <Type>Request.java, *Filter.java)
│   ├── mapping/        (<Type>Mapper.java)
│   ├── persistence/    (<Type>Entity.java, <Type>Repository.java)
│   └── web/            (<Api>Api.java, <Api>Controller.java)
└── shared/
    ├── config/
    ├── constants/
    ├── exception/
    ├── model/
    ├── persistence/
    ├── util/
    └── web/
```

## Example configuration

```json
{
  "title": "TravelAPI",
  "group_id": "com.example",
  "artifact_id": "travel-api",
  "base_package": "com.example.travel",
  "database": "HIBERNATE",
  "use_auditing": true,
  "id_type": "LONG",
  "api_path": "{package}.api",
  "controller_path": "{package}.api",
  "service_path": "{package}.service",
  "domain_path": "{package}.dto",
  "entity_path": "{package}.entity",
  "mapper_path": "{package}.mapper",
  "repository_path": "{package}.repository"
}
```
