package com.example.javakur;
import com.example.javakur.model.OrderItem;
import java.math.BigDecimal;

import com.example.javakur.exception.ValidationException;
import com.example.javakur.model.Driver;
import com.example.javakur.model.FoodOrder;
import com.example.javakur.model.OrderStatus;
import com.example.javakur.model.VehicleType;
import com.example.javakur.repository.OrderRepository;
import com.example.javakur.service.OrderService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


class OrderLifecycleServiceTest {

    private final OrderService service = new OrderService(new InMemoryOrderRepository());

    @Test
    void completesAllowedOrderLifecycle() {
        FoodOrder order = persistedOrder();
        Driver driver = persistedDriver();

        service.changeStatus(order, OrderStatus.CONFIRMED);
        service.changeStatus(order, OrderStatus.PREPARING);
        service.changeStatus(order, OrderStatus.READY_FOR_PICKUP);
        service.assignDriver(order, driver);
        service.changeStatus(order, OrderStatus.DELIVERING);
        service.changeStatus(order, OrderStatus.COMPLETED);

        assertEquals(OrderStatus.COMPLETED, order.getStatus());
        assertSame(driver, order.getDriver());
        assertNotNull(order.getCompletedAt());
    }

    @Test
    void rejectsSkippedStatus() {
        FoodOrder order = persistedOrder();

        assertThrows(ValidationException.class,
                () -> service.changeStatus(order, OrderStatus.DELIVERING));
        assertEquals(OrderStatus.CREATED, order.getStatus());
    }

    @Test
    void driverCanOnlyPickUpReadyOrder() {
        FoodOrder order = persistedOrder();

        assertThrows(ValidationException.class,
                () -> service.assignDriver(order, persistedDriver()));
    }

    @Test
    void orderCanOnlyBePickedUpOnce() {
        FoodOrder order = persistedOrder();
        Driver driver = persistedDriver();
        order.setStatus(OrderStatus.READY_FOR_PICKUP);

        service.assignDriver(order, driver);

        assertThrows(ValidationException.class,
                () -> service.assignDriver(order, persistedDriver()));
        assertSame(driver, order.getDriver());
    }

    @Test
    void cancelledOrderIsTerminal() {
        FoodOrder order = persistedOrder();

        service.cancel(order, "Restoranas šiuo metu nedirba");

        assertThrows(ValidationException.class,
                () -> service.changeStatus(order, OrderStatus.CONFIRMED));
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals("Restoranas šiuo metu nedirba", order.getCancellationReason());
    }

    @Test
    void blockedOrderCannotBeTakenByDriver() {
        FoodOrder order = persistedOrder();
        order.setStatus(OrderStatus.READY_FOR_PICKUP);
        order.setDriverAssignmentAllowed(false);

        assertThrows(ValidationException.class,
                () -> service.assignDriver(order, persistedDriver()));
    }
    @Test
    void driverRuleCanBeChangedBeforePickup() {
        for (OrderStatus status : new OrderStatus[]{OrderStatus.CREATED, OrderStatus.CONFIRMED,
                OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP}) {
            FoodOrder order = persistedOrder();
            order.setStatus(status);
            order.setDriverAssignmentAllowed(true);

            service.setDriverAssignmentAllowed(order, false);

            assertFalse(order.isDriverAssignmentAllowed(), status.name());
        }
    }

    @Test
    void driverRuleCannotBeChangedAfterPickup() {
        for (OrderStatus status : new OrderStatus[]{OrderStatus.PICKED_UP, OrderStatus.DELIVERING,
                OrderStatus.COMPLETED, OrderStatus.CANCELLED}) {
            FoodOrder order = persistedOrder();
            order.setStatus(status);
            order.setDriverAssignmentAllowed(true);

            assertThrows(ValidationException.class,
                    () -> service.setDriverAssignmentAllowed(order, false), status.name());
            assertTrue(order.isDriverAssignmentAllowed(), status.name());
        }
    }
    @Test
    void driverRuleCannotBeChangedWhenDriverAssigned() {
        FoodOrder order = persistedOrder();
        order.setDriver(persistedDriver());
        order.setDriverAssignmentAllowed(true);

        assertThrows(ValidationException.class,
                () -> service.setDriverAssignmentAllowed(order, false));
        assertTrue(order.isDriverAssignmentAllowed());
    }
    @Test
    void changeStatusRejectsMissingOrSameStatus() {
        FoodOrder order = persistedOrder();

        assertThrows(ValidationException.class, () -> service.changeStatus(order, null));
        assertThrows(ValidationException.class,
                () -> service.changeStatus(order, OrderStatus.CREATED));
        assertEquals(OrderStatus.CREATED, order.getStatus());
    }

    @Test
    void changeStatusCannotSetPickedUpOrCancelledDirectly() {
        for (OrderStatus target : new OrderStatus[]{OrderStatus.PICKED_UP, OrderStatus.CANCELLED}) {
            FoodOrder order = persistedOrder();
            order.setStatus(OrderStatus.READY_FOR_PICKUP);

            assertThrows(ValidationException.class,
                    () -> service.changeStatus(order, target), target.name());
            assertEquals(OrderStatus.READY_FOR_PICKUP, order.getStatus());
        }
    }

    @Test
    void cancelRejectsMissingOrTooLongReason() {
        for (String reason : new String[]{null, "   ", "a".repeat(501)}) {
            FoodOrder order = persistedOrder();

            assertThrows(ValidationException.class, () -> service.cancel(order, reason));
            assertEquals(OrderStatus.CREATED, order.getStatus());
        }
    }

    @Test
    void cancelAcceptsReasonOfMaximumLength() {
        FoodOrder order = persistedOrder();

        service.cancel(order, "a".repeat(500));

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void completedOrderCannotBeCancelled() {
        FoodOrder order = persistedOrder();
        order.setStatus(OrderStatus.COMPLETED);

        assertThrows(ValidationException.class, () -> service.cancel(order, "Per vėlu"));
        assertEquals(OrderStatus.COMPLETED, order.getStatus());
    }
    @Test
    void removeItemRecalculatesPriceInEditableStatuses() {
        for (OrderStatus status : new OrderStatus[]{OrderStatus.CREATED,
                OrderStatus.CONFIRMED, OrderStatus.PREPARING}) {
            FoodOrder order = orderWithTwoItems();
            order.setStatus(status);
            order.setPriceMultiplier(null);

            service.removeItem(order, 31L);

            assertEquals(1, order.getItems().size(), status.name());
            assertEquals(new BigDecimal("5.00"), order.getSubtotal());
            assertEquals(new BigDecimal("5.00"), order.getTotalPrice());
        }
    }

    @Test
    void removeItemRejectsMissingOrUnknownId() {
        FoodOrder order = orderWithTwoItems();

        assertThrows(ValidationException.class, () -> service.removeItem(order, null));
        assertThrows(ValidationException.class, () -> service.removeItem(order, 999L));
        assertEquals(2, order.getItems().size());
    }

    @Test
    void lastItemCannotBeRemoved() {
        FoodOrder order = orderWithTwoItems();
        service.removeItem(order, 31L);

        assertThrows(ValidationException.class, () -> service.removeItem(order, 30L));
        assertEquals(1, order.getItems().size());
    }

    @Test
    void itemsCannotBeRemovedWhenOrderIsNotEditable() {
        FoodOrder readyOrder = orderWithTwoItems();
        readyOrder.setStatus(OrderStatus.READY_FOR_PICKUP);
        FoodOrder orderWithDriver = orderWithTwoItems();
        orderWithDriver.setDriver(persistedDriver());

        assertThrows(ValidationException.class, () -> service.removeItem(readyOrder, 31L));
        assertThrows(ValidationException.class, () -> service.removeItem(orderWithDriver, 31L));
        assertEquals(2, readyOrder.getItems().size());
        assertEquals(2, orderWithDriver.getItems().size());
    }

    private FoodOrder orderWithTwoItems() {
        FoodOrder order = persistedOrder();
        OrderItem first = new OrderItem(null, 1, new BigDecimal("5.00"));
        first.setId(30L);
        OrderItem second = new OrderItem(null, 2, new BigDecimal("4.00"));
        second.setId(31L);
        order.getItems().add(first);
        order.getItems().add(second);
        return order;
    }

    private FoodOrder persistedOrder() {
        FoodOrder order = new FoodOrder();
        order.setId(1L);
        order.setStatus(OrderStatus.CREATED);
        return order;
    }

    private Driver persistedDriver() {
        Driver driver = new Driver(
                "driver", "hash", "Test", "Driver", "driver@example.com", VehicleType.CAR);
        driver.setId(2L);
        return driver;
    }

    private static class InMemoryOrderRepository extends OrderRepository {
        @Override
        public FoodOrder update(FoodOrder order) {
            return order;
        }
    }
}
