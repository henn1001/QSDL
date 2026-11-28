package app.api.order;

import app.api.catalog.PetService;
import app.api.order.contract.OrderItem;
import app.api.order.contract.OrderItemRequest;
import app.api.order.persistence.OrderItemRepository;
import app.api.order.mapping.OrderItemMapper;
import app.shared.persistence.jooq.tables.records.TOrderItemRecord;
import app.shared.exception.AppExceptionUtil;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderItemService {

    private final OrderService orders;
    private final OrderItemRepository items;
    private final PetService pets;
    private final OrderItemMapper mapper;

    @Transactional(readOnly = true)
    public CursorPage<OrderItem> getOrderitems(Long orderId, CursorPageable pageable) {
        orders.requireOrder(orderId);
        return items.list(orderId, pageable).map(this::response);
    }

    @Transactional
    public OrderItem createOrderitem(Long orderId, OrderItemRequest request) {
        orders.requireOrder(orderId);
        return response(items.insert(orderId, request));
    }

    @Transactional(readOnly = true)
    public OrderItem getOrderitem(Long orderId, Long id) {
        orders.requireOrder(orderId);
        return response(requireItem(orderId, id));
    }

    @Transactional
    public OrderItem updateOrderitem(Long orderId, Long id, OrderItemRequest request) {
        orders.requireOrder(orderId);
        return response(items.update(orderId, requireItem(orderId, id), request));
    }

    @Transactional
    public Void deleteOrderitem(Long orderId, Long id) {
        orders.requireOrder(orderId);
        if (!items.delete(orderId, id)) {
            throw AppExceptionUtil.entityNotFound(OrderItem.class, id);
        }
        return null;
    }

    private TOrderItemRecord requireItem(long orderId, long itemId) {
        return items.find(orderId, itemId).orElseThrow(() -> AppExceptionUtil.entityNotFound(OrderItem.class, itemId));
    }

    private OrderItem response(TOrderItemRecord row) {
        return mapper.toResponse(row, row.getPetPetId() == null ? null : pets.getPet(row.getPetPetId()));
    }
}
