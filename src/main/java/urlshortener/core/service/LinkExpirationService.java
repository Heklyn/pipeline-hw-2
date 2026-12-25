package urlshortener.core.service;

import java.time.Clock;
import java.time.Instant;
import urlshortener.core.model.NotificationType;
import urlshortener.core.model.ShortLink;
import urlshortener.core.storage.AppData;

public class LinkExpirationService {

    private final AppData data;
    private final NotificationService notificationService;
    private final Clock clock;

    public LinkExpirationService(
            AppData data, NotificationService notificationService, Clock clock) {

        this.data = data;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    public void removeExpiredLinks() {
        Instant now = Instant.now(clock);

        for (ShortLink link : data.getAllLinks()) {
            if (link.isExpired(now)) {
                data.removeLink(link.getCode());

                notificationService.createNotification(
                        link.getOwnerId(), link.getCode(), NotificationType.TTL_EXPIRED);
            }
        }
    }
}
