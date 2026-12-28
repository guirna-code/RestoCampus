package com.restocampus.repositories;

import com.restocampus.enums.ModePaiement;
import com.restocampus.enums.StatutPaiement;
import com.restocampus.enums.StatutTicket;
import com.restocampus.models.Commande;
import com.restocampus.models.Paiement;
import com.restocampus.models.Ticket;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PaiementRepository {
    private static final String SELECT_PAYMENT = """
            SELECT c.*, p.id AS paiement_id, p.version AS paiement_version, p.statut AS paiement_statut,
                   p.montant, p.mode, p.paid_at, p.reference
            FROM paiement p JOIN commande c ON c.id = p.commande_id
            """;

    private final Connection connection;

    public PaiementRepository(Connection connection) {
        this.connection = connection;
    }

    public void save(Paiement payment) throws SQLException {
        String sql = """
                INSERT INTO paiement (commande_id, montant, mode, statut, paid_at, reference)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, payment.getCommande().getId());
            statement.setBigDecimal(2, payment.getMontant());
            statement.setString(3, payment.getMode().name());
            statement.setString(4, payment.getStatut().name());
            statement.setTimestamp(5, Timestamp.from(payment.getDate()));
            statement.setString(6, payment.getReference());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                payment.setId(result.getLong("id"));
            }
        }
    }

    public Optional<Paiement> payment(long orderId) throws SQLException {
        String sql = SELECT_PAYMENT + " WHERE p.commande_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                return Optional.of(readPayment(result));
            }
        }
    }

    public List<Paiement> recent() throws SQLException {
        String sql = SELECT_PAYMENT + " ORDER BY p.id DESC LIMIT 200";
        List<Paiement> payments = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                payments.add(readPayment(result));
            }
        }
        // Les statistiques de vente utilisent les lignes de ces commandes.
        List<Commande> orders = payments.stream().map(Paiement::getCommande).toList();
        new CommandeRepository(connection).loadLines(orders);
        return payments;
    }

    private Paiement readPayment(ResultSet result) throws SQLException {
        Commande order = CommandeRepository.readOrder(result);
        Paiement payment = new Paiement(order, ModePaiement.valueOf(result.getString("mode")),
                result.getTimestamp("paid_at").toInstant(), result.getString("reference"),
                result.getBigDecimal("montant"), StatutPaiement.valueOf(result.getString("paiement_statut")));
        payment.setId(result.getLong("paiement_id"));
        payment.setVersion(result.getLong("paiement_version"));
        return payment;
    }

    public void saveTicket(Ticket ticket) throws SQLException {
        String sql = "INSERT INTO ticket (commande_id, code, statut, expiration) VALUES (?, ?, ?, ?) RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticket.getCommande().getId());
            statement.setString(2, ticket.getCode());
            statement.setString(3, ticket.getStatut().name());
            statement.setTimestamp(4, Timestamp.from(ticket.getExpiration()));
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                ticket.setId(result.getLong("id"));
            }
        }
    }

    public Optional<Ticket> ticket(Commande order) throws SQLException {
        String sql = "SELECT * FROM ticket WHERE commande_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, order.getId());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                Ticket ticket = new Ticket(order, result.getString("code"), result.getTimestamp("expiration").toInstant(),
                        StatutTicket.valueOf(result.getString("statut")));
                ticket.setId(result.getLong("id"));
                ticket.setVersion(result.getLong("version"));
                return Optional.of(ticket);
            }
        }
    }

    public Optional<Long> orderForCode(String code) throws SQLException {
        String sql = "SELECT commande_id FROM ticket WHERE code = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                return Optional.of(result.getLong("commande_id"));
            }
        }
    }

    public void updateTicket(Ticket ticket) throws SQLException {
        String sql = "UPDATE ticket SET statut = ?, version = version + 1 WHERE id = ? AND version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, ticket.getStatut().name());
            statement.setLong(2, ticket.getId());
            statement.setLong(3, ticket.getVersion());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Le ticket a été modifié", "40001");
            }
            ticket.setVersion(ticket.getVersion() + 1);
        }
    }
}
