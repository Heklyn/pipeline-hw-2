package urlshortener.core.service;

import java.util.UUID;
import urlshortener.core.model.User;
import urlshortener.core.storage.AppData;

public class UserService {

    private final AppData data;

    public UserService(AppData data) {
        this.data = data;
    }

    public User createUser() {
        UUID id;

        do {
            id = UUID.randomUUID();
        } while (data.userExists(id));

        User user = new User(id);
        data.addUser(user);

        return user;
    }

    public User findUser(UUID id) {
        return data.findUser(id);
    }

    public boolean userExists(UUID id) {
        return data.userExists(id);
    }
}
