package urlshortener.core.model;

import java.util.Objects;
import java.util.UUID;

public class User {

    private final UUID id;

    public User(UUID id) {
        this.id = Objects.requireNonNull(id, "User UUID must not be null");
    }

    public UUID getId() {
        return id;
    }
}
