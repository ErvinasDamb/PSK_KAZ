package com.example.javakur;

import com.example.javakur.model.Driver;
import com.example.javakur.model.VehicleType;
import com.example.javakur.exception.ValidationException;
import com.example.javakur.model.Admin;
import com.example.javakur.model.Client;
import com.example.javakur.model.User;
import com.example.javakur.repository.UserRepository;
import com.example.javakur.service.UserService;
import com.example.javakur.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceGuiCrudTest {
    private final FakeUserRepository repository = new FakeUserRepository();
    private final UserService service = new UserService(repository);

    private Client client;

    @BeforeEach
    void setUp() {
        repository.values.clear();
        client = new Client("client", PasswordUtil.hashPassword("password123"),
                "Jonas", "Jonaitis", "jonas@example.com", "Vilniaus g. 1");
        client.setId(1L);
        repository.values.add(client);
    }

    @Test
    void adminCanBeCreatedFromUserForm() {
        Admin admin = service.createAdmin(
                "admin2", "password123", "Asta", "Adminė", "admin2@example.com");

        assertEquals(2L, admin.getId());
        assertTrue(PasswordUtil.verifyPassword("password123", admin.getPasswordHash()));
    }

    @Test
    void commonAndClientFieldsCanBeUpdated() {
        User updated = service.updateUser(client.getId(), "client-new", "",
                "Jonas", "Naujasis", "new@example.com", "Kauno g. 2", null);

        assertEquals("client-new", updated.getUsername());
        assertEquals("Naujasis", updated.getSurname());
        assertEquals("Kauno g. 2", ((Client) updated).getDeliveryAddress());
    }

    @Test
    void updateRejectsCredentialsUsedByAnotherUser() {
        Admin other = new Admin("taken", "hash", "A", "B", "taken@example.com");
        other.setId(2L);
        repository.values.add(other);

        assertThrows(ValidationException.class, () -> service.updateUser(
                client.getId(), "taken", "", "Jonas", "Jonaitis",
                "jonas@example.com", "Vilniaus g. 1", null));
    }
    @Test
    void updateRejectsMissingIdOrUnknownUser() {
        for (Long id : new Long[]{null, 999L}) {
            assertThrows(ValidationException.class, () -> service.updateUser(
                    id, "client", "", "Jonas", "Jonaitis",
                    "jonas@example.com", "Vilniaus g. 1", null));
        }
    }

    @Test
    void updateRejectsBlankProfileFields() {
        String[][] cases = {
                {" ", "Jonas", "Jonaitis", "jonas@example.com"},
                {"client", " ", "Jonaitis", "jonas@example.com"},
                {"client", "Jonas", " ", "jonas@example.com"},
                {"client", "Jonas", "Jonaitis", " "}
        };
        for (String[] value : cases) {
            assertThrows(ValidationException.class, () -> service.updateUser(
                    client.getId(), value[0], "", value[1], value[2],
                    value[3], "Vilniaus g. 1", null));
        }
    }

    @Test
    void updateRejectsEmailUsedByAnotherUser() {
        Admin other = new Admin("other", "hash", "A", "B", "taken@example.com");
        other.setId(2L);
        repository.values.add(other);

        assertThrows(ValidationException.class, () -> service.updateUser(
                client.getId(), "client", "", "Jonas", "Jonaitis",
                "taken@example.com", "Vilniaus g. 1", null));
    }

    @Test
    void updateTrimsTextValues() {
        User updated = service.updateUser(client.getId(), " client ", "",
                " Jonas ", " Jonaitis ", " jonas@example.com ", " Kauno g. 2 ", null);

        assertEquals("client", updated.getUsername());
        assertEquals("Jonas", updated.getName());
        assertEquals("Jonaitis", updated.getSurname());
        assertEquals("jonas@example.com", updated.getEmail());
        assertEquals("Kauno g. 2", ((Client) updated).getDeliveryAddress());
    }

    @Test
    void updateRejectsTooShortPasswordAndKeepsOldOne() {
        assertThrows(ValidationException.class, () -> service.updateUser(
                client.getId(), "client", "1234567", "Jonas", "Jonaitis",
                "jonas@example.com", "Vilniaus g. 1", null));
        assertTrue(PasswordUtil.verifyPassword("password123", client.getPasswordHash()));
    }

    @Test
    void updateAcceptsPasswordOfMinimumLength() {
        User updated = service.updateUser(client.getId(), "client", "12345678",
                "Jonas", "Jonaitis", "jonas@example.com", "Vilniaus g. 1", null);

        assertTrue(PasswordUtil.verifyPassword("12345678", updated.getPasswordHash()));
    }

    @Test
    void emptyNewPasswordKeepsOldOne() {
        for (String password : new String[]{null, "", "   "}) {
            User updated = service.updateUser(client.getId(), "client", password,
                    "Jonas", "Jonaitis", "jonas@example.com", "Vilniaus g. 1", null);

            assertTrue(PasswordUtil.verifyPassword("password123", updated.getPasswordHash()));
        }
    }

    @Test
    void updateRejectsMissingClientAddress() {
        for (String address : new String[]{null, "   "}) {
            assertThrows(ValidationException.class, () -> service.updateUser(
                    client.getId(), "client", "", "Jonas", "Jonaitis",
                    "jonas@example.com", address, null));
        }
    }

    @Test
    void updateRequiresVehicleTypeForDriver() {
        Driver driver = addDriver();

        assertThrows(ValidationException.class, () -> service.updateUser(
                driver.getId(), "driver", "", "Petras", "Petraitis",
                "driver@example.com", null, null));
        assertEquals(VehicleType.CAR, driver.getVehicleType());
    }

    @Test
    void driverVehicleTypeCanBeUpdated() {
        Driver driver = addDriver();

        service.updateUser(driver.getId(), "driver", "", "Petras", "Petraitis",
                "driver@example.com", null, VehicleType.BICYCLE);

        assertEquals(VehicleType.BICYCLE, driver.getVehicleType());
    }

    private Driver addDriver() {
        Driver driver = new Driver("driver", "hash", "Petras", "Petraitis",
                "driver@example.com", VehicleType.CAR);
        driver.setId(2L);
        repository.values.add(driver);
        return driver;
    }

    private static class FakeUserRepository extends UserRepository {
        private final List<User> values = new ArrayList<>();

        @Override
        public User save(User user) {
            user.setId((long) values.size() + 1);
            values.add(user);
            return user;
        }

        @Override
        public User update(User user) {
            return user;
        }

        @Override
        public Optional<User> findById(Long id) {
            return values.stream().filter(user -> user.getId().equals(id)).findFirst();
        }

        @Override
        public Optional<User> findByUsername(String username) {
            return values.stream().filter(user -> user.getUsername().equals(username)).findFirst();
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return values.stream().filter(user -> user.getEmail().equals(email)).findFirst();
        }
    }
}
