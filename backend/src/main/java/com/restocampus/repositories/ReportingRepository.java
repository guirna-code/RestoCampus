package com.restocampus.repositories;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Views.Daily;
import com.restocampus.enums.ModePaiement;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Les ventes sont comptées à la date du paiement et les commandes à leur création.
public final class ReportingRepository {
    private static final String REVENUE = """
            SELECT mode, COALESCE(SUM(montant), 0.00), COALESCE(ROUND(AVG(montant), 2), 0.00), COUNT(*)
            FROM paiement
            WHERE statut = 'ACCEPTE' AND paid_at >= ? AND paid_at < ?
            GROUP BY GROUPING SETS ((mode), ())
            ORDER BY mode
            """;
    private static final String BEST_SELLERS = """
            SELECT p.nom, SUM(l.quantite) AS quantite
            FROM paiement AS a
            JOIN ligne_commande AS l ON l.commande_id = a.commande_id
            JOIN produit AS p ON p.id = l.produit_id
            WHERE a.statut = 'ACCEPTE' AND a.paid_at >= ? AND a.paid_at < ?
            GROUP BY p.id, p.nom
            ORDER BY quantite DESC, p.nom
            LIMIT 10
            """;
    private static final String ORDER_COUNTS = """
            SELECT statut, COUNT(*) FROM commande WHERE created_at >= ? AND created_at < ?
            GROUP BY statut ORDER BY statut
            """;
    private static final String UPSERT = """
            INSERT INTO rapport (jour, mode, montant) VALUES (?, ?, ?)
            ON CONFLICT (jour, mode) DO UPDATE SET montant = EXCLUDED.montant
            """;

    private final Transactions transactions;

    public ReportingRepository(Transactions transactions) {
        this.transactions = transactions;
    }

    public Daily daily(LocalDate day, ZoneId zone) {
        var start = day.atStartOfDay(zone).toOffsetDateTime();
        var end = day.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        return transactions.run(connection -> {
            // Les trois lectures portent sur le même état de la base.
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            Map<String, BigDecimal> byMode = new LinkedHashMap<>();
            BigDecimal total = BigDecimal.ZERO;
            BigDecimal average = BigDecimal.ZERO;
            long count = 0;
            try (PreparedStatement query = connection.prepareStatement(REVENUE)) {
                query.setObject(1, start);
                query.setObject(2, end);
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        // Le groupe sans mode contient le total du jour.
                        String mode = rows.getString(1);
                        if (mode == null) {
                            total = rows.getBigDecimal(2);
                            average = rows.getBigDecimal(3);
                            count = rows.getLong(4);
                        } else {
                            byMode.put(mode, rows.getBigDecimal(2));
                        }
                    }
                }
            }
            return new Daily(day.toString(), total, average, count, Collections.unmodifiableMap(byMode),
                    counts(connection, BEST_SELLERS, start, end), counts(connection, ORDER_COUNTS, start, end));
        });
    }

    private static Map<String, Long> counts(Connection connection, String sql, OffsetDateTime start,
                                             OffsetDateTime end) throws SQLException {
        Map<String, Long> result = new LinkedHashMap<>();
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setObject(1, start);
            query.setObject(2, end);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) result.put(rows.getString(1), rows.getLong(2));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public void archive(Daily daily) {
        LocalDate day = LocalDate.parse(daily.jour());
        transactions.run(connection -> {
            try (PreparedStatement insert = connection.prepareStatement(UPSERT)) {
                for (ModePaiement mode : ModePaiement.values()) {
                    insert.setObject(1, day);
                    insert.setString(2, mode.name());
                    insert.setBigDecimal(3, daily.parMode().getOrDefault(mode.name(), BigDecimal.ZERO));
                    insert.addBatch();
                }
                insert.executeBatch();
            }
            return null;
        });
    }

    // Les 30 derniers jours archivés, du plus récent au plus ancien.
    public Map<String, BigDecimal> recentRevenue() {
        String sql = "SELECT jour, SUM(montant) FROM rapport GROUP BY jour ORDER BY jour DESC LIMIT 30";
        return transactions.run(connection -> {
            Map<String, BigDecimal> result = new LinkedHashMap<>();
            try (PreparedStatement query = connection.prepareStatement(sql);
                 ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    result.put(rows.getObject(1, LocalDate.class).toString(), rows.getBigDecimal(2));
                }
            }
            return result;
        });
    }
}
