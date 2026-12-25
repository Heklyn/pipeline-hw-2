package urlshortener.infra.generator;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SecureCodeGeneratorTest {

    @Test
    void generatesCodesWithConfiguredLength() {
        SecureCodeGenerator generator =
                new SecureCodeGenerator(6, "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789");

        for (int i = 0; i < 100; i++) {
            assertEquals(6, generator.generate().length());
        }
    }

    @Test
    void generatesCodesUsingOnlyConfiguredCharacters() {
        SecureCodeGenerator generator = new SecureCodeGenerator(8, "ABC123");

        for (int i = 0; i < 100; i++) {
            String code = generator.generate();

            assertEquals(8, code.length());
            assertTrue(code.matches("[ABC123]{8}"));
        }
    }
}
