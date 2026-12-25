package urlshortener.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShortLinkTest {

    private ShortLink link;
    private Instant createdAt;
    private Instant expiresAt;

    @BeforeEach
    void setUp() {
        createdAt = Instant.parse("2026-01-01T12:00:00Z");
        expiresAt = createdAt.plusSeconds(3600);

        link =
                new ShortLink(
                        "Ab123C",
                        "https://example.com",
                        UUID.randomUUID(),
                        createdAt,
                        expiresAt,
                        3,
                        0);
    }

    @Test
    void newLinkHasCorrectInitialState() {
        assertAll(
                () -> assertEquals("Ab123C", link.getCode()),
                () -> assertEquals(0, link.getClickCount()),
                () -> assertEquals(3, link.getClickLimit()),
                () -> assertEquals(3, link.getRemainingClicks()),
                () -> assertFalse(link.isLimitReached()),
                () -> assertFalse(link.isExpired(createdAt)));
    }

    @Test
    void incrementClickCountReducesRemainingClicks() {
        link.incrementClickCount();

        assertEquals(1, link.getClickCount());
        assertEquals(2, link.getRemainingClicks());
    }

    @Test
    void clickLimitCannotBeExceeded() {
        link.incrementClickCount();
        link.incrementClickCount();
        link.incrementClickCount();

        assertTrue(link.isLimitReached());
        assertEquals(0, link.getRemainingClicks());

        assertThrows(IllegalStateException.class, link::incrementClickCount);

        assertEquals(3, link.getClickCount());
    }

    @Test
    void expirationBoundaryIsInclusive() {
        assertFalse(link.isExpired(expiresAt.minusNanos(1)));
        assertTrue(link.isExpired(expiresAt));
        assertTrue(link.isExpired(expiresAt.plusSeconds(1)));
    }

    @Test
    void clickLimitMustRemainGreaterThanClickCount() {
        link.incrementClickCount();

        link.changeClickLimit(5);

        assertEquals(5, link.getClickLimit());
        assertEquals(4, link.getRemainingClicks());

        assertThrows(IllegalArgumentException.class, () -> link.changeClickLimit(1));

        assertThrows(IllegalArgumentException.class, () -> link.changeClickLimit(0));

        assertEquals(5, link.getClickLimit());
    }

    @Test
    void changingUrlPreservesOtherParameters() {
        UUID ownerId = link.getOwnerId();

        link.incrementClickCount();
        link.changeOriginalUrl("https://google.com");

        assertAll(
                () -> assertEquals("https://google.com", link.getOriginalUrl()),
                () -> assertEquals("Ab123C", link.getCode()),
                () -> assertEquals(ownerId, link.getOwnerId()),
                () -> assertEquals(createdAt, link.getCreatedAt()),
                () -> assertEquals(expiresAt, link.getExpiresAt()),
                () -> assertEquals(3, link.getClickLimit()),
                () -> assertEquals(1, link.getClickCount()));
    }
}
