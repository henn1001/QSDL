package app.api.order;

import app.api.order.contract.Order;
import app.api.order.mapping.OrderMapper;
import app.api.order.persistence.OrderRepository;
import app.shared.persistence.jooq.tables.records.TOrderRecord;
import app.shared.exception.AppExceptionUtil;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orders;
    private final OrderMapper mapper;

    TOrderRecord requireOrder(long id) {
        return orders.findById(id).orElseThrow(() -> AppExceptionUtil.entityNotFound(Order.class, id));
    }

    @Transactional(readOnly = true)
    public CursorPage<Order> getOrders(CursorPageable pageable) {
        return orders.list(pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Order getOrder(Long id) {
        return mapper.toResponse(requireOrder(id));
    }
}
