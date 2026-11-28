package app.api.order.persistence;

import static app.shared.persistence.jooq.Tables.T_CATEGORY;
import static app.shared.persistence.jooq.Tables.T_PET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.AbstractIntegrationTest;
import app.api.catalog.contract.CategoryRequest;
import app.api.catalog.contract.PetRequest;
import app.api.catalog.persistence.PetRepository;
import app.api.general.contract.Address;
import app.api.media.persistence.PetMediaRepository;
import app.api.order.OrderItemService;
import app.api.order.OrderPlacementService;
import app.api.order.contract.OrderItemRequest;
import app.api.order.contract.OrderRequest;
import app.shared.constants.OrderStatus;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

class OrderRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    DSLContext db;

    @Autowired
    OrderRepository orders;

    @Autowired
    OrderPlacementService placement;

    @Autowired
    OrderItemService itemService;

    @Autowired
    OrderItemRepository items;

    @Autowired
    PetRepository pets;

    @Autowired
    PetMediaRepository media;

    @Test
    void staleStatusWriteCannotOverwriteACommittedVersion() {
        var address = new Address("Main", "Berlin", "10115");
        var placed = placement.placeOrder(new OrderRequest(null, address));
        try {
            assertThat(placed.status()).isEqualTo(OrderStatus.PLACED);
            assertThat(placed.shippingAddress()).isEqualTo(address);

            var expected = orders.findById(placed.id()).orElseThrow();
            var alsoExpected = orders.findById(placed.id()).orElseThrow();
            var sameInstantWithOffset = OffsetDateTime.parse("2025-09-14T16:23:15.123456+02:00");
            var updated = orders.updateStatus(expected, OrderStatus.APPROVED, sameInstantWithOffset);
            assertThat(updated.getUpdatedAt()).isEqualTo("2025-09-14T14:23:15.123456");
            assertThat(updated.getShippingAddressStreet()).isEqualTo(address.street());
            assertThat(updated.getCreatedAt()).isEqualTo(expected.getCreatedAt());
            assertThatThrownBy(() -> orders.updateStatus(alsoExpected, OrderStatus.DELIVERED, sameInstantWithOffset))
                    .isInstanceOf(OptimisticLockingFailureException.class);
            assertThat(orders.findById(placed.id()).orElseThrow().getStatus()).isEqualTo("APPROVED");
        } finally {
            orders.deleteById(placed.id());
        }
    }

    @Test
    void parentDeleteCleansUpChildrenAtomicallyAtRepositoryBoundary() {
        var order = placement.placeOrder(new OrderRequest(null, null));
        var item = itemService.createOrderitem(order.id(),
                new OrderItemRequest(3, new PetRequest("pet with media", null, null, null, null)));
        var sibling = itemService.createOrderitem(order.id(), new OrderItemRequest(4, null));
        var upload = media.insert(item.pet().id(), "image/jpeg", "photo.jpg", "test-photo.jpg");
        try {
            assertThatThrownBy(() -> orders.deleteById(order.id())).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(orders.findById(order.id())).isPresent();
            assertThat(items.find(order.id(), item.id())).isPresent();
            assertThat(items.find(order.id(), sibling.id())).isPresent();
            assertThat(media.findById(upload.getId())).isPresent();
        } finally {
            media.deleteById(upload.getId());
            assertThat(orders.deleteById(order.id())).isTrue();
        }
        assertThat(orders.findById(order.id())).isEmpty();
        assertThat(items.find(order.id(), item.id())).isEmpty();
        assertThat(items.find(order.id(), sibling.id())).isEmpty();
        assertThat(pets.findById(item.pet().id())).isEmpty();
    }

    @Test
    void failingServiceWriteRollsBackEarlierNestedInserts() {
        var order = placement.placeOrder(new OrderRequest(null, null));
        String marker = UUID.randomUUID().toString();
        try {
            var request = new OrderItemRequest(null,
                    new PetRequest(marker, null, new CategoryRequest(marker), null, null));
            assertThatThrownBy(() -> itemService.createOrderitem(order.id(), request))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("quantity");
            assertThat(db.fetchExists(T_PET, T_PET.NAME.eq(marker))).isFalse();
            assertThat(db.fetchExists(T_CATEGORY, T_CATEGORY.NAME.eq(marker))).isFalse();
        } finally {
            orders.deleteById(order.id());
        }
    }
}
