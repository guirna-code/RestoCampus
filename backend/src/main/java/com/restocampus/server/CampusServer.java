package com.restocampus.server;

import com.google.gson.*;
import com.restocampus.concurrency.BackgroundTasks;
import com.restocampus.config.*;
import com.restocampus.controller.*;
import com.restocampus.dao.*;
import com.restocampus.factory.PaymentFactory;
import com.restocampus.file.FileService;
import com.restocampus.functional.Discounts;
import com.restocampus.observer.OrderEvents;
import com.restocampus.service.*;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.*;
import java.util.logging.*;

public final class CampusServer implements AutoCloseable {
    private final HttpServer http;
    private final BackgroundTasks tasks;
    private final ExecutorService workers;
    private final Logger log;
    private boolean closed;

    public CampusServer(Settings config, Transactions tx, String adminEmail, String adminPassword) throws IOException {
        Clock clock = Clock.system(config.zone());
        Gson gson = new GsonBuilder().setStrictness(Strictness.STRICT).serializeNulls().create();
        var auth = new AuthService(tx, clock);
        if (adminEmail != null || adminPassword != null) auth.bootstrap(adminEmail, adminPassword);
        var inventory = new InventoryService(tx, clock);
        var events = new OrderEvents(List.of(OrderEvents.inbox(clock)));
        var orders = new OrderService(tx, inventory, clock, Discounts::forCode, events);
        var payments = new PaymentService(tx, clock, new PaymentFactory(), events, orders);
        var files = new FileService(tx, config.data(), clock, gson);
        var search = new SearchService(tx);
        log = FileService.logger(config.data());
        tasks = new BackgroundTasks(orders, new ReportingDAO(config.db()), clock, log);
        workers = new ThreadPoolExecutor(12, 12, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(128), new ThreadPoolExecutor.CallerRunsPolicy());
        try {
            Router router = new Router(auth::authenticate, gson, log, config.origin());
            new AuthController(router, auth);
            new CatalogController(router, new CatalogService(tx,clock), search, inventory, clock);
            new OrderController(router, orders, payments, files);
            new ReportController(router, tasks, files, search, clock);
            http = HttpServer.create(new InetSocketAddress(config.host(),config.port()), 64);
            http.createContext("/", router);
            http.setExecutor(workers);
        } catch (IOException | RuntimeException failure) {
            release();
            throw failure;
        }
    }

    public void start() {
        http.start();
        tasks.start();
    }
    public int port() { return http.getAddress().getPort(); }
    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        try { http.stop(1); }
        finally { release(); }
    }
    private void release() {
        workers.close();
        tasks.close();
        for (Handler h : log.getHandlers()) h.close();
    }
}
