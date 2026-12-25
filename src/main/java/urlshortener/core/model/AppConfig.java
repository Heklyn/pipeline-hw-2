package urlshortener.core.model;

import java.time.Duration;
import java.util.Objects;

public class AppConfig {

    private final Duration linkTtl;
    private final int defaultClickLimit;
    private final int codeLength;
    private final String linkDomain;
    private final String codeCharacters;

    public AppConfig(
            Duration linkTtl,
            int defaultClickLimit,
            int codeLength,
            String linkDomain,
            String codeCharacters) {

        this.linkTtl = Objects.requireNonNull(linkTtl);
        this.linkDomain = Objects.requireNonNull(linkDomain);
        this.codeCharacters = Objects.requireNonNull(codeCharacters);

        if (linkTtl.isZero() || linkTtl.isNegative()) {
            throw new IllegalArgumentException("TTL must be positive");
        }

        if (defaultClickLimit <= 0) {
            throw new IllegalArgumentException("Default click limit must be positive");
        }

        if (codeLength <= 0) {
            throw new IllegalArgumentException("Code length must be positive");
        }

        if (linkDomain.isBlank()) {
            throw new IllegalArgumentException("Link domain must not be blank");
        }

        if (!codeCharacters.matches("[A-Za-z0-9]+")) {
            throw new IllegalArgumentException(
                    "Code characters must contain only letters and digits");
        }

        this.defaultClickLimit = defaultClickLimit;
        this.codeLength = codeLength;
    }

    public Duration getLinkTtl() {
        return linkTtl;
    }

    public int getDefaultClickLimit() {
        return defaultClickLimit;
    }

    public int getCodeLength() {
        return codeLength;
    }

    public String getLinkDomain() {
        return linkDomain;
    }

    public String getCodeCharacters() {
        return codeCharacters;
    }
}
