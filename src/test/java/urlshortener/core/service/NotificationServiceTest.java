package urlshortener.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import urlshortener.core.model.Notification;
import urlshortener.core.model.NotificationType;
import urlshortener.core.storage.AppData;

class NotificationServiceTest {

    private NotificationService service;
    private UUID firstUserId;
    private UUID secondUserId;
    private Instant now;

    @BeforeEach
    void setUp() {
        AppData data = new AppData();
        UserService userService = new UserService(data);

        firstUserId = userService.createUser().getId();
        secondUserId = userService.createUser().getId();

        now = Instant.parse("2026-01-01T12:00:00Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        service = new NotificationService(data, clock);
    }

    @Test
    void createsNotificationWithCorrectParameters() {
        service.createNotification(firstUserId, "Ab123C", NotificationType.TTL_EXPIRED);

        List<Notification> notifications = service.getPendingNotifications(firstUserId);

        assertEquals(1, notifications.size());

        Notification notification = notifications.get(0);

        assertAll(
                () -> assertEquals(firstUserId, notification.getUserId()),
                () -> assertEquals("Ab123C", notification.getLinkCode()),
                () -> assertEquals(NotificationType.TTL_EXPIRED, notification.getType()),
                () -> assertEquals(now, notification.getCreatedAt()));
    }

    @Test
    void notificationsAreIsolatedByUser() {
        service.createNotification(firstUserId, "Ab123C", NotificationType.LIMIT_REACHED);

        assertEquals(1, service.getPendingNotifications(firstUserId).size());

        assertTrue(service.getPendingNotifications(secondUserId).isEmpty());
    }

    @Test
    void markingDeliveredClearsOnlyCurrentUserNotifications() {
        service.createNotification(firstUserId, "Ab123C", NotificationType.TTL_EXPIRED);

        service.createNotification(secondUserId, "Cd456E", NotificationType.LIMIT_REACHED);

        service.markNotificationsDelivered(firstUserId);

        assertTrue(service.getPendingNotifications(firstUserId).isEmpty());

        assertEquals(1, service.getPendingNotifications(secondUserId).size());
    }

    @Test
    void multipleNotificationsPreserveInsertionOrder() {
        service.createNotification(firstUserId, "Ab123C", NotificationType.TTL_EXPIRED);

        service.createNotification(firstUserId, "Cd456E", NotificationType.DELETED_BY_OWNER);

        List<Notification> notifications = service.getPendingNotifications(firstUserId);

        assertEquals(2, notifications.size());
        assertEquals("Ab123C", notifications.get(0).getLinkCode());
        assertEquals("Cd456E", notifications.get(1).getLinkCode());
    }
}
