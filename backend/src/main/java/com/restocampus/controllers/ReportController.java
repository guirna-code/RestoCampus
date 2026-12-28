package com.restocampus.controllers;

import com.restocampus.controllers.Router.Download;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Views.Overview;
import com.restocampus.exceptions.FileImportException;
import com.restocampus.dto.Views.Daily;
import com.restocampus.services.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static com.restocampus.enums.Role.MANAGER;

public final class ReportController {
    private final BackgroundTasks tasks;
    private final FileService files;
    private final SearchService search;
    private final Clock clock;

    public ReportController(BackgroundTasks tasks, FileService files, SearchService search, Clock clock) {
        this.tasks = tasks;
        this.files = files;
        this.search = search;
        this.clock = clock;
    }

    public Daily report(Actor actor, LocalDate day) {
        actor.require(MANAGER);
        return tasks.report(day);
    }

    public Overview recent(Actor actor) {
        return search.recent(actor, clock.getZone());
    }

    public int importSample(Actor actor, String kind) throws FileImportException {
        actor.require(MANAGER);
        return files.importSample(kind);
    }

    public byte[] stats(Actor actor, LocalDate day) {
        Daily daily = report(actor, day);
        tasks.archive(daily).join();
        return files.stats(daily);
    }

    public byte[] orders(Actor actor, LocalDate day) {
        actor.require(MANAGER);
        return files.orders(day);
    }

    public byte[] lowStock(Actor actor) {
        actor.require(MANAGER);
        return files.lowStock();
    }

    public byte[] snapshot(Actor actor, LocalDate day) {
        actor.require(MANAGER);
        return files.snapshot(day);
    }

    void routes(Router router) {
        String csv = "text/csv; charset=utf-8";
        router.on("GET", "/statistiques", 200, q -> report(q.actor(), q.day(clock)), MANAGER);
        router.on("GET", "/statistiques/recentes", 200, q -> recent(q.actor()), MANAGER);
        for (String kind : List.of("produits", "ingredients")) {
            router.on("POST", "/import/" + kind, 201,
                    q -> Map.of("importes", files.importCsv(kind, q.csv())), MANAGER);
        }
        router.on("GET", "/export/commandes", 200, q ->
                new Download("commandes.csv", csv, orders(q.actor(), q.day(clock))), MANAGER);
        router.on("GET", "/export/statistiques", 200, q ->
                new Download("statistiques.csv", csv, stats(q.actor(), q.day(clock))), MANAGER);
        router.on("GET", "/export/stocks", 200, q ->
                new Download("stocks.csv", csv, lowStock(q.actor())), MANAGER);
        router.on("GET", "/export/snapshot", 200, q ->
                new Download("snapshot.json", "application/json", snapshot(q.actor(), q.day(clock))), MANAGER);
    }
}
