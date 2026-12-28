package com.restocampus.support;

import com.restocampus.config.*;
import com.restocampus.dao.Transactions;
import java.nio.file.*;
import java.sql.*;
import java.util.UUID;

/** Each suite owns one random, empty schema, even when the test database is shared. */
public final class TestDatabase implements AutoCloseable {
    private final String schema = "rc_" + UUID.randomUUID().toString().replace("-", "");
    private final Settings.Database admin = Settings.Database.from("RESTO_TEST_DB_");
    public final Settings.Database db;
    public final Transactions tx;

    public TestDatabase() throws Exception {
        if (!admin.url().matches("jdbc:postgresql://[^/?]+/[a-zA-Z0-9_]+_test"))
            throw new IllegalArgumentException("Expected a PostgreSQL URL ending in _test without query parameters");
        db = new Settings.Database(admin.url()+"?currentSchema="+schema, admin.user(), admin.password());
        execute(admin, "CREATE SCHEMA " + schema);
        try {
            for (String name : new String[]{"schema.sql", "seed.sql"})
                execute(db, Files.readString(Path.of("..", "database", name)));
            tx = new Transactions(HibernateUtil.start(db));
        } catch (Throwable failure) {
            close();
            throw failure;
        }
    }
    private static void execute(Settings.Database config, String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(config.url(), config.user(), config.password());
             Statement statement = c.createStatement()) {
            statement.execute(sql);
        }
    }
    @Override public void close() throws SQLException {
        HibernateUtil.shutdown();
        execute(admin, "DROP SCHEMA " + schema + " CASCADE");
    }
}
