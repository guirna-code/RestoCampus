package com.restocampus.console;

import java.io.Console;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.NoSuchElementException;
import java.util.Scanner;

final class ConsoleUtils {
    private final Scanner scanner;
    private final Clock clock;
    private final Console terminal;
    private boolean finished;

    ConsoleUtils(Clock clock) {
        this.clock = clock;
        terminal = System.console();
        scanner = new Scanner(System.in, terminal == null ? StandardCharsets.UTF_8 : terminal.charset());
    }

    ConsoleUtils(Scanner scanner, Clock clock) {
        this.scanner = scanner;
        this.clock = clock;
        terminal = null;
    }

    boolean finished() {
        return finished;
    }

    private String readLine(String label) {
        System.out.print(label + " > ");
        System.out.flush();
        if (!scanner.hasNextLine()) {
            finished = true;
            throw new NoSuchElementException();
        }
        return scanner.nextLine();
    }

    String password() {
        // Dans un vrai terminal, masquer le mot de passe pendant la saisie.
        if (terminal == null) return readLine("Mot de passe");
        char[] password = terminal.readPassword("Mot de passe > ");
        if (password == null) {
            finished = true;
            throw new NoSuchElementException();
        }
        String value = new String(password);
        Arrays.fill(password, '\0');
        return value;
    }

    String text(String label) {
        return readLine(label).strip();
    }

    String optionalText(String label) {
        String value = text(label + " (Entrée pour conserver)");
        return value.isEmpty() ? null : value;
    }

    int menu(String title, String back, String... options) {
        System.out.println("\n--- " + title + " ---");
        for (int i = 0; i < options.length; i++) {
            System.out.println((i + 1) + ". " + options[i]);
        }
        System.out.println("0. " + back);
        return number("Votre choix", 0, options.length);
    }

    int number(String label, int min, int max) {
        while (true) {
            try {
                int value = Integer.parseInt(text(label));
                if (value >= min && value <= max) return value;
            } catch (NumberFormatException ignored) {
                // Redemander la valeur sans interrompre le formulaire.
            }
            System.out.printf("Saisissez un entier entre %d et %d.%n", min, max);
        }
    }

    long id(String label) {
        return readId(label, false);
    }

    Long optionalId(String label) {
        return readId(label + " (facultatif)", true);
    }

    private Long readId(String label, boolean optional) {
        while (true) {
            String input = text(label);
            if (optional && input.isEmpty()) return null;
            try {
                long id = Long.parseLong(input);
                if (id > 0) return id;
            } catch (NumberFormatException ignored) {
                // Un identifiant trop long ou non numérique reste invalide.
            }
            System.out.println("Saisissez un identifiant positif.");
        }
    }

    BigDecimal decimal(String label) {
        while (true) {
            String input = text(label).replace(',', '.');
            if (input.matches("[+-]?[0-9]+(\\.[0-9]+)?")) return new BigDecimal(input);
            System.out.println("Saisissez un nombre, par exemple 12,50.");
        }
    }

    boolean confirm(String label) {
        while (true) {
            String value = text(label + " (o/n)");
            if (value.equalsIgnoreCase("o") || value.equalsIgnoreCase("oui")) return true;
            if (value.equalsIgnoreCase("n") || value.equalsIgnoreCase("non")) return false;
            System.out.println("Répondez par o ou n.");
        }
    }

    LocalDate today() {
        return LocalDate.now(clock);
    }

    LocalDate date() {
        while (true) {
            String value = text("Date (AAAA-MM-JJ, Entrée pour aujourd'hui)");
            if (value.isEmpty()) return today();
            try {
                LocalDate day = LocalDate.parse(value);
                if (day.getYear() >= 1 && day.getYear() <= 9999) return day;
            } catch (DateTimeParseException invalid) {
                // Une date incomplète ou impossible sera redemandée.
            }
            System.out.println("Date invalide.");
        }
    }
}
