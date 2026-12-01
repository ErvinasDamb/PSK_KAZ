package com.example.javakur;

import com.example.javakur.exception.ValidationException;
import com.example.javakur.model.Client;
import com.example.javakur.model.FoodOrder;
import com.example.javakur.model.OrderStatus;
import com.example.javakur.model.Restaurant;
import com.example.javakur.repository.OrderRepository;
import com.example.javakur.repository.RestaurantRepository;
import com.example.javakur.service.OwnerConsoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Fiksuoja OwnerConsoleService.listOrders filtrų elgseną prieš pertvarkymą. */
class OwnerOrderFilterTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 10);

    private final FakeOrderRepository orders = new FakeOrderRepository();
    private final OwnerConsoleService service = new OwnerConsoleService(
            null, null, null, null, new FakeRestaurantRepository(), orders, null);

    private FoodOrder first;

    @BeforeEach
    void setUp() {
        first = order(10L, OrderStatus.CREATED, DAY,
                new Client("jonas1", "hash", "Jonukas", "Petraitis", "j@example.com", "Address"));
        FoodOrder second = order(20L, OrderStatus.COMPLETED, DAY.plusDays(5),
                new Client("ona2", "hash", "Ona", "Onaite", "o@example.com", "Address"));
        orders.values = List.of(first, second);
    }

    @Test
    void returnsAllOrdersWithoutFilters() {
        assertEquals(List.of(10L, 20L), find(null, null, null, null));
    }

    @Test
    void rejectsFromDateAfterToDate() {
        assertThrows(ValidationException.class,
                () -> find(null, DAY.plusDays(1), DAY, null));
    }

    @Test
    void acceptsSameFromAndToDate() {
        assertEquals(List.of(10L), find(null, DAY, DAY, null));
    }

    @Test
    void filtersByStatus() {
        assertEquals(List.of(20L), find(OrderStatus.COMPLETED, null, null, null));
        assertEquals(List.of(), find(OrderStatus.CANCELLED, null, null, null));
    }

    @Test
    void filtersByFromDateInclusive() {
        assertEquals(List.of(10L, 20L), find(null, DAY, null, null));
        assertEquals(List.of(20L), find(null, DAY.plusDays(1), null, null));
    }

    @Test
    void filtersByToDateInclusive() {
        assertEquals(List.of(10L, 20L), find(null, null, DAY.plusDays(5), null));
        assertEquals(List.of(10L), find(null, null, DAY.plusDays(4), null));
    }

    @Test
    void orderWithoutDateIsRejectedOnlyByDateFilters() {
        first.setCreatedAt(null);

        assertEquals(List.of(10L, 20L), find(null, null, null, null));
        assertEquals(List.of(20L), find(null, DAY, null, null));
        assertEquals(List.of(20L), find(null, null, DAY.plusDays(5), null));
    }

    @Test
    void filtersByClientUsernameNameAndSurname() {
        assertEquals(List.of(10L), find(null, null, null, "jonas1"));
        assertEquals(List.of(10L), find(null, null, null, "jonukas"));
        assertEquals(List.of(20L), find(null, null, null, "onaite"));
        assertEquals(List.of(), find(null, null, null, "nerastas"));
    }

    @Test
    void clientQueryIsTrimmedAndCaseInsensitive() {
        assertEquals(List.of(10L), find(null, null, null, "  JONUK  "));
        assertEquals(List.of(10L, 20L), find(null, null, null, "   "));
    }

    @Test
    void missingClientFieldsDoNotMatch() {
        first.getClient().setUsername(null);
        first.getClient().setName(null);
        first.getClient().setSurname(null);

        assertEquals(List.of(), find(null, null, null, "jonas"));
    }

    @Test
    void orderWithoutClientIsRejectedOnlyByClientQuery() {
        first.setClient(null);

        assertEquals(List.of(10L, 20L), find(null, null, null, null));
        assertEquals(List.of(20L), find(null, null, null, "on"));
    }

    @Test
    void combinesAllFilters() {
        assertEquals(List.of(20L), find(OrderStatus.COMPLETED, DAY, DAY.plusDays(5), "onaite"));
        assertEquals(List.of(), find(OrderStatus.CREATED, DAY, DAY.plusDays(5), "onaite"));
    }

    @Test
    void foreignRestaurantOrdersCannotBeFiltered() {
        assertThrows(ValidationException.class,
                () -> service.listOrders(1L, 99L, null, null, null, null));
    }

    private List<Long> find(OrderStatus status, LocalDate from, LocalDate to, String query) {
        return service.listOrders(1L, 2L, status, from, to, query)
                .stream().map(FoodOrder::getId).toList();
    }

    private FoodOrder order(Long id, OrderStatus status, LocalDate date, Client client) {
        FoodOrder order = new FoodOrder(client, null);
        order.setId(id);
        order.setStatus(status);
        order.setCreatedAt(date.atTime(12, 0));
        return order;
    }

    private static class FakeRestaurantRepository extends RestaurantRepository {
        @Override public Optional<Restaurant> findOwnedById(Long id, Long ownerId) {
            return id == 2L && ownerId == 1L ? Optional.of(new Restaurant()) : Optional.empty();
        }
    }

    private static class FakeOrderRepository extends OrderRepository {
        private List<FoodOrder> values = List.of();

        @Override public List<FoodOrder> findByRestaurantId(Long restaurantId) { return values; }
    }
}
