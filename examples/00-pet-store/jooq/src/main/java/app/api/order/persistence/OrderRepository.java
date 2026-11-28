package app.api.order.persistence;

import static app.shared.persistence.jooq.Tables.T_ORDER;
import static org.jooq.impl.DSL.noCondition;

import app.api.order.contract.OrderRequest;
import app.api.order.mapping.OrderMapper;
import app.shared.persistence.jooq.tables.records.TOrderRecord;
import app.shared.constants.OrderStatus;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import app.shared.persistence.VersionedTable;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class OrderRepository {

    private final VersionedTable<TOrderRecord> rows;
    private final OrderItemRepository items;
    private final OrderMapper mapper;

    public OrderRepository(DSLContext db, OrderItemRepository items, OrderMapper mapper) {
        this.items = items;
        this.mapper = mapper;
        rows = new VersionedTable<>(db, T_ORDER, T_ORDER.ID, T_ORDER.UID, T_ORDER.IV,
                T_ORDER.CREATION_DATE, T_ORDER.MODIFICATION_DATE);
    }

    public Optional<TOrderRecord> findById(long id) {
        return rows.find(T_ORDER.ID.eq(id));
    }

    public CursorPage<TOrderRecord> list(CursorPageable pageable) {
        return rows.page(noCondition(), pageable);
    }

    public TOrderRecord insert(OrderRequest request, OffsetDateTime placedAt) {
        return rows.insert(mapper.toRecord(request, placedAt));
    }

    public TOrderRecord updateStatus(TOrderRecord expected, OrderStatus status, OffsetDateTime updatedAt) {
        return rows.update(noCondition(), expected, mapper.toStatusRecord(status, updatedAt));
    }

    @Transactional
    public boolean deleteById(long id) {
        var scope = T_ORDER.ID.eq(id);
        // Prevent concurrent FK inserts from slipping between child cleanup and parent deletion.
        if (rows.lock(scope).isEmpty()) {
            return false;
        }
        items.deleteForOrder(id);
        rows.delete(scope);
        return true;
    }
}
