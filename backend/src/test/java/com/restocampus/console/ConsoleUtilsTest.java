package com.restocampus.console;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.NoSuchElementException;
import java.util.Scanner;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleUtilsTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-28T23:30:00Z"), ZoneId.of("Africa/Casablanca"));

    @Test
    void invalidEntriesAreRetriedWithoutSkippingTheNextAnswer() {
        String answers = "?\n4\n2\n-1\n9000000000\n\n1e3\n-12,50\n?\noui\nnon\n";
        ConsoleUtils input = new ConsoleUtils(new Scanner(answers), clock);
        assertEquals(2, input.menu("Test", "Quitter", "Connexion", "Inscription"));
        assertEquals(9000000000L, input.id("N°"));
        assertNull(input.optionalId("N°"));
        assertEquals(new BigDecimal("-12.50"), input.decimal("Quantité"));
        assertTrue(input.confirm("Continuer ?"));
        assertFalse(input.confirm("Continuer ?"));
        assertFalse(input.finished());
        assertThrows(NoSuchElementException.class, () -> input.text("Fin"));
        assertTrue(input.finished());
    }

    @Test
    void datesUseCampusTimeAndPasswordsKeepTheirSpaces() {
        String answers = "2026-02-30\n2026-02-28\n\n  Nom  \n   \n  exemple avec espaces  \n";
        ConsoleUtils input = new ConsoleUtils(new Scanner(answers), clock);
        assertEquals(LocalDate.of(2026, 2, 28), input.date());
        assertEquals(LocalDate.of(2026, 12, 29), input.date());
        assertEquals("Nom", input.text("Nom"));
        assertNull(input.optionalText("E-mail"));
        assertEquals("  exemple avec espaces  ", input.password());
    }
}
