package urlshortener.ui;

import java.util.Scanner;

public class ConsoleInput {

    private final Scanner scanner;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
    }

    public String readLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    public int readInt(String prompt) {
        return parseInt(readLine(prompt));
    }

    public int readIntOrDefault(String prompt, int defaultValue) {
        String value = readLine(prompt);

        if (value.isEmpty()) {
            return defaultValue;
        }

        return parseInt(value);
    }

    public int readMenuChoice(String prompt, int min, int max) {
        int choice = readInt(prompt);

        if (choice < min || choice > max) {
            throw new IllegalArgumentException("Выберите один из предложенных пунктов");
        }

        return choice;
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Необходимо ввести целое число");
        }
    }
}
