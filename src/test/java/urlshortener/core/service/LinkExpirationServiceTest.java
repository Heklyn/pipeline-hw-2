package urlshortener.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import urlshortener.core.model.NotificationType;
import urlshortener.core.model.ShortLink;
import urlshortener.core.storage.AppData;

class LinkExpirationServiceTest {

    private AppData data;
    private NotificationService notificationService;
    private LinkExpirationService expirationService;
    private UUID firstUserId;
    private UUID secondUserId;
    private Instant now;

    @BeforeEach
    void setUp() {
        data = new AppData();

        UserService userService = new UserService(data);

        firstUserId = userService.createUser().getId();
        secondUserId = userService.createUser().getId();

        now = Instant.parse("2026-01-01T12:00:00Z");

        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        notificationService = new NotificationService(data, clock);

        expirationService = new LinkExpirationService(data, notificationService, clock);
    }

    private ShortLink createLink(String code, UUID ownerId, Instant expiresAt) {

        ShortLink link =
                new ShortLink(
                        code,
                        "https://example.com",
                        ownerId,
                        now.minusSeconds(3600),
                        expiresAt,
                        3,
                        0);

        data.addLink(link);

        return link;
    }

    @Test
    void removesExpiredLinksOfAllUsers() {
        createLink("ExpiredA", firstUserId, now);
        createLink("ExpiredB", secondUserId, now.minusSeconds(1));
        createLink("ActiveC", firstUserId, now.plusSeconds(60));

        expirationService.removeExpiredLinks();

        assertNull(data.findLink("ExpiredA"));
        assertNull(data.findLink("ExpiredB"));
        assertNotNull(data.findLink("ActiveC"));
        assertEquals(1, data.getAllLinks().size());

        assertTrue(data.isCodeUsed("ExpiredA"));
        assertTrue(data.isCodeUsed("ExpiredB"));
    }

    @Test
    void createsExpirationNotificationForOwner() {
        createLink("ExpiredA", firstUserId, now);

        expirationService.removeExpiredLinks();

        var notifications = notificationService.getPendingNotifications(firstUserId);

        assertEquals(1, notifications.size());

        assertEquals(NotificationType.TTL_EXPIRED, notifications.get(0).getType());

        assertEquals("ExpiredA", notifications.get(0).getLinkCode());

        assertTrue(notificationService.getPendingNotifications(secondUserId).isEmpty());
    }

    @Test
    void repeatedCleanupDoesNotCreateDuplicateNotifications() {
        createLink("ExpiredA", firstUserId, now);

        expirationService.removeExpiredLinks();
        expirationService.removeExpiredLinks();

        assertEquals(1, notificationService.getPendingNotifications(firstUserId).size());

        assertTrue(data.getAllLinks().isEmpty());
    }
}
