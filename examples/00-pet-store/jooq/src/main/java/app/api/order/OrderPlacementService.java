package app.api.order;

import app.api.order.contract.Order;
import app.api.order.contract.OrderRequest;
import app.api.order.contract.UpdateOrderStatusRequest;
import app.api.order.mapping.OrderMapper;
import app.api.order.persistence.OrderRepository;
import app.shared.util.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderPlacementService {

    private final OrderRepository orders;
    private final OrderService orderService;
    private final OrderMapper mapper;

    @Transactional
    public Order placeOrder(OrderRequest request) {
        return mapper.toResponse(orders.insert(request, TimeUtil.now()));
    }

    @Transactional
    public Order updateStatus(Long id, UpdateOrderStatusRequest request) {
        var expected = orderService.requireOrder(id);
        return mapper.toResponse(orders.updateStatus(expected, request.status(), TimeUtil.now()));
    }
}
