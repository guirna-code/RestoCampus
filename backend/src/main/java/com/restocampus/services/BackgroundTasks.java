package com.restocampus.services;

import com.restocampus.repositories.ReportingRepository;
import com.restocampus.dto.Views.Daily;
import com.restocampus.exceptions.DatabaseException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.*;
import java.util.logging.Logger;

// Les réservations expirent indépendamment du calcul des rapports.
public final class BackgroundTasks implements AutoCloseable {
    private final OrderService orders;
    private final ReportingRepository reports;
    private final Clock clock;
    private final Logger log;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService workers = Executors.newFixedThreadPool(2);
    private ScheduledFuture<?> expiry;

    public BackgroundTasks(OrderService orders, ReportingRepository reports, Clock clock, Logger log) {
        this.orders = orders;
        this.reports = reports;
        this.clock = clock;
        this.log = log;
    }

    public synchronized void start() {
        if (timer.isShutdown()) throw new IllegalStateException("Background tasks closed");
        if (expiry != null) return;
        expiry = timer.scheduleWithFixedDelay(() -> {
            try {
                orders.expire();
            } catch (RuntimeException failure) {
                // Une exception non interceptée arrêterait les vérifications suivantes.
                log.warning("Échec de la vérification des réservations : " + failure.getClass().getSimpleName());
            }
        }, 0, 30, TimeUnit.SECONDS);
    }

    public Daily report(LocalDate day) {
        Callable<Daily> query = () -> reports.daily(day, clock.getZone());
        Future<Daily> task = workers.submit(query);
        try {
            return task.get(15, TimeUnit.SECONDS);
        } catch (InterruptedException failure) {
            task.cancel(true);
            Thread.currentThread().interrupt();
            throw new DatabaseException(failure);
        } catch (TimeoutException failure) {
            task.cancel(true);
            throw new DatabaseException(failure);
        } catch (CancellationException failure) {
            throw new DatabaseException(failure);
        } catch (ExecutionException failure) {
            if (failure.getCause() instanceof RuntimeException cause) throw cause;
            if (failure.getCause() instanceof Error error) throw error;
            throw new DatabaseException(failure.getCause());
        }
    }

    public CompletableFuture<Void> archive(Daily daily) {
        return CompletableFuture.runAsync(() -> reports.archive(daily), workers)
                .whenComplete((ignored, failure) -> {
                    if (failure != null) log.warning("Échec de l’archivage : " + failure.getClass().getSimpleName());
                });
    }

    @Override public synchronized void close() {
        if (expiry != null) expiry.cancel(false);
        timer.shutdown();
        workers.shutdown();
        // Attendre la fin des tâches en cours.
        timer.close();
        workers.close();
    }
}
