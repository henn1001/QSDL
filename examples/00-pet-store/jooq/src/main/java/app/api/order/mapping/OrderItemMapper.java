package app.api.order.mapping;

import app.api.catalog.contract.Pet;
import app.api.catalog.mapping.PetMapper;
import app.api.order.contract.OrderItem;
import app.api.order.contract.OrderItemRequest;
import app.shared.persistence.jooq.tables.pojos.TOrderItem;
import app.shared.persistence.jooq.tables.records.TOrderItemRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR, uses = PetMapper.class)
public interface OrderItemMapper {

    OrderItemRequest toRequest(OrderItem dto);

    @Mapping(target = "id", source = "row.id")
    @Mapping(target = "pet", source = "pet")
    OrderItem toResponse(TOrderItemRecord row, Pet pet);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uid", ignore = true)
    @Mapping(target = "iv", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "itemsOrderId", ignore = true)
    @Mapping(target = "quantity", source = "request.quantity")
    @Mapping(target = "petPetId", source = "petId")
    TOrderItem toRecordValues(OrderItemRequest request, Long petId);

    default TOrderItemRecord toRecord(OrderItemRequest request, Long petId) {
        TOrderItem values = toRecordValues(request, petId);
        if (values == null) {
            return null;
        }

        TOrderItemRecord record = new TOrderItemRecord();
        if (request != null) {
            record.setQuantity(values.getQuantity());
        }
        record.setPetPetId(values.getPetPetId());
        return record;
    }
}
