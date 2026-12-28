package com.restocampus.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import com.restocampus.controllers.*;
import com.restocampus.database.Transactions;
import com.restocampus.repositories.ReportingRepository;
import com.restocampus.services.*;
import java.time.Clock;
import java.util.logging.Handler;
import java.util.logging.Logger;

// La console et l'API utilisent les mêmes contrôleurs et les mêmes règles métier.
public final class Application implements AutoCloseable {
    public final Clock clock;
    public final Gson gson;
    public final Logger log;
    public final AuthController auth;
    public final CatalogController catalog;
    public final OrderController orders;
    public final ReportController reports;
    private final BackgroundTasks tasks;

    public Application(Settings settings, String adminEmail, String adminPassword) {
        clock = Clock.system(settings.zone());
        gson = new GsonBuilder().setStrictness(Strictness.STRICT).serializeNulls().create();
        Transactions transactions = new Transactions(settings.db());
        AuthService accounts = new AuthService(transactions, clock);
        accounts.bootstrap(adminEmail, adminPassword);

        InventoryService stock = new InventoryService(transactions, clock);
        OrderService orderService = new OrderService(transactions, stock, clock);
        PaymentService payments = new PaymentService(transactions, clock, orderService);
        SearchService search = new SearchService(transactions);
        FileService files = new FileService(transactions, settings.data(), clock, gson);
        log = FileService.logger(settings.data());
        tasks = new BackgroundTasks(orderService, new ReportingRepository(transactions), clock, log);

        auth = new AuthController(accounts);
        catalog = new CatalogController(new CatalogService(transactions, clock), search, stock, clock);
        orders = new OrderController(orderService, payments, files);
        reports = new ReportController(tasks, files, search, clock);
    }

    public void start() {
        tasks.start();
    }

    @Override
    public void close() {
        tasks.close();
        for (Handler handler : log.getHandlers()) handler.close();
    }
}
