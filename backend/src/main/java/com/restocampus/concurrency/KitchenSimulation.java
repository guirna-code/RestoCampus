package com.restocampus.concurrency;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/** Finite training shift. No kitchen or payment records are changed by this exercise. */
public final class KitchenSimulation {
    public record Task(long orderId, int priority, int preparationMillis) implements Comparable<Task> {
        public Task {
            if (orderId <= 0 || priority < 0 || priority > 9 || preparationMillis < 0 || preparationMillis > 5000)
                throw new IllegalArgumentException("Invalid simulation task");
        }

        @Override public int compareTo(Task other) {
            int byPriority = Integer.compare(other.priority, priority);
            if (byPriority != 0) return byPriority;
            int byId = Long.compare(orderId, other.orderId);
            return byId != 0 ? byId : Integer.compare(preparationMillis, other.preparationMillis);
        }
    }

    public record Prepared(long orderId, String cook) {}
    public record Shift(List<Long> dispatched, List<Prepared> completed) {}

    private final BlockingQueue<Optional<Task>> jobs = new LinkedBlockingQueue<>();
    private final ReentrantLock counter = new ReentrantLock();
    private final List<Prepared> completed = new ArrayList<>();

    private KitchenSimulation() {}

    public static Shift run(List<Task> tasks, int cooks) throws InterruptedException {
        if (cooks < 1 || cooks > 32) throw new IllegalArgumentException("Use 1 to 32 cooks");
        Set<Long> seen = new HashSet<>();
        Queue<Task> waiting = new PriorityQueue<>();
        for (Task task : tasks) {
            if (!seen.add(task.orderId())) throw new IllegalArgumentException("Duplicate order");
            waiting.add(task);
        }
        return new KitchenSimulation().dispatch(waiting, Math.min(cooks, waiting.size()));
    }

    private Shift dispatch(Queue<Task> waiting, int cooks) throws InterruptedException {
        if (waiting.isEmpty()) return new Shift(List.of(), List.of());
        AtomicInteger sequence = new AtomicInteger();
        ThreadFactory names = work -> new Thread(work, "cook-" + sequence.incrementAndGet());
        List<Long> dispatched = new ArrayList<>();
        Deque<Future<?>> running = new LinkedList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(cooks, names)) {
            try {
                // Give each cook a first meal. The next free cook takes the next queued meal.
                for (int i = 0; i < cooks; i++) {
                    Task first = waiting.remove();
                    dispatched.add(first.orderId());
                    Runnable worker = new Runnable() {
                        @Override public void run() { KitchenSimulation.this.cook(first); }
                    };
                    Runnable equivalent = () -> this.cook(first);
                    running.addLast(pool.submit(i == 0 ? worker : equivalent));
                }
                while (!waiting.isEmpty()) {
                    Task next = waiting.remove();
                    dispatched.add(next.orderId());
                    jobs.add(Optional.of(next));
                }
                // One end-of-shift marker per cook, behind every meal in the FIFO.
                for (int i = 0; i < cooks; i++) jobs.add(Optional.empty());
                while (!running.isEmpty()) {
                    running.getFirst().get();
                    running.removeFirst();
                }
                return new Shift(List.copyOf(dispatched), List.copyOf(completed));
            } catch (ExecutionException failure) {
                throw new IllegalStateException("Cook failed", failure.getCause());
            } finally {
                while (!running.isEmpty()) running.removeLast().cancel(true);
            }
        }
    }

    private void cook(Task first) {
        try {
            for (Optional<Task> task = Optional.of(first); task.isPresent(); task = jobs.take()) {
                Task meal = task.orElseThrow();
                Thread.sleep(meal.preparationMillis());
                Prepared ready = new Prepared(meal.orderId(), Thread.currentThread().getName());
                counter.lockInterruptibly();
                try {
                    completed.add(ready);
                } finally {
                    counter.unlock();
                }
            }
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
            throw new CancellationException("Shift interrupted");
        }
    }
}
