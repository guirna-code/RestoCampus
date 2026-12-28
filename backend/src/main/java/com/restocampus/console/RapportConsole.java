package com.restocampus.console;

import com.restocampus.controllers.ReportController;
import com.restocampus.exceptions.FileImportException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

final class RapportConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final ReportController controller;

    RapportConsole(ConsoleUtils input, AuthConsole auth, ReportController controller) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
    }

    void menu() throws FileImportException {
        switch (input.menu("Rapports et fichiers", "Retour", "Rapport journalier", "Ventes récentes",
                "Exporter les commandes (CSV)", "Exporter et archiver les statistiques (CSV)",
                "Exporter les stocks bas (CSV)", "Exporter une synthèse (JSON)",
                "Importer produits.csv", "Importer ingredients.csv")) {
            case 1 -> daily();
            case 2 -> recent();
            case 3 -> {
                LocalDate day = input.date();
                controller.orders(auth.actor(), day);
                System.out.println("Export créé dans exports/commandes-" + day + ".csv");
            }
            case 4 -> {
                LocalDate day = input.date();
                controller.stats(auth.actor(), day);
                System.out.println("Export créé dans reports/statistiques-" + day + ".csv");
            }
            case 5 -> {
                controller.lowStock(auth.actor());
                System.out.println("Export des stocks créé dans reports/.");
            }
            case 6 -> {
                LocalDate day = input.date();
                controller.snapshot(auth.actor(), day);
                System.out.println("Export créé dans exports/snapshot-" + day + ".json");
            }
            case 7 -> importFile("produits");
            case 8 -> importFile("ingredients");
        }
    }

    private void importFile(String kind) throws FileImportException {
        if (input.confirm("Importer le fichier imports/" + kind + ".csv ?")) {
            int count = controller.importSample(auth.actor(), kind);
            System.out.println("Lignes importées : " + count);
        }
    }

    private void daily() {
        LocalDate day = input.date();
        var report = controller.report(auth.actor(), day);
        System.out.println("Rapport du " + report.jour());
        totals(report.nombre(), report.total(), report.moyenne());
        table("Recettes par mode (MAD)", report.parMode());
        table("Meilleures ventes (quantités)", report.meilleuresVentes());
        table("Commandes par statut", report.parStatut());
    }

    private void recent() {
        var report = controller.recent(auth.actor());
        totals(report.nombre(), report.total(), report.moyenne());
        table("Recettes par jour (MAD)", report.parJour());
        table("Recettes par mode (MAD)", report.parMode());
        table("Meilleures ventes (quantités)", report.meilleuresVentes());
        table("Commandes par statut", report.parStatut());
    }

    private void totals(long count, BigDecimal total, BigDecimal average) {
        System.out.printf("Paiements acceptés : %d   Total : %s MAD   Moyenne : %s MAD%n", count, total, average);
    }

    private <K, V> void table(String title, Map<K, V> rows) {
        if (rows.isEmpty()) return;
        System.out.println(title);
        rows.forEach((name, value) -> System.out.printf("  %-28s %s%n", name, value));
    }

}
