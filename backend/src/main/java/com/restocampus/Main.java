package com.restocampus;

import com.restocampus.config.*;
import com.restocampus.dao.Transactions;
import com.restocampus.server.CampusServer;
import java.io.IOException;

public final class Main {
    private Main() {}
    public static void main(String[] args) throws IOException {
        var settings = Settings.load();
        var tx = new Transactions(HibernateUtil.start(settings.db()));
        try {
            var server = new CampusServer(settings, tx,
                    System.getenv("RESTO_ADMIN_EMAIL"), System.getenv("RESTO_ADMIN_PASSWORD"));
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { server.close(); }
                finally { HibernateUtil.shutdown(); }
            }, "restocampus-shutdown"));
            server.start();
            System.out.printf("RestoCampus listening on %s:%d%n", settings.host(), server.port());
        } catch (IOException | RuntimeException failure) {
            HibernateUtil.shutdown();
            throw failure;
        }
    }
}
