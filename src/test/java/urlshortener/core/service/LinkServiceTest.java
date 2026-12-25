package urlshortener.core.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import urlshortener.core.model.AppConfig;
import urlshortener.core.model.NotificationType;
import urlshortener.core.model.ShortLink;
import urlshortener.core.storage.AppData;
import urlshortener.core.validation.UrlValidator;

class LinkServiceTest {

    private static final String URL = "https://example.com";

    private AppData data;
    private AppConfig config;
    private LinkService linkService;
    private NotificationService notificationService;
    private Queue<String> codes;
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

        config =
                new AppConfig(
                        Duration.ofHours(24),
                        3,
                        6,
                        "clck.ru/",
                        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789");

        codes = new ArrayDeque<>(List.of("AAAAAA", "BBBBBB", "CCCCCC", "DDDDDD"));

        notificationService = new NotificationService(data, clock);

        linkService =
                new LinkService(
                        data,
                        config,
                        codes::remove,
                        notificationService,
                        clock,
                        new UrlValidator());
    }

    @Test
    void createsLinkWithConfiguredTtl() {
        ShortLink link = linkService.createLink(firstUserId, URL, 3);

        assertAll(
                () -> assertEquals("AAAAAA", link.getCode()),
                () -> assertEquals(URL, link.getOriginalUrl()),
                () -> assertEquals(firstUserId, link.getOwnerId()),
                () -> assertEquals(now, link.getCreatedAt()),
                () -> assertEquals(now.plus(config.getLinkTtl()), link.getExpiresAt()),
                () -> assertEquals(0, link.getClickCount()),
                () -> assertEquals(3, link.getClickLimit()),
                () -> assertTrue(data.isCodeUsed(link.getCode())),
                () -> assertSame(link, data.findLink(link.getCode())));
    }

    @Test
    void sameUrlForDifferentUsersProducesDifferentCodes() {
        ShortLink first = linkService.createLink(firstUserId, URL, 3);

        ShortLink second = linkService.createLink(secondUserId, URL, 3);

        assertNotEquals(first.getCode(), second.getCode());
        assertNotEquals(first.getOwnerId(), second.getOwnerId());
        assertEquals(first.getOriginalUrl(), second.getOriginalUrl());
    }

    @Test
    void sameUserCanShortenSameUrlMultipleTimes() {
        ShortLink first = linkService.createLink(firstUserId, URL, 3);

        ShortLink second = linkService.createLink(firstUserId, URL, 3);

        assertNotEquals(first.getCode(), second.getCode());
        assertEquals(2, linkService.getUserLinks(firstUserId).size());
    }

    @Test
    void generatorRetriesWhenCodeAlreadyExists() {
        ShortLink first = linkService.createLink(firstUserId, URL, 3);

        codes.clear();
        codes.add(first.getCode());
        codes.add("NEW123");

        ShortLink second = linkService.createLink(secondUserId, URL, 3);

        assertEquals("NEW123", second.getCode());
        assertSame(first, data.findLink(first.getCode()));
        assertEquals(2, data.getAllLinks().size());
    }

    @Test
    void deletedCodeCannotBeReused() {
        ShortLink first = linkService.createLink(firstUserId, URL, 3);

        linkService.deleteLink(firstUserId, first.getCode());

        codes.clear();
        codes.add(first.getCode());
        codes.add("NEW123");

        ShortLink second = linkService.createLink(firstUserId, URL, 3);

        assertEquals("NEW123", second.getCode());
        assertTrue(data.isCodeUsed(first.getCode()));
        assertNull(data.findLink(first.getCode()));
    }

    @Test
    void rejectsUnknownOwner() {
        assertThrows(
                IllegalArgumentException.class,
                () -> linkService.createLink(UUID.randomUUID(), URL, 3));

        assertTrue(data.getAllLinks().isEmpty());
    }

    @Test
    void rejectsInvalidUrl() {
        assertThrows(
                IllegalArgumentException.class,
                () -> linkService.createLink(firstUserId, "invalid", 3));

        assertTrue(data.getAllLinks().isEmpty());
        assertTrue(data.getAllUsedCodes().isEmpty());
    }

    @Test
    void rejectsNonPositiveClickLimit() {
        assertThrows(
                IllegalArgumentException.class, () -> linkService.createLink(firstUserId, URL, 0));

        assertThrows(
                IllegalArgumentException.class, () -> linkService.createLink(firstUserId, URL, -1));

        assertTrue(data.getAllLinks().isEmpty());
    }

    @Test
    void followLinkReturnsUrlAndCountsClick() {
        ShortLink link = linkService.createLink(firstUserId, URL, 3);

        String result = linkService.followLink(link.getCode());

        assertEquals(URL, result);
        assertEquals(1, link.getClickCount());
        assertEquals(2, link.getRemainingClicks());
        assertNotNull(data.findLink(link.getCode()));
    }

    @Test
    void lastAllowedClickRemovesLinkAndNotifiesOwner() {
        ShortLink link = linkService.createLink(firstUserId, URL, 1);

        assertEquals(URL, linkService.followLink(link.getCode()));

        assertNull(data.findLink(link.getCode()));
        assertTrue(data.isCodeUsed(link.getCode()));

        var notifications = notificationService.getPendingNotifications(firstUserId);

        assertEquals(1, notifications.size());

        assertEquals(NotificationType.LIMIT_REACHED, notifications.get(0).getType());

        assertThrows(IllegalStateException.class, () -> linkService.followLink(link.getCode()));
    }

    @Test
    void unknownCodeCannotBeFollowed() {
        assertThrows(IllegalArgumentException.class, () -> linkService.followLink("UNKNOWN"));
    }

    @Test
    void expiredLinkCannotBeFollowed() {
        ShortLink link =
                new ShortLink("OLD123", URL, firstUserId, now.minusSeconds(3600), now, 3, 0);

        data.addLink(link);

        assertThrows(IllegalStateException.class, () -> linkService.followLink(link.getCode()));

        assertNull(data.findLink(link.getCode()));
        assertEquals(0, link.getClickCount());

        assertEquals(
                NotificationType.TTL_EXPIRED,
                notificationService.getPendingNotifications(firstUserId).get(0).getType());
    }

    @Test
    void userCanSeeOnlyOwnLinks() {
        ShortLink first = linkService.createLink(firstUserId, URL, 3);

        ShortLink second = linkService.createLink(secondUserId, URL, 3);

        assertEquals(List.of(first), linkService.getUserLinks(firstUserId));

        assertEquals(List.of(second), linkService.getUserLinks(secondUserId));
    }

    @Test
    void ownerCanChangeClickLimit() {
        ShortLink link = linkService.createLink(firstUserId, URL, 3);

        linkService.followLink(link.getCode());

        linkService.changeClickLimit(firstUserId, link.getCode(), 5);

        assertEquals(5, link.getClickLimit());
        assertEquals(4, link.getRemainingClicks());

        assertThrows(
                IllegalArgumentException.class,
                () -> linkService.changeClickLimit(firstUserId, link.getCode(), 1));

        assertEquals(5, link.getClickLimit());
    }

    @Test
    void ownerCanChangeOriginalUrl() {
        ShortLink link = linkService.createLink(firstUserId, URL, 3);

        linkService.changeOriginalUrl(firstUserId, link.getCode(), "https://google.com");

        assertEquals("https://google.com", link.getOriginalUrl());

        assertThrows(
                IllegalArgumentException.class,
                () -> linkService.changeOriginalUrl(firstUserId, link.getCode(), "invalid"));

        assertEquals("https://google.com", linkService.followLink(link.getCode()));
    }

    @Test
    void anotherUserCannotModifyOrDeleteLink() {
        ShortLink link = linkService.createLink(firstUserId, URL, 3);

        assertThrows(
                IllegalArgumentException.class,
                () -> linkService.changeClickLimit(secondUserId, link.getCode(), 5));

        assertThrows(
                IllegalArgumentException.class,
                () ->
                        linkService.changeOriginalUrl(
                                secondUserId, link.getCode(), "https://google.com"));

        assertThrows(
                IllegalArgumentException.class,
                () -> linkService.deleteLink(secondUserId, link.getCode()));

        assertAll(
                () -> assertEquals(3, link.getClickLimit()),
                () -> assertEquals(URL, link.getOriginalUrl()),
                () -> assertSame(link, data.findLink(link.getCode())));
    }

    @Test
    void ownerCanDeleteLinkAndReceiveNotification() {
        ShortLink link = linkService.createLink(firstUserId, URL, 3);

        linkService.deleteLink(firstUserId, link.getCode());

        assertNull(data.findLink(link.getCode()));
        assertTrue(data.isCodeUsed(link.getCode()));

        var notifications = notificationService.getPendingNotifications(firstUserId);

        assertEquals(1, notifications.size());

        assertEquals(NotificationType.DELETED_BY_OWNER, notifications.get(0).getType());

        assertEquals(link.getCode(), notifications.get(0).getLinkCode());
    }
}
