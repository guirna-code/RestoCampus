package com.restocampus;

import com.restocampus.config.Application;
import com.restocampus.config.Settings;
import com.restocampus.console.MainConsole;
import com.restocampus.controllers.CampusServer;
import java.io.IOException;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        try {
            Settings settings = Settings.load();
            Application app = new Application(settings, System.getenv("RESTO_ADMIN_EMAIL"),
                    System.getenv("RESTO_ADMIN_PASSWORD"));
            if (args.length == 1 && "--api".equals(args[0])) {
                startApi(settings, app);
            } else {
                try (app) {
                    app.start();
                    new MainConsole(app.auth, app.catalog, app.orders, app.reports, app.clock).run();
                }
            }
        } catch (IOException | RuntimeException failure) {
            MainConsole.startupError(failure);
        }
    }

    private static void startApi(Settings settings, Application app) throws IOException {
        try {
            CampusServer server = new CampusServer(settings, app);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                server.close();
                app.close();
            }));
            server.start();
            app.start();
            MainConsole.serverStarted(settings.host(), server.port());
        } catch (IOException | RuntimeException failure) {
            app.close();
            throw failure;
        }
    }
}
