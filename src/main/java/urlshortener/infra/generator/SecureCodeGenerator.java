package urlshortener.infra.generator;

import java.security.SecureRandom;
import java.util.Objects;
import urlshortener.core.port.CodeGenerator;

public class SecureCodeGenerator implements CodeGenerator {

    private final SecureRandom random;
    private final int codeLength;
    private final String characters;

    public SecureCodeGenerator(int codeLength, String characters) {
        if (codeLength <= 0) {
            throw new IllegalArgumentException("Code length must be positive");
        }

        this.characters = Objects.requireNonNull(characters);

        if (characters.isEmpty()) {
            throw new IllegalArgumentException("Code characters must not be empty");
        }

        this.codeLength = codeLength;
        this.random = new SecureRandom();
    }

    @Override
    public String generate() {
        StringBuilder code = new StringBuilder();

        for (int i = 0; i < codeLength; i++) {
            int index = random.nextInt(characters.length());
            code.append(characters.charAt(index));
        }

        return code.toString();
    }
}
