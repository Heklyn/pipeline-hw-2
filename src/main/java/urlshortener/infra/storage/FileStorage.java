package urlshortener.infra.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import urlshortener.core.model.Notification;
import urlshortener.core.model.NotificationType;
import urlshortener.core.model.ShortLink;
import urlshortener.core.model.User;
import urlshortener.core.storage.AppData;
import urlshortener.core.validation.UrlValidator;

public class FileStorage {

    private final Path dataDirectory;
    private final Path usersFile;
    private final Path linksFile;
    private final Path usedCodesFile;
    private final Path notificationsFile;

    public FileStorage(Path dataDirectory) {
        this.dataDirectory = dataDirectory;

        usersFile = dataDirectory.resolve("users.txt");
        linksFile = dataDirectory.resolve("links.txt");
        usedCodesFile = dataDirectory.resolve("used_codes.txt");
        notificationsFile = dataDirectory.resolve("notifications.txt");
    }

    public AppData load() throws IOException {
        initializeStorage();

        AppData data = new AppData();

        loadUsers(data);
        loadUsedCodes(data);
        loadLinks(data);
        loadNotifications(data);

        return data;
    }

    public void save(AppData data) throws IOException {
        Files.createDirectories(dataDirectory);

        saveUsers(data);
        saveUsedCodes(data);
        saveLinks(data);
        saveNotifications(data);
    }

    private void initializeStorage() throws IOException {
        Files.createDirectories(dataDirectory);

        List<Path> files = List.of(usersFile, linksFile, usedCodesFile, notificationsFile);

        int existingFiles = 0;

        for (Path file : files) {
            if (Files.exists(file)) {
                existingFiles++;
            }
        }

        if (existingFiles == 0) {
            for (Path file : files) {
                Files.createFile(file);
            }

            return;
        }

        for (Path file : files) {
            if (!Files.isRegularFile(file)) {
                throw new IOException("Отсутствует или повреждён файл: " + file);
            }
        }
    }

    private void loadUsers(AppData data) throws IOException {
        List<String> lines = readLines(usersFile);

        for (int i = 0; i < lines.size(); i++) {
            try {
                UUID id = parseUuid(lines.get(i));
                data.addUser(new User(id));
            } catch (RuntimeException e) {
                throw invalidRecord(usersFile, i + 1, e);
            }
        }
    }

    private void loadUsedCodes(AppData data) throws IOException {
        List<String> lines = readLines(usedCodesFile);

        for (int i = 0; i < lines.size(); i++) {
            try {
                String code = lines.get(i);

                validateCode(code);

                if (data.isCodeUsed(code)) {
                    throw new IllegalArgumentException("Повторяющийся код");
                }

                data.restoreUsedCode(code);

            } catch (RuntimeException e) {
                throw invalidRecord(usedCodesFile, i + 1, e);
            }
        }
    }

    private void loadLinks(AppData data) throws IOException {
        List<String> lines = readLines(linksFile);
        UrlValidator urlValidator = new UrlValidator();

        for (int i = 0; i < lines.size(); i++) {
            try {
                String[] fields = lines.get(i).split("\t", -1);

                if (fields.length != 7) {
                    throw new IllegalArgumentException("Ожидается семь полей");
                }

                String code = fields[0];
                String originalUrl = fields[1];
                UUID ownerId = parseUuid(fields[2]);
                Instant createdAt = Instant.parse(fields[3]);
                Instant expiresAt = Instant.parse(fields[4]);
                int clickLimit = Integer.parseInt(fields[5]);
                int clickCount = Integer.parseInt(fields[6]);

                validateCode(code);
                urlValidator.validate(originalUrl);

                if (!data.isCodeUsed(code)) {
                    throw new IllegalArgumentException("Код отсутствует в истории");
                }

                ShortLink link =
                        new ShortLink(
                                code,
                                originalUrl,
                                ownerId,
                                createdAt,
                                expiresAt,
                                clickLimit,
                                clickCount);

                if (link.isLimitReached()) {
                    throw new IllegalArgumentException("Ссылка с исчерпанным лимитом");
                }

                data.restoreLink(link);

            } catch (RuntimeException e) {
                throw invalidRecord(linksFile, i + 1, e);
            }
        }
    }

    private void loadNotifications(AppData data) throws IOException {
        List<String> lines = readLines(notificationsFile);

        for (int i = 0; i < lines.size(); i++) {
            try {
                String[] fields = lines.get(i).split("\t", -1);

                if (fields.length != 4) {
                    throw new IllegalArgumentException("Ожидается четыре поля");
                }

                UUID userId = parseUuid(fields[0]);
                String linkCode = fields[1];
                NotificationType type = NotificationType.valueOf(fields[2]);
                Instant createdAt = Instant.parse(fields[3]);

                validateCode(linkCode);

                if (!data.isCodeUsed(linkCode)) {
                    throw new IllegalArgumentException("Код отсутствует в истории");
                }

                if (data.findLink(linkCode) != null) {
                    throw new IllegalArgumentException("Ссылка из уведомления всё ещё активна");
                }

                Notification notification = new Notification(userId, linkCode, type, createdAt);

                data.addNotification(notification);

            } catch (RuntimeException e) {
                throw invalidRecord(notificationsFile, i + 1, e);
            }
        }
    }

    private void saveUsers(AppData data) throws IOException {
        List<String> lines = new ArrayList<>();

        for (User user : data.getAllUsers()) {
            lines.add(user.getId().toString());
        }

        Collections.sort(lines);

        writeLines(usersFile, lines);
    }

    private void saveUsedCodes(AppData data) throws IOException {
        List<String> lines = new ArrayList<>(data.getAllUsedCodes());

        Collections.sort(lines);

        writeLines(usedCodesFile, lines);
    }

    private void saveLinks(AppData data) throws IOException {
        List<String> lines = new ArrayList<>();

        for (ShortLink link : data.getAllLinks()) {
            String line =
                    String.join(
                            "\t",
                            link.getCode(),
                            link.getOriginalUrl(),
                            link.getOwnerId().toString(),
                            link.getCreatedAt().toString(),
                            link.getExpiresAt().toString(),
                            Integer.toString(link.getClickLimit()),
                            Integer.toString(link.getClickCount()));

            lines.add(line);
        }

        Collections.sort(lines);

        writeLines(linksFile, lines);
    }

    private void saveNotifications(AppData data) throws IOException {
        List<String> lines = new ArrayList<>();

        for (Notification notification : data.getAllNotifications()) {
            String line =
                    String.join(
                            "\t",
                            notification.getUserId().toString(),
                            notification.getLinkCode(),
                            notification.getType().name(),
                            notification.getCreatedAt().toString());

            lines.add(line);
        }

        writeLines(notificationsFile, lines);
    }

    private List<String> readLines(Path file) throws IOException {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IOException("Не удалось прочитать файл: " + file, e);
        }
    }

    private void writeLines(Path file, List<String> lines) throws IOException {

        try {
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IOException("Не удалось сохранить файл: " + file, e);
        }
    }

    private UUID parseUuid(String value) {
        UUID id = UUID.fromString(value);

        if (!id.toString().equalsIgnoreCase(value)) {
            throw new IllegalArgumentException("Некорректный формат UUID");
        }

        return id;
    }

    private void validateCode(String code) {
        if (!code.matches("[A-Za-z0-9]+")) {
            throw new IllegalArgumentException("Некорректный короткий код");
        }
    }

    private IOException invalidRecord(Path file, int lineNumber, Exception cause) {

        return new IOException(
                "Некорректная запись в файле "
                        + file
                        + ", строка "
                        + lineNumber
                        + ": "
                        + cause.getMessage(),
                cause);
    }
}
