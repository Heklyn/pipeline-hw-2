package urlshortener.core.validation;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UrlValidatorTest {

    private UrlValidator validator;

    @BeforeEach
    void setUp() {
        validator = new UrlValidator();
    }

    @Test
    void acceptsHttpUrl() {
        assertDoesNotThrow(() -> validator.validate("http://example.com"));
    }

    @Test
    void acceptsHttpsUrl() {
        assertDoesNotThrow(() -> validator.validate("https://example.com"));
    }

    @Test
    void acceptsUrlWithPathQueryAndFragment() {
        assertDoesNotThrow(
                () -> validator.validate("https://example.com/articles/java?id=5#section"));
    }

    @Test
    void rejectsEmptyBlankAndNullUrls() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate(""));

        assertThrows(IllegalArgumentException.class, () -> validator.validate("   "));

        assertThrows(IllegalArgumentException.class, () -> validator.validate(null));
    }

    @Test
    void rejectsUnsupportedProtocol() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate("ftp://example.com"));

        assertThrows(
                IllegalArgumentException.class, () -> validator.validate("file:///example.txt"));
    }

    @Test
    void rejectsUrlWithoutProtocolOrHost() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate("example.com"));

        assertThrows(IllegalArgumentException.class, () -> validator.validate("https:///example"));
    }

    @Test
    void rejectsMalformedUrl() {
        assertThrows(
                IllegalArgumentException.class, () -> validator.validate("https://example .com"));

        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate("https://example.com/%ZZ"));
    }
}
