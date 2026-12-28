package com.restocampus.controller;

import com.restocampus.concurrency.BackgroundTasks;
import com.restocampus.file.FileService;
import com.restocampus.server.Router;
import com.restocampus.server.Router.Download;
import com.restocampus.service.SearchService;
import java.time.Clock;
import java.util.*;
import static com.restocampus.enums.Role.MANAGER;

public final class ReportController {
    public ReportController(Router r, BackgroundTasks tasks, FileService files, SearchService search, Clock clock) {
        String csv = "text/csv; charset=utf-8";
        r.on("GET", "/statistiques", 200, q -> tasks.report(q.day(clock)), MANAGER);
        r.on("GET", "/statistiques/recentes", 200, q -> search.recent(q.actor(),clock.getZone()), MANAGER);
        for (String kind : List.of("produits","ingredients"))
            r.on("POST", "/import/"+kind, 201, q -> Map.of("importes",files.importCsv(kind,q.csv())), MANAGER);
        r.on("GET", "/export/commandes", 200, q -> new Download("commandes.csv",csv,files.orders(q.day(clock))), MANAGER);
        r.on("GET", "/export/statistiques", 200, q -> {
            var report = tasks.report(q.day(clock));
            tasks.archive(report).join();
            return new Download("statistiques.csv",csv,files.stats(report));
        }, MANAGER);
        r.on("GET", "/export/stocks", 200, q -> new Download("stocks.csv",csv,files.lowStock()), MANAGER);
        r.on("GET", "/export/snapshot", 200, q -> new Download("snapshot.json","application/json",
                files.snapshot(q.day(clock))), MANAGER);
    }
}
