package urlshortener.core.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Notification {

    private final UUID userId;
    private final String linkCode;
    private final NotificationType type;
    private final Instant createdAt;

    public Notification(UUID userId, String linkCode, NotificationType type, Instant createdAt) {

        this.userId = Objects.requireNonNull(userId);
        this.linkCode = Objects.requireNonNull(linkCode);
        this.type = Objects.requireNonNull(type);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public UUID getUserId() {
        return userId;
    }

    public String getLinkCode() {
        return linkCode;
    }

    public NotificationType getType() {
        return type;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
