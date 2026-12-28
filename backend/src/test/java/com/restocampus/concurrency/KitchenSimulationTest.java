package com.restocampus.concurrency;

import com.restocampus.concurrency.KitchenSimulation.Prepared;
import com.restocampus.concurrency.KitchenSimulation.Task;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class KitchenSimulationTest {
    @Test void dispatchesHighPriorityFirstAndUsesIdAsTieBreaker() throws InterruptedException {
        var shift = KitchenSimulation.run(List.of(
                new Task(1, 0, 0), new Task(3, 9, 0), new Task(2, 9, 0)), 1);
        assertEquals(List.of(2L, 3L, 1L), shift.dispatched());
        assertEquals(shift.dispatched(), shift.completed().stream().map(Prepared::orderId).toList());
    }

    @Test void fourCooksCompleteEveryOrderOnce() throws InterruptedException {
        var ids = LongStream.rangeClosed(1, 100).boxed().toList();
        var tasks = ids.stream().map(id -> new Task(id, (int)(id % 10), 1)).toList();
        var shift = KitchenSimulation.run(tasks, 4);
        assertEquals(ids, shift.completed().stream().map(Prepared::orderId).sorted().toList());
        assertEquals(4, shift.completed().stream().map(Prepared::cook).distinct().count());
        assertEquals(9L, shift.dispatched().getFirst());
        assertEquals(100L, shift.dispatched().getLast());
    }

    @Test void handlesNoWorkAndRejectsDuplicateTickets() throws InterruptedException {
        assertTrue(KitchenSimulation.run(List.of(), 3).completed().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> KitchenSimulation.run(
                List.of(new Task(1, 0, 1), new Task(1, 9, 2)), 2));
        assertThrows(IllegalArgumentException.class, () -> KitchenSimulation.run(List.of(), 0));
    }

    @Test void interruptedDispatcherCancelsOutstandingWork() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> KitchenSimulation.run(
                    List.of(new Task(1, 1, 5000), new Task(2, 1, 5000)), 2));
        } finally {
            Thread.interrupted();
        }
    }
}
