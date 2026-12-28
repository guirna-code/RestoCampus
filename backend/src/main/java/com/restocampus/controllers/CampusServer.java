package com.restocampus.controllers;

import com.restocampus.config.Application;
import com.restocampus.config.Settings;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.*;

public final class CampusServer implements AutoCloseable {
    private final HttpServer http;
    private final ExecutorService workers;

    public CampusServer(Settings settings, Application app) throws IOException {
        Router router = new Router(app.auth::authenticate, app.gson, app.log, settings.origin());
        app.auth.routes(router);
        app.catalog.routes(router);
        app.orders.routes(router);
        app.reports.routes(router);

        http = HttpServer.create(new InetSocketAddress(settings.host(), settings.port()), 64);
        workers = new ThreadPoolExecutor(12, 12, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(128), new ThreadPoolExecutor.CallerRunsPolicy());
        http.createContext("/", router);
        http.setExecutor(workers);
    }

    public void start() {
        http.start();
    }

    public int port() {
        return http.getAddress().getPort();
    }

    @Override
    public void close() {
        http.stop(1);
        workers.close();
    }
}
