package app.api.order.persistence;

import static app.shared.persistence.jooq.Tables.T_ORDER_ITEM;

import app.api.catalog.persistence.PetRepository;
import app.api.order.contract.OrderItemRequest;
import app.api.order.mapping.OrderItemMapper;
import app.shared.persistence.jooq.tables.records.TOrderItemRecord;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import app.shared.persistence.VersionedTable;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class OrderItemRepository {

    private final DSLContext db;
    private final VersionedTable<TOrderItemRecord> rows;
    private final PetRepository pets;
    private final OrderItemMapper mapper;

    public OrderItemRepository(DSLContext db, PetRepository pets, OrderItemMapper mapper) {
        this.db = db;
        this.pets = pets;
        this.mapper = mapper;
        rows = new VersionedTable<>(db, T_ORDER_ITEM, T_ORDER_ITEM.ID, T_ORDER_ITEM.UID, T_ORDER_ITEM.IV,
                T_ORDER_ITEM.CREATION_DATE, T_ORDER_ITEM.MODIFICATION_DATE);
    }

    public Optional<TOrderItemRecord> find(long orderId, long itemId) {
        return rows.find(scope(orderId, itemId));
    }

    public CursorPage<TOrderItemRecord> list(long orderId, CursorPageable pageable) {
        return rows.page(T_ORDER_ITEM.ITEMS_ORDER_ID.eq(orderId), pageable);
    }

    @Transactional
    public TOrderItemRecord insert(long orderId, OrderItemRequest request) {
        Long petId = request.pet() == null ? null : pets.insert(request.pet()).getId();
        var values = mapper.toRecord(request, petId);
        values.setItemsOrderId(orderId);
        return rows.insert(values);
    }

    @Transactional
    public TOrderItemRecord update(long orderId, TOrderItemRecord expected, OrderItemRequest request) {
        Long previousPet = expected.getPetPetId();
        Long petId = null;
        if (request.pet() != null) {
            petId = previousPet != null ? previousPet : pets.insert(request.pet()).getId();
        }

        var values = mapper.toRecord(request, petId);
        var updated = rows.update(T_ORDER_ITEM.ITEMS_ORDER_ID.eq(orderId), expected, values);
        if (previousPet != null) {
            if (petId == null) {
                pets.deleteById(previousPet);
            } else {
                pets.update(pets.findById(previousPet).orElseThrow(), request.pet());
            }
        }
        return updated;
    }

    @Transactional
    public boolean delete(long orderId, long itemId) {
        var deleted = db.deleteFrom(T_ORDER_ITEM).where(scope(orderId, itemId)).returning().fetchOptional();
        deleted.ifPresent(this::deleteOwnedPet);
        return deleted.isPresent();
    }

    @Transactional
    public void deleteForOrder(long orderId) {
        db.deleteFrom(T_ORDER_ITEM).where(T_ORDER_ITEM.ITEMS_ORDER_ID.eq(orderId))
                .returning().fetch().forEach(this::deleteOwnedPet);
    }

    private void deleteOwnedPet(TOrderItemRecord item) {
        if (item.getPetPetId() != null) {
            pets.deleteById(item.getPetPetId());
        }
    }

    private static Condition scope(long orderId, long itemId) {
        return T_ORDER_ITEM.ITEMS_ORDER_ID.eq(orderId).and(T_ORDER_ITEM.ID.eq(itemId));
    }
}
