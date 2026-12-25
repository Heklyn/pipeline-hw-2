package urlshortener.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import urlshortener.core.model.AppConfig;
import urlshortener.core.model.NotificationType;
import urlshortener.core.model.ShortLink;
import urlshortener.core.service.LinkExpirationService;
import urlshortener.core.service.LinkService;
import urlshortener.core.service.NotificationService;
import urlshortener.core.service.UserService;
import urlshortener.core.storage.AppData;
import urlshortener.core.validation.UrlValidator;
import urlshortener.infra.generator.SecureCodeGenerator;
import urlshortener.infra.storage.FileStorage;

class ApplicationIntegrationTest {

    @TempDir Path tempDirectory;

    private AppData data;
    private AppConfig config;
    private FileStorage storage;
    private UserService userService;
    private LinkService linkService;
    private NotificationService notificationService;
    private Instant now;

    @BeforeEach
    void setUp() throws IOException {
        storage = new FileStorage(tempDirectory);
        data = storage.load();

        now = Instant.parse("2026-01-01T12:00:00Z");

        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        config =
                new AppConfig(
                        Duration.ofHours(24),
                        3,
                        6,
                        "clck.ru/",
                        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");

        userService = new UserService(data);

        notificationService = new NotificationService(data, clock);

        linkService =
                new LinkService(
                        data,
                        config,
                        new SecureCodeGenerator(config.getCodeLength(), config.getCodeCharacters()),
                        notificationService,
                        clock,
                        new UrlValidator());
    }

    @Test
    void linkLifecycle() throws IOException {
        UUID ownerId = userService.createUser().getId();
        UUID otherUserId = userService.createUser().getId();

        String url = "https://example.com";

        ShortLink first = linkService.createLink(ownerId, url, 2);
        ShortLink second = linkService.createLink(otherUserId, url, 3);

        assertNotEquals(first.getCode(), second.getCode());

        assertEquals(url, linkService.followLink(first.getCode()));
        assertEquals(1, first.getRemainingClicks());

        assertEquals(url, linkService.followLink(first.getCode()));

        assertNull(data.findLink(first.getCode()));
        assertTrue(data.isCodeUsed(first.getCode()));

        assertThrows(IllegalStateException.class, () -> linkService.followLink(first.getCode()));

        assertEquals(3, second.getRemainingClicks());

        assertEquals(
                NotificationType.LIMIT_REACHED,
                notificationService.getPendingNotifications(ownerId).get(0).getType());

        assertTrue(notificationService.getPendingNotifications(otherUserId).isEmpty());

        storage.save(data);

        AppData restored = storage.load();

        assertNull(restored.findLink(first.getCode()));
        assertNotNull(restored.findLink(second.getCode()));
        assertTrue(restored.isCodeUsed(first.getCode()));
        assertEquals(1, restored.getNotifications(ownerId).size());
    }

    @Test
    void saveAndRestoreData() throws IOException {
        UUID ownerId = userService.createUser().getId();

        ShortLink active = linkService.createLink(ownerId, "https://example.com", 5);

        ShortLink deleted = linkService.createLink(ownerId, "https://google.com", 3);

        linkService.followLink(active.getCode());

        linkService.deleteLink(ownerId, deleted.getCode());

        storage.save(data);

        AppData restored = storage.load();

        assertTrue(restored.userExists(ownerId));
        assertEquals(1, restored.getAllUsers().size());
        assertEquals(1, restored.getAllLinks().size());
        assertEquals(2, restored.getAllUsedCodes().size());

        ShortLink restoredLink = restored.findLink(active.getCode());

        assertNotNull(restoredLink);

        assertAll(
                () -> assertEquals(active.getCode(), restoredLink.getCode()),
                () -> assertEquals(active.getOriginalUrl(), restoredLink.getOriginalUrl()),
                () -> assertEquals(ownerId, restoredLink.getOwnerId()),
                () -> assertEquals(active.getCreatedAt(), restoredLink.getCreatedAt()),
                () -> assertEquals(active.getExpiresAt(), restoredLink.getExpiresAt()),
                () -> assertEquals(5, restoredLink.getClickLimit()),
                () -> assertEquals(1, restoredLink.getClickCount()));

        assertNull(restored.findLink(deleted.getCode()));
        assertTrue(restored.isCodeUsed(deleted.getCode()));

        var notifications = restored.getNotifications(ownerId);

        assertEquals(1, notifications.size());

        assertEquals(NotificationType.DELETED_BY_OWNER, notifications.get(0).getType());

        assertEquals(deleted.getCode(), notifications.get(0).getLinkCode());

        assertEquals(ownerId, notifications.get(0).getUserId());
        assertEquals(now, notifications.get(0).getCreatedAt());
    }

    @Test
    void expiredLinkAfterRestart() throws IOException {
        UUID ownerId = userService.createUser().getId();

        ShortLink link = linkService.createLink(ownerId, "https://example.com", 3);

        storage.save(data);

        AppData restored = storage.load();

        assertNotNull(restored.findLink(link.getCode()));

        Clock restartClock = Clock.fixed(now.plus(config.getLinkTtl()), ZoneOffset.UTC);

        NotificationService restoredNotifications = new NotificationService(restored, restartClock);

        LinkExpirationService expirationService =
                new LinkExpirationService(restored, restoredNotifications, restartClock);

        expirationService.removeExpiredLinks();

        assertNull(restored.findLink(link.getCode()));
        assertTrue(restored.isCodeUsed(link.getCode()));

        var notifications = restoredNotifications.getPendingNotifications(ownerId);

        assertEquals(1, notifications.size());

        assertEquals(NotificationType.TTL_EXPIRED, notifications.get(0).getType());

        assertEquals(link.getCode(), notifications.get(0).getLinkCode());

        storage.save(restored);

        AppData loadedAgain = storage.load();

        assertNull(loadedAgain.findLink(link.getCode()));
        assertTrue(loadedAgain.isCodeUsed(link.getCode()));
        assertEquals(1, loadedAgain.getNotifications(ownerId).size());
    }
}
