package com.example.javakur;

import com.example.javakur.exception.ValidationException;
import com.example.javakur.model.Admin;
import com.example.javakur.model.Client;
import com.example.javakur.model.FoodOrder;
import com.example.javakur.model.OrderStatus;
import com.example.javakur.model.Restaurant;
import com.example.javakur.model.User;
import com.example.javakur.repository.MenuItemRepository;
import com.example.javakur.repository.OrderMessageRepository;
import com.example.javakur.repository.OrderRepository;
import com.example.javakur.repository.RestaurantRepository;
import com.example.javakur.repository.ReviewRepository;
import com.example.javakur.repository.UserRepository;
import com.example.javakur.service.AdminConsoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Fiksuoja AdminConsoleService.listOrders filtrų elgseną prieš pertvarkymą. */
class AdminOrderFilterTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 10);

    private final FakeOrderRepository orders = new FakeOrderRepository();
    private final AdminConsoleService service = new AdminConsoleService(
            new FakeUserRepository(), new RestaurantRepository(), orders, new ReviewRepository(),
            new MenuItemRepository(), new OrderMessageRepository());

    private FoodOrder first;

    @BeforeEach
    void setUp() {
        first = order(10L, 2L, OrderStatus.CREATED, DAY,
                new Client("jonas1", "hash", "Jonukas", "Petraitis", "j@example.com", "Address"));
        FoodOrder second = order(20L, 3L, OrderStatus.COMPLETED, DAY.plusDays(5),
                new Client("ona2", "hash", "Ona", "Onaite", "o@example.com", "Address"));
        orders.values = List.of(first, second);
    }

    @Test
    void returnsAllOrdersWithoutFilters() {
        assertEquals(List.of(10L, 20L), find(null, null, null, null, null));
    }

    @Test
    void rejectsFromDateAfterToDate() {
        assertThrows(ValidationException.class,
                () -> find(null, null, DAY.plusDays(1), DAY, null));
    }

    @Test
    void acceptsSameFromAndToDate() {
        assertEquals(List.of(10L), find(null, null, DAY, DAY, null));
    }

    @Test
    void filtersByStatus() {
        assertEquals(List.of(20L), find(OrderStatus.COMPLETED, null, null, null, null));
        assertEquals(List.of(), find(OrderStatus.CANCELLED, null, null, null, null));
    }

    @Test
    void filtersByRestaurant() {
        assertEquals(List.of(10L), find(null, 2L, null, null, null));
        assertEquals(List.of(), find(null, 99L, null, null, null));
    }

    @Test
    void filtersByFromDateInclusive() {
        assertEquals(List.of(10L, 20L), find(null, null, DAY, null, null));
        assertEquals(List.of(20L), find(null, null, DAY.plusDays(1), null, null));
    }

    @Test
    void filtersByToDateInclusive() {
        assertEquals(List.of(10L, 20L), find(null, null, null, DAY.plusDays(5), null));
        assertEquals(List.of(10L), find(null, null, null, DAY.plusDays(4), null));
    }

    @Test
    void orderWithoutDateIsRejectedOnlyByDateFilters() {
        first.setCreatedAt(null);

        assertEquals(List.of(10L, 20L), find(null, null, null, null, null));
        assertEquals(List.of(20L), find(null, null, DAY, null, null));
        assertEquals(List.of(20L), find(null, null, null, DAY.plusDays(5), null));
    }

    @Test
    void filtersByClientUsernameNameAndSurname() {
        assertEquals(List.of(10L), find(null, null, null, null, "jonas1"));
        assertEquals(List.of(10L), find(null, null, null, null, "jonukas"));
        assertEquals(List.of(20L), find(null, null, null, null, "onaite"));
        assertEquals(List.of(), find(null, null, null, null, "nerastas"));
    }

    @Test
    void clientQueryIsTrimmedAndCaseInsensitive() {
        assertEquals(List.of(10L), find(null, null, null, null, "  JONUK  "));
        assertEquals(List.of(10L, 20L), find(null, null, null, null, "   "));
    }

    @Test
    void missingClientFieldsDoNotMatch() {
        first.getClient().setUsername(null);
        first.getClient().setName(null);
        first.getClient().setSurname(null);

        assertEquals(List.of(), find(null, null, null, null, "jonas"));
    }

    @Test
    void combinesAllFilters() {
        assertEquals(List.of(20L),
                find(OrderStatus.COMPLETED, 3L, DAY, DAY.plusDays(5), "onaite"));
        assertEquals(List.of(),
                find(OrderStatus.CREATED, 3L, DAY, DAY.plusDays(5), "onaite"));
    }

    @Test
    void nonAdminCannotFilterOrders() {
        assertThrows(ValidationException.class,
                () -> service.listOrders(7L, null, null, null, null, null));
    }

    private List<Long> find(OrderStatus status, Long restaurantId,
                            LocalDate from, LocalDate to, String query) {
        return service.listOrders(1L, status, restaurantId, from, to, query)
                .stream().map(FoodOrder::getId).toList();
    }

    private FoodOrder order(Long id, Long restaurantId, OrderStatus status,
                            LocalDate date, Client client) {
        Restaurant restaurant = new Restaurant();
        restaurant.setId(restaurantId);
        FoodOrder order = new FoodOrder(client, restaurant);
        order.setId(id);
        order.setStatus(status);
        order.setCreatedAt(date.atTime(12, 0));
        return order;
    }

    private static class FakeUserRepository extends UserRepository {
        @Override public Optional<User> findById(Long id) {
            User user = id == 1L
                    ? new Admin("admin", "hash", "A", "A", "admin@example.com")
                    : new Client("client", "hash", "C", "C", "client@example.com", "Address");
            user.setId(id);
            return Optional.of(user);
        }
    }

    private static class FakeOrderRepository extends OrderRepository {
        private List<FoodOrder> values = List.of();

        @Override public List<FoodOrder> findAllWithParticipants() { return values; }
    }
}
