package com.restocampus.database;

import com.restocampus.config.Settings;
import com.restocampus.exceptions.DatabaseException;
import com.restocampus.interfaces.SqlWork;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Transactions {
    private final Settings.Database database;

    public Transactions(Settings.Database database) {
        this.database = database;
    }

    public <T> T run(SqlWork<T> work) {
        try (Connection connection = DriverManager.getConnection(
                database.url(), database.user(), database.password())) {
            connection.setAutoCommit(false);
            try {
                // Toutes les opérations réussissent ensemble ou sont annulées ensemble.
                T result = work.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException | Error failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    failure.addSuppressed(rollbackError);
                }
                throw failure;
            }
        } catch (SQLException failure) {
            throw new DatabaseException(failure);
        }
    }
}
