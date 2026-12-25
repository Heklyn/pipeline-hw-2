package urlshortener.core.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import urlshortener.core.model.Notification;
import urlshortener.core.model.NotificationType;
import urlshortener.core.storage.AppData;

public class NotificationService {

    private final AppData data;
    private final Clock clock;

    public NotificationService(AppData data, Clock clock) {
        this.data = data;
        this.clock = clock;
    }

    public void createNotification(UUID userId, String linkCode, NotificationType type) {

        Notification notification = new Notification(userId, linkCode, type, Instant.now(clock));

        data.addNotification(notification);
    }

    public List<Notification> getPendingNotifications(UUID userId) {
        return data.getNotifications(userId);
    }

    public void markNotificationsDelivered(UUID userId) {
        data.clearNotifications(userId);
    }
}
