package urlshortener;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Scanner;
import urlshortener.core.model.AppConfig;
import urlshortener.core.port.BrowserOpener;
import urlshortener.core.port.CodeGenerator;
import urlshortener.core.service.LinkExpirationService;
import urlshortener.core.service.LinkService;
import urlshortener.core.service.NotificationService;
import urlshortener.core.service.UserService;
import urlshortener.core.storage.AppData;
import urlshortener.core.validation.UrlValidator;
import urlshortener.infra.browser.DesktopBrowserOpener;
import urlshortener.infra.config.ConfigLoader;
import urlshortener.infra.generator.SecureCodeGenerator;
import urlshortener.infra.storage.FileStorage;
import urlshortener.ui.ConsoleInput;
import urlshortener.ui.ConsoleUI;

public class Main {

    public static void main(String[] args) {
        ConfigLoader configLoader = new ConfigLoader();
        FileStorage fileStorage = new FileStorage(Path.of("data"));

        AppConfig config;
        AppData data;

        try {
            config = configLoader.load(Path.of("config.properties"));
            data = fileStorage.load();
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Ошибка запуска: " + e.getMessage());
            return;
        }

        Clock clock = Clock.systemUTC();

        CodeGenerator codeGenerator =
                new SecureCodeGenerator(config.getCodeLength(), config.getCodeCharacters());

        BrowserOpener browserOpener = new DesktopBrowserOpener();
        UrlValidator urlValidator = new UrlValidator();

        UserService userService = new UserService(data);

        NotificationService notificationService = new NotificationService(data, clock);

        LinkExpirationService expirationService =
                new LinkExpirationService(data, notificationService, clock);

        LinkService linkService =
                new LinkService(
                        data, config, codeGenerator, notificationService, clock, urlValidator);

        try (Scanner scanner = new Scanner(System.in)) {
            ConsoleInput input = new ConsoleInput(scanner);

            ConsoleUI consoleUI =
                    new ConsoleUI(
                            input,
                            config,
                            userService,
                            linkService,
                            notificationService,
                            expirationService,
                            browserOpener,
                            clock);

            expirationService.removeExpiredLinks();

            consoleUI.run();

            expirationService.removeExpiredLinks();

            saveData(fileStorage, data, scanner);
        }
    }

    private static void saveData(FileStorage fileStorage, AppData data, Scanner scanner) {

        while (true) {
            try {
                fileStorage.save(data);

                System.out.println("Данные успешно сохранены.");
                System.out.println("До свидания!");

                return;

            } catch (IOException e) {
                System.err.println("Ошибка сохранения: " + e.getMessage());
            }

            while (true) {
                System.out.println();
                System.out.println("1. Повторить сохранение");
                System.out.println("0. Выйти без сохранения");
                System.out.print("Выберите действие: ");

                if (!scanner.hasNextLine()) {
                    System.err.println("Ввод завершён. Сохранить данные не удалось.");
                    return;
                }

                String choice = scanner.nextLine().trim();

                if (choice.equals("1")) {
                    break;
                }

                if (choice.equals("0")) {
                    System.out.print("Выйти без сохранения? (да/нет): ");

                    if (!scanner.hasNextLine()) {
                        System.err.println("Ввод завершён. Сохранить данные не удалось.");
                        return;
                    }

                    String answer = scanner.nextLine().trim();

                    if (answer.equalsIgnoreCase("да")) {
                        System.out.println("Программа завершена без сохранения данных.");
                        return;
                    }

                    if (answer.equalsIgnoreCase("нет")) {
                        continue;
                    }

                    System.out.println("Введите да или нет.");
                } else {
                    System.out.println("Некорректный выбор.");
                }
            }
        }
    }
}
