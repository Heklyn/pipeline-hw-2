package urlshortener.ui;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import urlshortener.core.model.AppConfig;
import urlshortener.core.model.Notification;
import urlshortener.core.model.ShortLink;
import urlshortener.core.model.User;
import urlshortener.core.port.BrowserOpener;
import urlshortener.core.service.LinkExpirationService;
import urlshortener.core.service.LinkService;
import urlshortener.core.service.NotificationService;
import urlshortener.core.service.UserService;

public class ConsoleUI {

    private final ConsoleInput input;
    private final AppConfig config;
    private final UserService userService;
    private final LinkService linkService;
    private final NotificationService notificationService;
    private final LinkExpirationService expirationService;
    private final BrowserOpener browserOpener;
    private final Clock clock;

    private UUID currentUserId;

    public ConsoleUI(
            ConsoleInput input,
            AppConfig config,
            UserService userService,
            LinkService linkService,
            NotificationService notificationService,
            LinkExpirationService expirationService,
            BrowserOpener browserOpener,
            Clock clock) {

        this.input = input;
        this.config = config;
        this.userService = userService;
        this.linkService = linkService;
        this.notificationService = notificationService;
        this.expirationService = expirationService;
        this.browserOpener = browserOpener;
        this.clock = clock;
    }

    public void run() {
        try {
            while (true) {
                refreshState();
                printMainMenu();

                try {
                    int maxChoice = currentUserId == null ? 4 : 5;
                    int choice = readMenuChoice("Выберите действие: ", 0, maxChoice);

                    if (choice == 0) {
                        return;
                    }

                    handleMainChoice(choice);

                } catch (IllegalArgumentException | IllegalStateException e) {
                    printError(e);
                } finally {
                    refreshState();
                }
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nВвод завершён.");
        }
    }

    private void printMainMenu() {
        System.out.println("\n=== Сервис сокращения ссылок ===");

        if (currentUserId == null) {
            System.out.println("Статус: гость");
        } else {
            System.out.println("UUID: " + currentUserId);
        }

        System.out.println();
        System.out.println("1. Создать короткую ссылку");
        System.out.println("2. Перейти по короткой ссылке");

        if (currentUserId == null) {
            System.out.println("3. Войти по UUID");
        } else {
            System.out.println("3. Мои ссылки");
        }

        System.out.println("4. Справка");

        if (currentUserId != null) {
            System.out.println("5. Выйти из аккаунта");
        }

        System.out.println("0. Выход");
    }

    private void handleMainChoice(int choice) {
        switch (choice) {
            case 1 -> createLink();
            case 2 -> followLink();
            case 3 -> {
                if (currentUserId == null) {
                    login();
                } else {
                    showMyLinks();
                }
            }
            case 4 -> printHelp();
            case 5 -> logout();
            default -> throw new IllegalArgumentException("Неизвестное действие");
        }
    }

    private void createLink() {
        String originalUrl = readLine("Введите исходный URL: ");

        int defaultLimit = config.getDefaultClickLimit();

        int clickLimit =
                readIntOrDefault("Лимит переходов (Enter = " + defaultLimit + "): ", defaultLimit);

        linkService.validateCreationParameters(originalUrl, clickLimit);

        boolean newUser = currentUserId == null;

        UUID ownerId;

        if (newUser) {
            User user = userService.createUser();
            ownerId = user.getId();
        } else {
            ownerId = currentUserId;
        }

        ShortLink link = linkService.createLink(ownerId, originalUrl, clickLimit);

        if (newUser) {
            currentUserId = ownerId;

            System.out.println("\nСоздан новый пользователь.");
            System.out.println("Ваш UUID: " + currentUserId);
            System.out.println("Сохраните UUID для последующих входов.");
        }

        System.out.println("\nСсылка успешно создана.");
        printLinkDetails(link);
    }

    private void followLink() {
        String value = readLine("Введите короткую ссылку или код: ");

        String code = extractCode(value);

        String originalUrl = linkService.followLink(code);

        System.out.println("Переход по адресу: " + originalUrl);

        try {
            browserOpener.open(originalUrl);
        } catch (IOException e) {
            System.out.println("Не удалось открыть браузер: " + e.getMessage());
            System.out.println("Переход учтён в лимите.");
        }
    }

    private String extractCode(String value) {
        String domain = config.getLinkDomain();

        if (value.startsWith(domain)) {
            value = value.substring(domain.length());
        }

        if (!value.matches("[A-Za-z0-9]+")) {
            throw new IllegalArgumentException("Некорректная короткая ссылка");
        }

        return value;
    }

    private void login() {
        String value = readLine("Введите UUID: ");

        UUID id;

        try {
            id = UUID.fromString(value);

            if (!id.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Некорректный формат UUID");
        }

        if (!userService.userExists(id)) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        currentUserId = id;

        System.out.println("Вход выполнен успешно.");

        refreshState();
    }

    private void logout() {
        refreshState();

        currentUserId = null;

        System.out.println("Вы вышли из аккаунта.");
    }

    private void showMyLinks() {
        while (true) {
            refreshState();

            List<ShortLink> links = linkService.getUserLinks(currentUserId);

            System.out.println("\n=== Мои ссылки ===");

            if (links.isEmpty()) {
                System.out.println("У вас нет действующих ссылок.");
                return;
            }

            for (int i = 0; i < links.size(); i++) {
                ShortLink link = links.get(i);

                System.out.printf(
                        "%d. %s — осталось: %d%n",
                        i + 1, formatShortLink(link.getCode()), link.getRemainingClicks());
            }

            System.out.println("0. Назад");

            try {
                int choice = readMenuChoice("Выберите ссылку: ", 0, links.size());

                if (choice == 0) {
                    return;
                }

                String code = links.get(choice - 1).getCode();

                showLinkMenu(code);

            } catch (IllegalArgumentException | IllegalStateException e) {
                printError(e);
            } finally {
                refreshState();
            }
        }
    }

    private void showLinkMenu(String code) {
        while (true) {
            refreshState();

            ShortLink link;

            try {
                link = linkService.getUserLink(currentUserId, code);
            } catch (IllegalArgumentException | IllegalStateException e) {
                printError(e);
                return;
            }

            System.out.println("\n=== Информация о ссылке ===");

            printLinkDetails(link);

            System.out.println();
            System.out.println("1. Изменить лимит");
            System.out.println("2. Изменить исходный URL");
            System.out.println("3. Удалить ссылку");
            System.out.println("0. Назад");

            try {
                int choice = readMenuChoice("Выберите действие: ", 0, 3);

                switch (choice) {
                    case 0 -> {
                        return;
                    }
                    case 1 -> changeClickLimit(code);
                    case 2 -> changeOriginalUrl(code);
                    case 3 -> {
                        if (deleteLink(code)) {
                            return;
                        }
                    }
                    default -> throw new IllegalArgumentException("Неизвестное действие");
                }

            } catch (IllegalArgumentException | IllegalStateException e) {
                printError(e);
            } finally {
                refreshState();
            }
        }
    }

    private void changeClickLimit(String code) {
        int newLimit = readInt("Введите новый лимит: ");

        linkService.changeClickLimit(currentUserId, code, newLimit);

        System.out.println("Лимит успешно изменён.");
    }

    private void changeOriginalUrl(String code) {
        String newUrl = readLine("Введите новый URL: ");

        linkService.changeOriginalUrl(currentUserId, code, newUrl);

        System.out.println("Исходный URL успешно изменён.");
    }

    private boolean deleteLink(String code) {
        String answer = readLine("Удалить ссылку? (да/нет): ");

        if (answer.equalsIgnoreCase("нет")) {
            System.out.println("Удаление отменено.");
            return false;
        }

        if (!answer.equalsIgnoreCase("да")) {
            throw new IllegalArgumentException("Введите да или нет");
        }

        linkService.deleteLink(currentUserId, code);

        System.out.println("Ссылка успешно удалена.");

        return true;
    }

    private void printLinkDetails(ShortLink link) {
        System.out.println("Короткая ссылка: " + formatShortLink(link.getCode()));

        System.out.println("Исходный URL: " + link.getOriginalUrl());

        System.out.println("Создана: " + link.getCreatedAt());

        System.out.println("Действует до: " + link.getExpiresAt());

        System.out.println("Лимит переходов: " + link.getClickLimit());

        System.out.println("Совершено переходов: " + link.getClickCount());

        System.out.println("Осталось переходов: " + link.getRemainingClicks());

        System.out.println("Осталось времени: " + formatRemainingTime(link));
    }

    private String formatRemainingTime(ShortLink link) {
        Duration remaining = Duration.between(Instant.now(clock), link.getExpiresAt());

        long seconds = Math.max(0, remaining.getSeconds());

        long hours = seconds / 3600;
        long minutes = seconds % 3600 / 60;
        long remainingSeconds = seconds % 60;

        return String.format("%d ч %d мин %d сек", hours, minutes, remainingSeconds);
    }

    private String formatShortLink(String code) {
        return config.getLinkDomain() + code;
    }

    private void refreshState() {
        expirationService.removeExpiredLinks();
        showNotifications();
    }

    private void showNotifications() {
        if (currentUserId == null) {
            return;
        }

        List<Notification> notifications =
                notificationService.getPendingNotifications(currentUserId);

        if (notifications.isEmpty()) {
            return;
        }

        System.out.println("\n=== Уведомления ===");

        for (Notification notification : notifications) {
            String message =
                    switch (notification.getType()) {
                        case TTL_EXPIRED -> "Истёк срок действия ссылки";
                        case LIMIT_REACHED -> "Исчерпан лимит переходов";
                        case DELETED_BY_OWNER -> "Ссылка удалена владельцем";
                    };

            System.out.printf(
                    "%s: %s — %s%n",
                    notification.getCreatedAt(),
                    formatShortLink(notification.getLinkCode()),
                    message);
        }

        notificationService.markNotificationsDelivered(currentUserId);
    }

    private String readLine(String prompt) {
        try {
            return input.readLine(prompt);
        } finally {
            refreshState();
        }
    }

    private int readInt(String prompt) {
        try {
            return input.readInt(prompt);
        } finally {
            refreshState();
        }
    }

    private int readIntOrDefault(String prompt, int defaultValue) {

        try {
            return input.readIntOrDefault(prompt, defaultValue);
        } finally {
            refreshState();
        }
    }

    private int readMenuChoice(String prompt, int min, int max) {

        try {
            return input.readMenuChoice(prompt, min, max);
        } finally {
            refreshState();
        }
    }

    private void printError(Exception e) {
        System.out.println("Ошибка: " + e.getMessage());
    }

    private void printHelp() {
        System.out.println("\n=== Справка ===");

        System.out.println("Сервис создаёт короткие ссылки на HTTP и HTTPS URL.");

        System.out.println("UUID создаётся при первом сокращении ссылки.");

        System.out.println("Сохраните UUID для входа при следующих запусках.");

        System.out.println("Переход по ссылке доступен без авторизации.");

        System.out.println("Редактировать и удалять ссылки может только владелец.");

        System.out.println("Ссылка удаляется при истечении TTL или лимита.");

        System.out.println("Короткие ссылки работают только внутри приложения.");

        System.out.println("TTL новых ссылок: " + config.getLinkTtl().getSeconds() + " сек.");

        System.out.println("Лимит по умолчанию: " + config.getDefaultClickLimit());

        System.out.println("Данные сохраняются при штатном выходе.");
    }
}
