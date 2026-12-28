package com.restocampus.console;

import com.restocampus.config.Application;
import com.restocampus.config.Settings;
import com.restocampus.support.TestDatabase;
import com.restocampus.support.TestFiles;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Scanner;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RESTO_TEST_DB_URL", matches = ".+")
@ResourceLock(Resources.SYSTEM_OUT)
class MainConsoleTest extends TestFiles {
    private final String password = UUID.randomUUID().toString();

    private String run(Application app, String... answers) {
        PrintStream original = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream console = new PrintStream(output, true, UTF_8);
             Scanner scanner = new Scanner(String.join("\n", answers) + "\n")) {
            System.setOut(console);
            ConsoleUtils input = new ConsoleUtils(scanner, app.clock);
            new MainConsole(app.auth, app.catalog, app.orders, app.reports, input).run();
        } finally {
            System.setOut(original);
        }
        String display = output.toString(UTF_8);
        assertFalse(display.contains(password));
        assertTrue(display.contains("Au revoir !"));
        return display;
    }

    @Test
    void managerPublishesAMenuAndStudentCancelsTheReservation() throws Exception {
        try (TestDatabase db = new TestDatabase();
             Application app = new Application(new Settings("127.0.0.1", 0, "http://localhost:8081",
                     ZoneId.systemDefault(), data, db.db), "admin@u.edu", password)) {
            String catalog = run(app, "1", "admin@u.edu", password,
                    "2", "2", "1", "Desserts",
                    "2", "1", "1", "Le Comptoir", "Bâtiment B",
                    "5", "3", "Fraises", "g", "900", "100",
                    "5", "5", "6", "+100", "",
                    "3", "5", "4", "Bol de fraises", "12,50", "o",
                    "3", "4", "4", "6", "100", "n", "Rincer et servir.", "o",
                    "3", "3", "4",
                    "4", "2", "2", "", "4", "n",
                    "4", "1", "", "0", "0");
            assertTrue(catalog.contains("Rincer et servir."));
            assertTrue(catalog.contains("Menu #2  Le Comptoir"));

            String result = run(app, "2", "Inès", "ines@u.edu", password,
                    "1", "ines@u.edu", password, "3", "2", "4", "1", "n", "", "o",
                    "6", "1", "o", "0", "1", "admin@u.edu", password, "10", "6", "");
            assertTrue(result.contains("ANNULEE"));
            LocalDate day = LocalDate.now(app.clock);
            String snapshot = Files.readString(data.resolve("exports/snapshot-" + day + ".json"));
            assertTrue(snapshot.contains("Bol de fraises"));
            assertTrue(snapshot.contains("ANNULEE"));
            assertFalse(snapshot.contains("ines@u.edu"));
        }
    }

    @Test
    void managerSetsUpStaffAndStudentCollectsMeal() throws Exception {
        try (TestDatabase db = new TestDatabase();
             Application app = new Application(new Settings("127.0.0.1", 0, "http://localhost:8081",
                     ZoneId.systemDefault(), data, db.db), "admin@u.edu", password)) {
            // Dans le schéma vide, les comptes créés après le manager sont le chef et le cuisinier.
            String setup = run(app, "1", "admin@u.edu", password,
                    "1", "2", "3", "Chef", "chef@u.edu", password,
                    "1", "2", "4", "o", "Lou", "lou@u.edu", password,
                    "5", "2", "0", "0");
            assertTrue(setup.contains("distribution autorisée"));
            assertTrue(setup.contains("STOCK BAS"));

            String student = run(app, "2", "Ada", "ada@u.edu", password, "1", "ada@u.edu", password,
                    "3", "1", "1", "1", "n", "CAMPUS10", "o",
                    "7", "1", "1", "8", "1", "9", "1", "0", "0");
            assertTrue(student.contains("EN_ATTENTE_PAIEMENT"));
            assertTrue(student.contains("ACCEPTE"));
            assertTrue(student.contains("Total payé"));
            Matcher ticket = Pattern.compile("retrait : ([A-Za-z0-9_-]{32})").matcher(student);
            assertTrue(ticket.find());
            String code = ticket.group(1);

            String kitchen = run(app, "1", "chef@u.edu", password, "3", "1", "3", "7", "0",
                    "1", "lou@u.edu", password, "3", "1", "4", "1", "0",
                    "1", "chef@u.edu", password, "4", "1", "0", "0");
            assertTrue(kitchen.contains("EN_PREPARATION"));
            assertTrue(kitchen.contains("Préparation validée par le chef."));

            String collection = run(app, "1", "lou@u.edu", password, "10", code, "10", code, "0",
                    "1", "ada@u.edu", password, "5", "1", "0",
                    "1", "admin@u.edu", password, "10", "1", "", "0", "0");
            assertTrue(collection.contains("Commande #1 retirée."));
            assertTrue(collection.contains("Ticket invalide"));
            assertTrue(collection.contains("RETIREE"));
            assertTrue(collection.contains("Paiements acceptés : 1"));
        }
    }
}
