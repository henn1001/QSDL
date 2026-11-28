package app.api.catalog.mapping;

import app.api.catalog.contract.Category;
import app.api.catalog.contract.Pet;
import app.api.catalog.contract.PetRequest;
import app.api.general.contract.Address;
import app.shared.constants.PetStatus;
import app.shared.persistence.VersionedTable;
import app.shared.persistence.jooq.tables.pojos.TPet;
import app.shared.persistence.jooq.tables.records.TPetRecord;
import app.shared.util.JsonUtil;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import org.jooq.JSONB;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PetMapper {
    PetRequest toRequest(Pet dto);

    @Mapping(target = "id", source = "row.id")
    @Mapping(target = "name", source = "row.name")
    @Mapping(target = "address", source = "row")
    @Mapping(target = "category", source = "category")
    Pet toResponse(TPetRecord row, Category category);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uid", ignore = true)
    @Mapping(target = "iv", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "name", source = "request.name")
    @Mapping(target = "status", source = "request.status")
    @Mapping(target = "categoryCategoryId", source = "categoryId")
    @Mapping(target = "addressStreet", source = "request.address.street")
    @Mapping(target = "addressCity", source = "request.address.city")
    @Mapping(target = "addressPostalCode", source = "request.address.postalCode")
    @Mapping(target = "metadata", source = "request.metadata")
    TPet toRecordValues(PetRequest request, Long categoryId);

    default TPetRecord toRecord(PetRequest request, Long categoryId) {
        TPet values = toRecordValues(request, categoryId);
        if (values == null) {
            return null;
        }

        TPetRecord record = new TPetRecord();
        if (request != null) {
            record.setName(values.getName());
            record.setStatus(values.getStatus());
            record.setAddressStreet(values.getAddressStreet());
            record.setAddressCity(values.getAddressCity());
            record.setAddressPostalCode(values.getAddressPostalCode());
            record.setMetadata(values.getMetadata());
        }
        record.setCategoryCategoryId(values.getCategoryCategoryId());
        return record;
    }

    default Address toAddress(TPetRecord row) {
        return new Address(row.getAddressStreet(), row.getAddressCity(), row.getAddressPostalCode());
    }

    default String statusName(PetStatus value) {
        return value == null ? null : value.name();
    }

    default JSONB toJson(Address value) {
        return value == null ? null : JSONB.valueOf(JsonUtil.toString(value));
    }

    default Address fromJson(JSONB value) {
        return value == null ? null : JsonUtil.fromJson(value.data(), Address.class);
    }

    default OffsetDateTime toOffset(LocalDateTime value) {
        return VersionedTable.utcOffset(value);
    }
}
