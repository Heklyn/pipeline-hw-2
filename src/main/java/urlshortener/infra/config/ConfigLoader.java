package urlshortener.infra.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import urlshortener.core.model.AppConfig;

public class ConfigLoader {

    public AppConfig load(Path path) throws IOException {
        Properties properties = new Properties();

        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new IOException("Не удалось прочитать конфигурацию: " + path, e);
        }

        try {
            long ttlSeconds = Long.parseLong(getRequiredProperty(properties, "link.ttl.seconds"));

            int defaultClickLimit =
                    Integer.parseInt(getRequiredProperty(properties, "link.default.limit"));

            int codeLength = Integer.parseInt(getRequiredProperty(properties, "link.code.length"));

            String linkDomain = getRequiredProperty(properties, "link.domain");

            String codeCharacters = getRequiredProperty(properties, "link.code.characters");

            return new AppConfig(
                    Duration.ofSeconds(ttlSeconds),
                    defaultClickLimit,
                    codeLength,
                    linkDomain,
                    codeCharacters);

        } catch (IllegalArgumentException e) {
            throw new IOException("Некорректная конфигурация: " + e.getMessage(), e);
        }
    }

    private String getRequiredProperty(Properties properties, String key) {

        String value = properties.getProperty(key);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Отсутствует параметр " + key);
        }

        return value.trim();
    }
}
