package com.restocampus.services;

import com.restocampus.utils.Csv;
import com.restocampus.utils.DataFiles;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.*;
import com.restocampus.exceptions.*;
import com.restocampus.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.restocampus.support.TestFiles;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class FileServiceTest extends TestFiles {
    private static final String HEADER = "nom,prix,categorieId\n";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    // These operations must never reach persistence, including validation failures.
    private FileService files() { return new FileService(null, data, Clock.systemUTC(), new Gson()); }

    @Test void quotedFieldsAndEscapedQuotes() throws Exception {
        assertEquals(List.of("Riz, légumes", "Jus \"bio\"", ""),
                Csv.parse("\"Riz, légumes\",\"Jus \"\"bio\"\"\",", 1));
        for (String row : List.of("\"sans fin", "a\"b", "\"a\"zzz", "a".repeat(1025)))
            assertThrows(FileImportException.class, () -> Csv.parse(row, 2));
    }

    @Test void validateWholeUploadBeforeDatabaseAccess() {
        for (String csv : List.of("", HEADER, "nom,prix\nPomme,1", HEADER + "Pomme,2.123,1",
                HEADER + "Pomme,2,1\npomme,3,1", HEADER + "Pomme,2,1\nPoire,3,0",
                HEADER + "Pomme,-1,1", HEADER + "Pomme,1e99,1", HEADER + "Pomme,2,1\n".repeat(1001)))
            assertThrows(FileImportException.class, () -> files().importCsv("produits", csv.getBytes(UTF_8)));
        assertThrows(FileImportException.class, () -> files().importCsv("ingredients",
                "nom,unite,quantite,seuil\nThé,g,-1,10".getBytes(UTF_8)));
        assertThrows(FileImportException.class, () -> files().importCsv("produits", new byte[]{(byte) 0xff}));
        assertThrows(FileImportException.class, () -> files().importCsv("ingredients", new byte[FileService.MAX_BYTES + 1]));
        assertThrows(FileImportException.class, () -> files().importSample("ingredients"));
        assertThrows(FileImportException.class, () -> files().importSample("../config"));
    }

    @Test void csvReportsEscapeFormulasAndPublishOnlyCompleteFiles() throws Exception {
        var daily = new Daily(DAY.toString(), BigDecimal.TEN, BigDecimal.TEN, 1L,
                Map.of("TPE", BigDecimal.TEN), Map.of("=A1", 1L, "Café, thé", 2L), Map.of("PRETE", 1L));
        byte[] bytes = files().stats(daily);
        String result = new String(bytes, UTF_8);
        assertTrue(result.contains("ventes,'=A1,1\r\n"));
        assertTrue(result.contains("ventes,\"Café, thé\",2\r\n"));
        assertTrue(result.contains("mode,TPE,10"));
        Path report = data.resolve("reports/statistiques-" + DAY + ".csv");
        assertArrayEquals(bytes, Files.readAllBytes(report));
        var storage = new DataFiles(data);
        assertThrows(UncheckedIOException.class, () ->
                storage.publish("reports", report.getFileName().toString(), daily, (d, out) -> {
                    out.write("partial");
                    throw new IOException("Interrupted");
                }));
        assertArrayEquals(bytes, Files.readAllBytes(report));
        assertThrows(UncheckedIOException.class, () ->
                storage.publish("reports", "../outside.csv", daily, (d, out) -> out.write(d.jour())));
        assertFalse(Files.exists(data.resolve("outside.csv")));
    }

    @Test void receiptRequiresMatchingSuccessfulPaymentAndShowsDiscount() {
        var order = new Order(12, 5, 1, null, StatutCommande.PAYEE, "", "", 0, false,
                new BigDecimal("9.50"), List.of(new Item(4, "Thé", new BigDecimal("5.00"), 2)));
        var paid = new Payment(1, 12, order.total(), ModePaiement.APPLICATION, StatutPaiement.ACCEPTE,
                DAY.toString(), "SIM-12");
        var receipt = new String(files().receipt(order, paid), UTF_8);
        assertTrue(receipt.contains("2 × Thé : 10.00"));
        assertTrue(receipt.contains("Remise : 0.50"));
        assertTrue(receipt.contains("9.50 MAD"));
        assertThrows(ValidationException.class, () -> files().receipt(order,
                new Payment(1, 13, order.total(), paid.mode(), paid.statut(), paid.date(), "SIM-13")));
        assertThrows(ValidationException.class, () -> files().receipt(order,
                new Payment(1, 12, order.total(), paid.mode(), StatutPaiement.REFUSE, paid.date(), "SIM-12")));
    }

    @Test void controlledSerializationAndLocalLog() throws Exception {
        var summary = new LocalSummary(DAY.toString(), 8);
        var copy = summary.roundTrip();
        assertNotSame(summary, copy);
        assertEquals(summary, copy);
        var log = FileService.logger(data);
        try { log.info("Commande prête"); }
        finally { for (var handler : log.getHandlers()) handler.close(); }
        assertTrue(Files.readString(data.resolve("logs/restocampus-0.log")).contains("Commande prête"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named="RESTO_TEST_DB_URL", matches=".+")
    void transactionalImportAndPublicSnapshot() throws Exception {
        try (var db = new TestDatabase()) {
            var files = new FileService(db.tx, data, Clock.systemUTC(), new Gson());
            var sample = Files.createDirectories(data.resolve("imports")).resolve("produits.csv");
            Files.writeString(sample, "\uFEFF" + HEADER + "\"Thé, vert\",3.50,1\n");
            assertEquals(1, files.importSample("produits"));
            for (String invalid : List.of("Thé,3,1\nLait,3,999", "Thé,3,1\n\"THÉ, VERT\",3,1"))
                assertThrows(FileImportException.class, () -> files.importCsv("produits", (HEADER + invalid).getBytes(UTF_8)));
            assertEquals(1, files.importCsv("produits", (HEADER + "Thé,3,1").getBytes(UTF_8)));
            assertEquals(1, files.importCsv("ingredients",
                    "nom,unite,quantite,seuil\nMenthe,g,1,2".getBytes(UTF_8)));
            assertTrue(new String(files.lowStock(), UTF_8).contains("Menthe,g,1.000,2.000"));
            assertEquals("commandeId,restaurantId,date,statut,total\r\n", new String(files.orders(DAY), UTF_8));
            var json = new String(files.snapshot(DAY), UTF_8);
            var snapshot = JsonParser.parseString(json).getAsJsonObject();
            assertEquals(5, snapshot.getAsJsonArray("produits").size());
            assertTrue(snapshot.getAsJsonArray("commandes").isEmpty());
            assertFalse(json.contains("email"));
            assertFalse(json.contains("password"));
        }
    }
}
