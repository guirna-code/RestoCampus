package com.restocampus.concurrency;

import com.restocampus.dto.Inputs.OrderData;
import com.restocampus.dto.Views.Order;
import com.restocampus.enums.Role;
import com.restocampus.exception.StockInsuffisantException;
import com.restocampus.security.Actor;
import com.restocampus.service.OrderService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;

/** Integration exercise. Each successful attempt commits a real reservation in the supplied service. */
public final class StudentSimulation {
    private StudentSimulation() {}

    public record Attempt(long studentId, Optional<Order> order) {
        public boolean stockFailed() { return order.isEmpty(); }
    }

    public static List<Attempt> placeFive(OrderService orders, List<Actor> students, OrderData cart)
            throws InterruptedException {
        if (students.size() != 5 || students.stream().map(Actor::id).distinct().count() != 5)
            throw new IllegalArgumentException("Five distinct students required");
        students.forEach(student -> student.require(Role.CLIENT));
        OrderData snapshot = new OrderData(cart.menuId(), List.copyOf(cart.lignes()), cart.promo());
        CyclicBarrier start = new CyclicBarrier(5);
        List<Callable<Attempt>> tasks = new ArrayList<>();
        for (Actor student : students) {
            tasks.add(() -> {
                start.await(10, TimeUnit.SECONDS);
                try {
                    return new Attempt(student.id(), Optional.of(orders.place(student, snapshot)));
                } catch (StockInsuffisantException shortage) {
                    return new Attempt(student.id(), Optional.empty());
                }
            });
        }
        try (ExecutorService pool = Executors.newFixedThreadPool(5)) {
            List<Attempt> attempts = new ArrayList<>();
            for (Future<Attempt> task : pool.invokeAll(tasks, 60, TimeUnit.SECONDS)) {
                attempts.add(task.get());
            }
            return List.copyOf(attempts);
        } catch (ExecutionException failure) {
            throw new IllegalStateException("Student order failed", failure.getCause());
        } catch (CancellationException failure) {
            throw new IllegalStateException("Student orders timed out", failure);
        }
    }
}
