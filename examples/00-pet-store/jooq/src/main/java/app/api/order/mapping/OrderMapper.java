package app.api.order.mapping;

import app.api.general.contract.Address;
import app.api.order.contract.Order;
import app.api.order.contract.OrderRequest;
import app.shared.constants.OrderStatus;
import app.shared.persistence.VersionedTable;
import app.shared.persistence.jooq.tables.pojos.TOrder;
import app.shared.persistence.jooq.tables.records.TOrderRecord;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface OrderMapper {
    OrderRequest toRequest(Order dto);

    @Mapping(target = "shippingAddress", source = "row")
    Order toResponse(TOrderRecord row);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uid", ignore = true)
    @Mapping(target = "iv", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "status", source = "request.status")
    @Mapping(target = "createdAt", source = "placedAt")
    @Mapping(target = "updatedAt", source = "placedAt")
    @Mapping(target = "shippingAddressStreet", source = "request.shippingAddress.street")
    @Mapping(target = "shippingAddressCity", source = "request.shippingAddress.city")
    @Mapping(target = "shippingAddressPostalCode", source = "request.shippingAddress.postalCode")
    TOrder toRecordValues(OrderRequest request, OffsetDateTime placedAt);

    default TOrderRecord toRecord(OrderRequest request, OffsetDateTime placedAt) {
        TOrder values = toRecordValues(request, placedAt);
        if (values == null) {
            return null;
        }

        TOrderRecord record = new TOrderRecord();
        if (request != null) {
            if (request.status() != null) {
                record.setStatus(values.getStatus());
            }
            record.setShippingAddressStreet(values.getShippingAddressStreet());
            record.setShippingAddressCity(values.getShippingAddressCity());
            record.setShippingAddressPostalCode(values.getShippingAddressPostalCode());
        }
        if (placedAt != null) {
            record.setCreatedAt(values.getCreatedAt());
            record.setUpdatedAt(values.getUpdatedAt());
        }
        return record;
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uid", ignore = true)
    @Mapping(target = "iv", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "shippingAddressStreet", ignore = true)
    @Mapping(target = "shippingAddressCity", ignore = true)
    @Mapping(target = "shippingAddressPostalCode", ignore = true)
    @Mapping(target = "status", source = "status")
    @Mapping(target = "updatedAt", source = "updatedAt")
    TOrder toStatusRecordValues(OrderStatus status, OffsetDateTime updatedAt);

    default TOrderRecord toStatusRecord(OrderStatus status, OffsetDateTime updatedAt) {
        TOrder values = toStatusRecordValues(status, updatedAt);
        if (values == null) {
            return null;
        }

        TOrderRecord record = new TOrderRecord();
        if (status != null) {
            record.setStatus(values.getStatus());
        }
        record.setUpdatedAt(values.getUpdatedAt());
        return record;
    }

    default Address toAddress(TOrderRecord row) {
        return new Address(row.getShippingAddressStreet(), row.getShippingAddressCity(), row.getShippingAddressPostalCode());
    }

    default OffsetDateTime toOffset(LocalDateTime value) {
        return VersionedTable.utcOffset(value);
    }

    default LocalDateTime toTimestamp(OffsetDateTime value) {
        return VersionedTable.utcTimestamp(value);
    }
}
