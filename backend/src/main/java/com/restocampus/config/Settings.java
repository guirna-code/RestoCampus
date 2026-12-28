package com.restocampus.config;

import java.io.*;
import java.nio.file.*;
import java.time.ZoneId;
import java.util.Properties;

public record Settings(String host, int port, String origin, ZoneId zone, Path data, Database db) {
    public record Database(String url, String user, String password) {
        @Override public String toString() { return "PostgreSQL [redacted]"; }
        public static Database from(String prefix) {
            return new Database(required(prefix+"URL"), required(prefix+"USER"), required(prefix+"PASSWORD"));
        }
        private static String required(String key) {
            String value = System.getenv(key);
            if (value == null || value.isBlank()) throw new IllegalStateException("Missing " + key);
            return value;
        }
    }

    public static Settings load() throws IOException {
        Properties p = new Properties();
        try (InputStream in = Settings.class.getResourceAsStream("/application.properties")) {
            if (in == null) throw new FileNotFoundException("application.properties");
            p.load(in);
        }
        var env = System.getenv();
        return new Settings(env.getOrDefault("RESTO_HOST", p.getProperty("host")),
                Integer.parseInt(env.getOrDefault("RESTO_PORT", p.getProperty("port"))),
                env.getOrDefault("RESTO_ORIGIN", p.getProperty("origin")),
                ZoneId.of(env.getOrDefault("RESTO_ZONE", p.getProperty("zone"))),
                Paths.get(env.getOrDefault("RESTO_DATA", p.getProperty("data"))).toAbsolutePath().normalize(),
                Database.from("RESTO_DB_"));
    }
}
