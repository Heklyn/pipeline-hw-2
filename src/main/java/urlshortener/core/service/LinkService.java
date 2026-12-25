package urlshortener.core.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import urlshortener.core.model.AppConfig;
import urlshortener.core.model.NotificationType;
import urlshortener.core.model.ShortLink;
import urlshortener.core.port.CodeGenerator;
import urlshortener.core.storage.AppData;
import urlshortener.core.validation.UrlValidator;

public class LinkService {

    private final AppData data;
    private final AppConfig config;
    private final CodeGenerator codeGenerator;
    private final NotificationService notificationService;
    private final Clock clock;
    private final UrlValidator urlValidator;

    public LinkService(
            AppData data,
            AppConfig config,
            CodeGenerator codeGenerator,
            NotificationService notificationService,
            Clock clock,
            UrlValidator urlValidator) {

        this.data = data;
        this.config = config;
        this.codeGenerator = codeGenerator;
        this.notificationService = notificationService;
        this.clock = clock;
        this.urlValidator = urlValidator;
    }

    public void validateCreationParameters(String originalUrl, int clickLimit) {

        urlValidator.validate(originalUrl);

        if (clickLimit <= 0) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }
    }

    public ShortLink createLink(UUID ownerId, String originalUrl, int clickLimit) {

        if (!data.userExists(ownerId)) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        validateCreationParameters(originalUrl, clickLimit);

        String code;

        do {
            code = codeGenerator.generate();
        } while (data.isCodeUsed(code));

        Instant createdAt = Instant.now(clock);
        Instant expiresAt = createdAt.plus(config.getLinkTtl());

        ShortLink link =
                new ShortLink(code, originalUrl, ownerId, createdAt, expiresAt, clickLimit, 0);

        data.addLink(link);

        return link;
    }

    public String followLink(String code) {
        ShortLink link = requireActiveLink(code);

        String originalUrl = link.getOriginalUrl();

        link.incrementClickCount();

        if (link.isLimitReached()) {
            deactivateLink(link, NotificationType.LIMIT_REACHED);
        }

        return originalUrl;
    }

    public List<ShortLink> getUserLinks(UUID ownerId) {
        if (!data.userExists(ownerId)) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        List<ShortLink> links = data.findLinksByOwner(ownerId);
        Instant now = Instant.now(clock);

        links.removeIf(
                link -> {
                    if (link.isExpired(now)) {
                        deactivateLink(link, NotificationType.TTL_EXPIRED);
                        return true;
                    }

                    return false;
                });

        links.sort(Comparator.comparing(ShortLink::getCreatedAt).thenComparing(ShortLink::getCode));

        return links;
    }

    public ShortLink getUserLink(UUID ownerId, String code) {
        return requireOwnedLink(ownerId, code);
    }

    public void changeClickLimit(UUID ownerId, String code, int newLimit) {

        ShortLink link = requireOwnedLink(ownerId, code);

        if (newLimit <= link.getClickCount()) {
            throw new IllegalArgumentException(
                    "Новый лимит должен быть больше количества переходов");
        }

        link.changeClickLimit(newLimit);
    }

    public void changeOriginalUrl(UUID ownerId, String code, String newUrl) {

        ShortLink link = requireOwnedLink(ownerId, code);

        urlValidator.validate(newUrl);
        link.changeOriginalUrl(newUrl);
    }

    public void deleteLink(UUID ownerId, String code) {
        ShortLink link = requireOwnedLink(ownerId, code);

        deactivateLink(link, NotificationType.DELETED_BY_OWNER);
    }

    private ShortLink requireActiveLink(String code) {
        ShortLink link = data.findLink(code);

        if (link == null) {
            if (data.isCodeUsed(code)) {
                throw new IllegalStateException("Ссылка больше недоступна");
            }

            throw new IllegalArgumentException("Ссылка не найдена");
        }

        if (link.isExpired(Instant.now(clock))) {
            deactivateLink(link, NotificationType.TTL_EXPIRED);

            throw new IllegalStateException("Срок действия ссылки истёк");
        }

        if (link.isLimitReached()) {
            deactivateLink(link, NotificationType.LIMIT_REACHED);

            throw new IllegalStateException("Лимит переходов исчерпан");
        }

        return link;
    }

    private ShortLink requireOwnedLink(UUID ownerId, String code) {
        ShortLink link = requireActiveLink(code);

        if (!link.getOwnerId().equals(ownerId)) {
            throw new IllegalArgumentException("Ссылка не принадлежит текущему пользователю");
        }

        return link;
    }

    private void deactivateLink(ShortLink link, NotificationType type) {

        ShortLink removed = data.removeLink(link.getCode());

        if (removed != null) {
            notificationService.createNotification(removed.getOwnerId(), removed.getCode(), type);
        }
    }
}
