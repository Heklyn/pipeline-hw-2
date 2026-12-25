package urlshortener.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import urlshortener.core.model.User;
import urlshortener.core.storage.AppData;

class UserServiceTest {

    private AppData data;
    private UserService userService;

    @BeforeEach
    void setUp() {
        data = new AppData();
        userService = new UserService(data);
    }

    @Test
    void createsUserWithUuid() {
        User user = userService.createUser();

        assertNotNull(user.getId());
        assertEquals(1, data.getAllUsers().size());
    }

    @Test
    void createsDifferentUsersWithUniqueUuids() {
        User first = userService.createUser();
        User second = userService.createUser();

        assertNotEquals(first.getId(), second.getId());
        assertEquals(2, data.getAllUsers().size());
    }

    @Test
    void findsExistingUser() {
        User user = userService.createUser();

        assertSame(user, userService.findUser(user.getId()));
        assertTrue(userService.userExists(user.getId()));
    }

    @Test
    void unknownUserDoesNotExist() {
        UUID id = UUID.randomUUID();

        assertNull(userService.findUser(id));
        assertFalse(userService.userExists(id));
    }
}
