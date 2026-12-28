package com.restocampus.repositories;

import com.restocampus.dto.Views;
import com.restocampus.enums.Role;
import com.restocampus.models.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

public final class PersonneRepository {
    private final Connection connection;

    public PersonneRepository(Connection connection) {
        this.connection = connection;
    }

    private Personne read(ResultSet row) throws SQLException {
        String name = row.getString("nom");
        String email = row.getString("email");
        String hash = row.getString("password_hash");
        Role role = Role.valueOf(row.getString("role"));
        Personne person;
        switch (role) {
            case CLIENT -> person = new Client(name, email, hash);
            case CHEF -> person = new Chef(name, email, hash);
            case MANAGER -> person = new Manager(name, email, hash);
            case CUISINIER -> {
                Cuisinier cook = new Cuisinier(name, email, hash);
                cook.setDistribution(row.getBoolean("distribution"));
                person = cook;
            }
            default -> throw new SQLException("Rôle inconnu");
        }
        person.setId(row.getLong("id"));
        person.setVersion(row.getLong("version"));
        person.setActif(row.getBoolean("actif"));
        return person;
    }

    public Optional<Personne> byEmail(String email) throws SQLException {
        String sql = "SELECT * FROM personne WHERE email = ?";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, email);
            try (ResultSet row = query.executeQuery()) {
                if (row.next()) return Optional.of(read(row));
                return Optional.empty();
            }
        }
    }

    public Optional<Personne> findById(long id) throws SQLException {
        String sql = "SELECT * FROM personne WHERE id = ?";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setLong(1, id);
            try (ResultSet row = query.executeQuery()) {
                if (row.next()) return Optional.of(read(row));
                return Optional.empty();
            }
        }
    }

    public Personne require(long id) throws SQLException {
        return findById(id).orElseThrow(NoSuchElementException::new);
    }

    public Client requireClient(long id) throws SQLException {
        if (require(id) instanceof Client client) return client;
        throw new NoSuchElementException();
    }

    public Cuisinier requireCook(long id) throws SQLException {
        if (require(id) instanceof Cuisinier cook) return cook;
        throw new NoSuchElementException();
    }

    public boolean hasManager() throws SQLException {
        String sql = "SELECT 1 FROM personne WHERE role = 'MANAGER' LIMIT 1";
        try (PreparedStatement query = connection.prepareStatement(sql);
             ResultSet rows = query.executeQuery()) {
            return rows.next();
        }
    }

    public <T extends Personne> T save(T person) throws SQLException {
        String sql = """
                INSERT INTO personne (nom, email, role, password_hash, actif, distribution)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                """;
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setString(1, person.getNom());
            insert.setString(2, person.getEmail());
            insert.setString(3, person.getRole().name());
            insert.setString(4, person.getPasswordHash());
            insert.setBoolean(5, person.isActif());
            insert.setBoolean(6, person instanceof Cuisinier cook && cook.isDistribution());
            try (ResultSet row = insert.executeQuery()) {
                row.next();
                person.setId(row.getLong("id"));
            }
        }
        return person;
    }

    public void update(Personne person) throws SQLException {
        // La version évite d'écraser une modification faite par un autre utilisateur.
        String sql = """
                UPDATE personne SET nom = ?, email = ?, actif = ?, distribution = ?, version = version + 1
                WHERE id = ? AND version = ?
                """;
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, person.getNom());
            update.setString(2, person.getEmail());
            update.setBoolean(3, person.isActif());
            update.setBoolean(4, person instanceof Cuisinier cook && cook.isDistribution());
            update.setLong(5, person.getId());
            update.setLong(6, person.getVersion());
            if (update.executeUpdate() != 1) throw new SQLException("Profil modifié", "40001");
            person.setVersion(person.getVersion() + 1);
        }
    }

    public List<Personne> people() throws SQLException {
        List<Personne> result = new ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement("SELECT * FROM personne ORDER BY id");
             ResultSet rows = query.executeQuery()) {
            while (rows.next()) result.add(read(rows));
        }
        return result;
    }

    public List<Cuisinier> cooks() throws SQLException {
        return active(Role.CUISINIER, Cuisinier.class);
    }

    public List<Manager> managers() throws SQLException {
        return active(Role.MANAGER, Manager.class);
    }

    private <T extends Personne> List<T> active(Role role, Class<T> type) throws SQLException {
        List<T> result = new ArrayList<>();
        String sql = "SELECT * FROM personne WHERE actif AND role = ? ORDER BY nom, id";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, role.name());
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) result.add(type.cast(read(rows)));
            }
        }
        return result;
    }

    public void saveNotification(Notification notice) throws SQLException {
        String sql = "INSERT INTO notification (personne_id, message, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setLong(1, notice.getPersonne().getId());
            insert.setString(2, notice.getMessage());
            insert.setTimestamp(3, Timestamp.from(notice.getDate()));
            insert.executeUpdate();
        }
    }

    public List<Views.Notice> notifications(long personId) throws SQLException {
        String sql = """
                SELECT id, message, created_at FROM notification
                WHERE personne_id = ? ORDER BY id DESC LIMIT 100
                """;
        List<Views.Notice> result = new ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setLong(1, personId);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    result.add(new Views.Notice(rows.getLong("id"), rows.getString("message"),
                            rows.getTimestamp("created_at").toInstant().toString()));
                }
            }
        }
        return result;
    }
}
