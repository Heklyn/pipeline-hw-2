package urlshortener.core.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class ShortLink {

    private final String code;
    private String originalUrl;
    private final UUID ownerId;
    private final Instant createdAt;
    private final Instant expiresAt;
    private int clickLimit;
    private int clickCount;

    public ShortLink(
            String code,
            String originalUrl,
            UUID ownerId,
            Instant createdAt,
            Instant expiresAt,
            int clickLimit,
            int clickCount) {

        this.code = Objects.requireNonNull(code);
        this.originalUrl = Objects.requireNonNull(originalUrl);
        this.ownerId = Objects.requireNonNull(ownerId);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);

        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("Expiration time must be after creation time");
        }

        if (clickLimit <= 0) {
            throw new IllegalArgumentException("Click limit must be positive");
        }

        if (clickCount < 0 || clickCount > clickLimit) {
            throw new IllegalArgumentException("Invalid click count");
        }

        this.clickLimit = clickLimit;
        this.clickCount = clickCount;
    }

    public String getCode() {
        return code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getClickLimit() {
        return clickLimit;
    }

    public int getClickCount() {
        return clickCount;
    }

    public int getRemainingClicks() {
        return clickLimit - clickCount;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isLimitReached() {
        return clickCount >= clickLimit;
    }

    public void incrementClickCount() {
        if (isLimitReached()) {
            throw new IllegalStateException("Click limit has already been reached");
        }

        clickCount++;
    }

    public void changeClickLimit(int newLimit) {
        if (isLimitReached()) {
            throw new IllegalStateException("Click limit has already been reached");
        }

        if (newLimit <= clickCount) {
            throw new IllegalArgumentException("New limit must be greater than click count");
        }

        clickLimit = newLimit;
    }

    public void changeOriginalUrl(String newUrl) {
        originalUrl = Objects.requireNonNull(newUrl);
    }
}
