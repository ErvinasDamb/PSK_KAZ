package com.example.javakur.consoleCourseWork;

import com.example.javakur.model.Client;
import com.example.javakur.model.FoodOrder;
import com.example.javakur.model.OrderMessage;
import com.example.javakur.model.Review;
import com.example.javakur.model.ReviewType;
import com.example.javakur.model.UserRole;
import com.example.javakur.security.UserSession;
import com.example.javakur.service.OrderInteractionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fiksuoja OrderInteractionMenu.open elgseną prieš pertvarkymą. */
class OrderInteractionMenuTest {
    private final FakeInteractionService service = new FakeInteractionService();
    private Client client;

    @BeforeEach
    void setUp() {
        client = new Client("client", "hash", "C", "C", "client@example.com", "Address");
        client.setId(7L);
        service.orders = List.of(order(10L), order(20L));
    }

    @Test
    void missingServiceShowsUnavailableMessage() {
        String output = open(null, UserRole.CLIENT);

        assertTrue(output.contains("Užsakymų bendravimo modulis nepasiekiamas."));
    }

    @Test
    void emptyOrderListShowsMessage() {
        service.orders = List.of();

        String output = open(service, UserRole.CLIENT);

        assertTrue(output.contains("Su jumis susietų užsakymų nėra."));
        assertFalse(output.contains("Užsakymo numeris"));
    }

    @Test
    void zeroInsteadOfOrderReturnsWithoutMenu() {
        String output = open(service, UserRole.CLIENT, "0");

        assertTrue(output.contains("1 - Užsakymas 10 | CREATED | 0 EUR"));
        assertTrue(output.contains("2 - Užsakymas 20 | CREATED | 0 EUR"));
        assertFalse(output.contains("1 - Peržiūrėti pokalbį"));
    }

    @Test
    void clientMenuHasRestaurantAndDriverReviews() {
        String output = open(service, UserRole.CLIENT, "1", "0");

        assertTrue(output.contains("4 - Įvertinti restoraną"));
        assertTrue(output.contains("5 - Įvertinti vairuotoją"));
        assertFalse(output.contains("4 - Įvertinti klientą"));
        assertEquals(List.of(), service.calls);
    }

    @Test
    void driverMenuHasClientReviewOnly() {
        String output = open(service, UserRole.DRIVER, "1", "5", "0");

        assertTrue(output.contains("4 - Įvertinti klientą"));
        assertFalse(output.contains("5 - Įvertinti vairuotoją"));
        assertTrue(output.contains("Pasirinkite numerį nuo 0 iki 4."));
        assertEquals(List.of(), service.calls);
    }

    @Test
    void ownerMenuHasNoReviewActions() {
        String output = open(service, UserRole.RESTAURANT_OWNER, "1", "4", "0");

        assertFalse(output.contains("4 - Įvertinti"));
        assertTrue(output.contains("Pasirinkite numerį nuo 0 iki 3."));
        assertEquals(List.of(), service.calls);
    }

    @Test
    void conversationOfSelectedOrderIsShown() {
        service.messages = List.of(new OrderMessage(service.orders.get(1), client, "Labas"));

        String output = open(service, UserRole.CLIENT, "2", "1", "0");

        assertEquals(List.of("getConversation 7 20"), service.calls);
        assertTrue(output.contains("| client: Labas"));
    }

    @Test
    void emptyConversationShowsMessage() {
        String output = open(service, UserRole.RESTAURANT_OWNER, "1", "1", "0");

        assertEquals(List.of("getConversation 7 10"), service.calls);
        assertTrue(output.contains("Žinučių nėra."));
    }

    @Test
    void messageIsSent() {
        String output = open(service, UserRole.DRIVER, "1", "2", "Atvykstu", "0");

        assertEquals(List.of("sendMessage 7 10 Atvykstu"), service.calls);
        assertTrue(output.contains("Žinutė išsiųsta. ID=50"));
    }

    @Test
    void reviewsAreShownWithAndWithoutComment() {
        FoodOrder order = service.orders.get(0);
        service.reviews = List.of(
                new Review(order, client, ReviewType.RESTAURANT, null, null, (byte) 5, "Puiku"),
                new Review(order, client, ReviewType.DRIVER, null, null, (byte) 3, null));

        String output = open(service, UserRole.CLIENT, "1", "3", "0");

        assertTrue(output.contains("RESTAURANT | 5/5 | Puiku"));
        assertTrue(output.contains("DRIVER | 3/5 | be komentaro"));
    }

    @Test
    void emptyReviewListShowsMessage() {
        String output = open(service, UserRole.CLIENT, "1", "3", "0");

        assertEquals(List.of("getReviews 7 10"), service.calls);
        assertTrue(output.contains("Atsiliepimų nėra."));
    }

    @Test
    void clientReviewsRestaurant() {
        String output = open(service, UserRole.CLIENT, "1", "4", "5", "Skanu", "0");

        assertEquals(List.of("reviewRestaurant 7 10 5 Skanu"), service.calls);
        assertTrue(output.contains("Atsiliepimas išsaugotas. ID=60"));
    }

    @Test
    void clientReviewsDriver() {
        String output = open(service, UserRole.CLIENT, "1", "5", "4", "Greitai", "0");

        assertEquals(List.of("reviewDriver 7 10 4 Greitai"), service.calls);
        assertTrue(output.contains("Atsiliepimas išsaugotas. ID=60"));
    }

    @Test
    void driverReviewsClient() {
        String output = open(service, UserRole.DRIVER, "1", "4", "3", "Mandagus", "0");

        assertEquals(List.of("reviewClient 7 10 3 Mandagus"), service.calls);
        assertTrue(output.contains("Atsiliepimas klientui išsaugotas. ID=60"));
    }

    @Test
    void menuRepeatsUntilUserReturns() {
        String output = open(service, UserRole.CLIENT, "1", "1", "3", "0");

        assertEquals(List.of("getConversation 7 10", "getReviews 7 10"), service.calls);
        assertEquals(3, output.split("1 - Peržiūrėti pokalbį", -1).length - 1);
    }

    private String open(OrderInteractionService target, UserRole role, String... lines) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        BufferedReader input = new BufferedReader(new StringReader(String.join("\n", lines)));
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new OrderInteractionMenu(target, input, output).open(new UserSession(7L, "user", role));
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private FoodOrder order(Long id) {
        FoodOrder order = new FoodOrder(client, null);
        order.setId(id);
        return order;
    }

    private static class FakeInteractionService extends OrderInteractionService {
        private final List<String> calls = new ArrayList<>();
        private List<FoodOrder> orders = List.of();
        private List<OrderMessage> messages = List.of();
        private List<Review> reviews = List.of();

        FakeInteractionService() {
            super(null, null, null, null);
        }

        @Override public List<FoodOrder> listParticipantOrders(Long userId) { return orders; }

        @Override public List<OrderMessage> getConversation(Long userId, Long orderId) {
            calls.add("getConversation " + userId + " " + orderId);
            return messages;
        }

        @Override public OrderMessage sendMessage(Long userId, Long orderId, String content) {
            calls.add("sendMessage " + userId + " " + orderId + " " + content);
            OrderMessage message = new OrderMessage(null, null, content);
            message.setId(50L);
            return message;
        }

        @Override public List<Review> getReviews(Long userId, Long orderId) {
            calls.add("getReviews " + userId + " " + orderId);
            return reviews;
        }

        @Override public Review reviewRestaurant(Long id, Long orderId, byte rating, String comment) {
            return review("reviewRestaurant", id, orderId, rating, comment);
        }

        @Override public Review reviewDriver(Long id, Long orderId, byte rating, String comment) {
            return review("reviewDriver", id, orderId, rating, comment);
        }

        @Override public Review reviewClient(Long id, Long orderId, byte rating, String comment) {
            return review("reviewClient", id, orderId, rating, comment);
        }

        private Review review(String name, Long id, Long orderId, byte rating, String comment) {
            calls.add(name + " " + id + " " + orderId + " " + rating + " " + comment);
            Review review = new Review();
            review.setId(60L);
            return review;
        }
    }
}
