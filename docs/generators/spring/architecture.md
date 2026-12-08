# Spring Boot Architecture & Artifacts

This page describes the Java artifacts produced by the Spring Boot generator, how directives and relationships map to code, and the boundaries where custom logic is added.

## Generated layers

### Entities (`database=HIBERNATE`)

Each `type` generates a `<Type>Entity` extending `AbstractEntity`. `AbstractEntity` supplies the `@Id` (`Long id`), unique external `String uid`, `@Version Integer iv`, and `creationDate` / `modificationDate` lifecycle timestamps:

```java
@Getter
@Setter
@Entity
@Table(name = "t_pet")
public class PetEntity extends AbstractEntity {

    @NotNull
    private String name;

    @Enumerated(EnumType.STRING)
    private PetStatus status = PetStatus.AVAILABLE;
}
```

When `use_auditing=true`, entities are annotated with `@Audited` for Hibernate Envers revision tracking. User fields named `creationDate` / `creation_date` or `modificationDate` / `modification_date` map to `AbstractEntity`'s audit timestamps rather than creating duplicate entity fields.

### DTOs (Java records)

Request and response contracts are generated as immutable Java `record` types annotated with `@RecordBuilder`, Jakarta Bean Validation (`@NotNull`, `@Size`, `@Min`, `@Max`, `@Pattern`, `@Valid`), and `@JsonProperty`:

- **Response record (`<Type>`):** Includes all non-`@writeOnly`, non-`@hidden`, non-relation fields (including generated `id`).
- **Request record (`<Type>Request`):** Generated when needed for write operations or nested references; omits `@readOnly` fields (such as `id` and read-only timestamps), `@hidden` fields, and relation fields.

```java
@RecordBuilder
public record PetRequest(
    @NotNull
    @Size(min = 0, max = 255)
    @JsonProperty(value = "name")
    String name
) {}

@RecordBuilder
public record Pet(
    @NotNull
    @Min(0L)
    @Max(Long.MAX_VALUE)
    @JsonProperty(value = "id")
    Long id,

    @NotNull
    @Size(min = 0, max = 255)
    @JsonProperty(value = "name")
    String name
) {}
```

### MapStruct mappers

Each `type` gets a MapStruct `@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)` interface (`<Type>Mapper`) defining `toRequest`, `toResponse`, `toEntity`, and `update(..., @MappingTarget ...)`, plus mappings for flattened `base` columns and nested `base` types:

```java
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PetMapper {
    PetRequest toRequest(Pet dto);
    Pet toResponse(PetEntity entity);

    @Mapping(target = "uid", ignore = true)
    @Mapping(target = "id", ignore = true)
    PetEntity toEntity(PetRequest dto);

    @InheritConfiguration(name = "toEntity")
    void update(PetRequest source, @MappingTarget PetEntity target);
}
```

### Repositories (`database=HIBERNATE`)

Each `type` gets `<Type>Repository extends AbstractRepository<TypeEntity, Long>`. `AbstractRepository` extends QueryDSL-capable `BaseRepository` and adds `findByUid`, `getByUid`, and `existsByUid`. When a `type` is owned via `@composition` or `@aggregation`, its repository also declares parent-scoped lookup methods (`findBy<Parent>IdAndId` and `findBy<Parent>IdAndUid`).

### Services

Each `type` with generated CRUD operations gets a `@Service` class (`<Type>Service`). Under `database=HIBERNATE`, CRUD methods are fully implemented with `@Transactional` / `@Transactional(readOnly = true)`, `PredicateBuilder` filtering, and `CursorPage` cursor pagination. Under `database=NO`, service methods are generated as stubs for your own persistence or upstream client logic.

### API interfaces and controllers

Each API group produces an `<Api>Api` interface (carrying `@RequestMapping` with the schema's base path, default `/api/v1`) and an `<Api>Controller extends BaseController implements <Api>Api`:

| Generated CRUD operation | Status | Response body |
| --- | --- | --- |
| Create (`POST`) | `201 Created` | Created `<Type>` |
| Delete (`DELETE`), relationship add/remove (`POST`) | `204 No Content` | None |
| Get, list, update (`GET`, `PATCH`) | `200 OK` | `<Type>` or `CursorPage<Type>` |

Generated `PATCH` endpoints accept `application/merge-patch+json` via `JsonMergePatch`, apply the patch onto `<Type>Request` converted from the current resource, validate the result, and pass it to the service.

Custom `extend api` operations generate default `501 Not Implemented` stubs in `<Api>Api` and `<Api>Controller` even when `@status(...)` sets another status code in `openapi.yaml`. Implement the custom method (or override the generated controller/service via `.qsdl` ignore rules) to return the declared status and body.

## Error responses and logging

`GlobalExceptionHandler` handles application, validation, and framework errors:

- Unexpected exceptions and 5xx `AppException` errors return HTTP `500` with a generic message and no internal diagnostics.
- Expected 4xx `AppException` errors preserve their public `AppError` code, message, and details.
- Bean Validation and binding failures return controlled feedback without exposing parser diagnostics or rejected input values.
- Spring framework exceptions keep Spring's chosen status code and headers.

Structured exception logs record the HTTP method, path, and status under `http` and the response payload (when available) under `diagnostics.response`, logging 400/404 at `DEBUG`, other 4xx at `WARN`, and 5xx/unhandled exceptions at `ERROR` (omitting stack traces for 4xx).

## Query filters and relationships

### Query filters (`@query`, `@queryList`)

Fields marked `@query` or `@queryList` generate a `<OperationName>Filter` record implementing `QueryFilter` (for example `GetPetsFilter`) and pass it to `PredicateBuilder` in Hibernate services:

```qsdl
type Pet {
    name: String! @query
    status: PetStatus @queryList
}
```

### Relationships

- **Single `type` reference (`category: Category`):** Emits `@OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)` with `@JoinColumn(name = "category_category_id")` on `PetEntity`, and keeps `Category` / `CategoryRequest` inside `Pet` / `PetRequest` DTOs.
- **`@composition` (`items: [OrderItem]! @composition`):** Emits `@OneToMany(mappedBy = "order", fetch = FetchType.LAZY, cascade = CascadeType.ALL)` with `Set<OrderItemEntity>` and `addToOrderItems`/`removeFromOrderItems` helpers on `OrderEntity`, and `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "items_order_id")` on `OrderItemEntity`.
- **`@aggregation` (`tags: [Tag]! @aggregation`):** Emits `@ManyToMany(mappedBy = "pets", fetch = FetchType.LAZY)` plus a `@PreRemove` unlink hook on `PetEntity`, and `@ManyToMany` + `@JoinTable(name = "t_pet_to_t_tag", ...)` on `TagEntity`.

See [Relationships](../../guides/relationships.md) for the full cross-target comparison.

## Limitations

- **Custom operations are stubs:** `extend api` operations always generate `501 Not Implemented` stubs; business logic must be added by hand and protected with `.qsdl` `ignore` patterns.
- **Required arrays for `@composition` / `@aggregation`:** Both relationship directives require `[Type]!`. Use an unannotated singular field (`category: Category`) for 1:1 `@OneToOne` object references.
- **Cascade tuning:** Generated `@OneToMany` and `@OneToOne` cascades are general defaults; review JPA cascade/fetch strategies if your entity graph has complex ownership or performance requirements.
- **Scalar option delimiter:** `@spring(...)` splits segments on `", "` (comma + space), so avoid `, ` inside regex patterns (write `{1,38}` without a space).
