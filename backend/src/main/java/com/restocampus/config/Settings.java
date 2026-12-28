package com.restocampus.config;

import java.io.*;
import java.nio.file.*;
import java.time.ZoneId;
import java.util.Properties;

public record Settings(String host, int port, String origin, ZoneId zone, Path data, Database db) {
    public record Database(String url, String user, String password) {
        @Override public String toString() { return "PostgreSQL [redacted]"; }
        public static Database from(String prefix, Properties local) {
            String url = required(prefix + "URL", local);
            String user = required(prefix + "USER", local);
            String password = required(prefix + "PASSWORD", local);
            return new Database(url, user, password);
        }
        private static String required(String key, Properties local) {
            String value = System.getenv(key);
            if (value == null || value.isBlank()) value = local.getProperty(key);
            if (value == null || value.isBlank()) throw new IllegalStateException("Variable d'environnement ou propriété locale manquante : " + key);
            return value;
        }
    }

    public static Settings load() throws IOException {
        Properties properties = new Properties();
        try (InputStream in = Settings.class.getResourceAsStream("/application.properties")) {
            if (in == null) throw new FileNotFoundException("application.properties");
            properties.load(in);
        }
        Path localFile = Paths.get(".restocampus.local.properties");
        if (Files.isRegularFile(localFile)) {
            try (InputStream in = Files.newInputStream(localFile)) {
                properties.load(in);
            }
        }
        var env = System.getenv();
        return new Settings(env.getOrDefault("RESTO_HOST", properties.getProperty("host")),
                Integer.parseInt(env.getOrDefault("RESTO_PORT", properties.getProperty("port"))),
                env.getOrDefault("RESTO_ORIGIN", properties.getProperty("origin")),
                ZoneId.of(env.getOrDefault("RESTO_ZONE", properties.getProperty("zone"))),
                Paths.get(env.getOrDefault("RESTO_DATA", properties.getProperty("data"))).toAbsolutePath().normalize(),
                Database.from("RESTO_DB_", properties));
    }
}
