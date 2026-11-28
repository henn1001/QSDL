package app.api.order.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import app.AbstractIntegrationTest;
import app.api.catalog.contract.PetRequest;
import app.api.order.OrderItemService;
import app.api.order.OrderPlacementService;
import app.api.order.contract.OrderItem;
import app.api.order.contract.OrderItemRequest;
import app.api.order.contract.OrderRequest;
import app.shared.exception.AppException;
import app.shared.model.CursorPageable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class OrderItemRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    OrderPlacementService placement;

    @Autowired
    OrderItemService items;

    @Autowired
    OrderItemRepository repository;

    @Test
    void scopeIsEnforcedForListReadUpdateAndDelete() {
        var owner = placement.placeOrder(new OrderRequest(null, null));
        var other = placement.placeOrder(new OrderRequest(null, null));
        var original = items.createOrderitem(owner.id(), new OrderItemRequest(7, null));
        var otherItem = items.createOrderitem(other.id(), new OrderItemRequest(4, null));
        var response = items.getOrderitems(other.id(), new CursorPageable(null, 1, true));
        assertThat(response.items()).extracting(OrderItem::id).containsExactly(otherItem.id());
        assertThat(response.totalCount()).isEqualTo(1L);

        assertNotFound(() -> items.getOrderitem(other.id(), original.id()));
        assertNotFound(() -> items.updateOrderitem(other.id(), original.id(), new OrderItemRequest(1, null)));
        assertNotFound(() -> items.deleteOrderitem(other.id(), original.id()));

        var snapshot = repository.find(owner.id(), original.id()).orElseThrow();
        assertThatThrownBy(() -> repository.update(other.id(), snapshot, new OrderItemRequest(5, null)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(repository.delete(other.id(), original.id())).isFalse();
        assertThat(items.getOrderitem(owner.id(), original.id())).isEqualTo(original);
    }

    @Test
    void nestedPetIsUpdatedInPlaceAndCanBeCleared() {
        var owner = placement.placeOrder(new OrderRequest(null, null));
        var original = items.createOrderitem(owner.id(),
                new OrderItemRequest(7, new PetRequest("original", null, null, null, null)));
        var updated = items.updateOrderitem(owner.id(), original.id(),
                new OrderItemRequest(8, new PetRequest("updated", null, null, null, null)));
        assertThat(updated.pet().id()).isEqualTo(original.pet().id());
        assertThat(updated.pet().name()).isEqualTo("updated");

        items.updateOrderitem(owner.id(), original.id(), new OrderItemRequest(3, null));
        assertThat(items.getOrderitem(owner.id(), original.id()).pet()).isNull();
        assertThat(repository.find(owner.id(), original.id()).orElseThrow().getIv()).isEqualTo(2);
    }

    private static void assertNotFound(Runnable operation) {
        var failure = catchThrowableOfType(operation::run, AppException.class);
        assertThat(failure.getAppError().status()).isEqualTo(404);
    }
}
