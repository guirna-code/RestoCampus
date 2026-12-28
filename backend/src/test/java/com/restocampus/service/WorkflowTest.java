package com.restocampus.service;

import com.restocampus.concurrency.StudentSimulation;
import com.restocampus.dao.*;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.*;
import com.restocampus.exception.*;
import com.restocampus.factory.PaymentFactory;
import com.restocampus.functional.Discounts;
import com.restocampus.model.*;
import com.restocampus.observer.OrderEvents;
import com.restocampus.security.Actor;
import com.restocampus.support.TestDatabase;
import com.restocampus.util.TicketQr;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static com.restocampus.enums.Role.*;
import static com.restocampus.enums.StatutCommande.*;

class WorkflowTest {
    @Test void simulatedLimitsAndQr() throws Exception {
        var c = new Commande(new Client("A","a@u.edu","unused"), new Restaurant("Cafe","A"), Instant.now());
        c.ajouter(new Produit("Menu", BigDecimal.valueOf(1200), new Categorie("A")));
        var factory = new PaymentFactory();
        assertFalse(factory.create(ModePaiement.APPLICATION).pay(c).accepted());
        assertFalse(factory.create(ModePaiement.CASH).pay(c).accepted());
        assertTrue(factory.create(ModePaiement.TPE).pay(c).accepted());
        byte[] png = TicketQr.png("0123456789abcdefghijklmnopqrstuv");
        assertArrayEquals(new byte[]{-119,80,78,71,13,10,26,10}, Arrays.copyOf(png,8));
        var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        var bits = new StringBuilder();
        for (int y = 0; y < 25; y++) for (int x = 0; x < 25; x++)
            bits.append((image.getRGB(54 + 12*x,54 + 12*y) & 255) == 0 ? '1' : '0');
        var hash = java.security.MessageDigest.getInstance("SHA-256");
        // Independent version 2-L reference matrix with byte encoding and mask 0.
        assertEquals("980a296f08d8d523fe26b2c2492ad0052c17adc0fa4766dd1c61a02c6d57a26c",
                HexFormat.of().formatHex(hash.digest(bits.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII))));
        assertThrows(IllegalArgumentException.class, () -> TicketQr.png("short"));
        assertEquals(StatutTicket.EXPIRE, new Ticket(c, "code", Instant.EPOCH).statut(Instant.EPOCH));
    }
    private static Actor create(Transactions tx, Personne p) {
        return tx.run(s -> {
            s.persist(p);
            return new Actor(p.getId(), p.getRole(), p instanceof Cuisinier);
        });
    }
    private static long wins(Callable<Boolean> action) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            long total = 0;
            for (Future<Boolean> attempt : pool.invokeAll(List.of(action, action))) if (attempt.get()) total++;
            return total;
        }
    }
    @EnabledIfEnvironmentVariable(named="RESTO_TEST_DB_URL", matches=".+")
    @Test void reservationsPaymentAndCollection() throws Exception {
        try (var db = new TestDatabase()) {
            Clock clock = Clock.systemDefaultZone();
            var tx = db.tx;
            Actor manager = create(tx, new Manager("M","m@u.edu","unused"));
            Actor chef = create(tx, new Chef("H","h@u.edu","unused"));
            Cuisinier cuisinier = new Cuisinier("C","c@u.edu","unused");
            cuisinier.setDistribution(true);
            Actor cook = create(tx, cuisinier);
            var students = new ArrayList<Actor>();
            for (int i = 0; i < 5; i++) students.add(create(tx, new Client("A",i+"@u.edu","unused")));
            var stock = new InventoryService(tx, clock);
            var listener = new OrderEvents(List.of(OrderEvents.inbox(clock)));
            var orders = new OrderService(tx, stock, clock, Discounts::forCode, listener);
            var payments = new PaymentService(tx, clock, new PaymentFactory(), listener, orders);
            stock.move(manager, new Movement(5, BigDecimal.valueOf(-24), null));
            var cart = new OrderData.Builder(1).add(3,1).build();
            var outcomes = StudentSimulation.placeFive(orders, students, cart);
            assertEquals(3L, outcomes.stream().filter(StudentSimulation.Attempt::stockFailed).count());
            var reserved = outcomes.stream().flatMap(a -> a.order().stream()).toList();
            assertEquals(2, reserved.size());
            assertEquals(2, orders.list(manager,0,10).items().size());
            assertStock(stock, manager, 0);
            long id = reserved.getFirst().id();
            var student = new Actor(reserved.getFirst().clientId(), CLIENT, false);
            assertThrows(AccesRefuseException.class, () -> orders.get(new Actor(999,CLIENT,false), id));
            orders.cancel(manager, reserved.getLast().id());
            assertThrows(IllegalStateException.class, () -> orders.cancel(manager, reserved.getLast().id()));
            assertStock(stock, manager, 3);
            assertEquals(1, wins(() -> {
                try { payments.pay(student, new Charge(id, ModePaiement.APPLICATION)); return true; }
                catch (PaiementException e) { return false; }
            }));
            assertEquals(1, payments.list(manager).size());
            assertEquals(1, orders.list(chef,0,10).items().size());
            assertThrows(IllegalStateException.class, () -> orders.cancel(student, id));
            var pass = payments.ticket(student,id);
            assertEquals(32, pass.code().length());
            assertThrows(AccesRefuseException.class, () -> payments.validate(student,pass.code()));
            assertThrows(IllegalStateException.class, () -> payments.validate(cook,pass.code()));
            orders.assign(chef,id,new Assignment(cook.id(), 6));
            assertThrows(AccesRefuseException.class, () -> orders.status(new Actor(999,CUISINIER,false),id,EN_PREPARATION));
            orders.status(cook,id,EN_PREPARATION);
            orders.status(cook,id,PRETE);
            assertThrows(IllegalStateException.class, () -> payments.validate(cook,pass.code()));
            orders.approve(chef,id);
            assertEquals(1, wins(() -> {
                try { payments.validate(cook,pass.code()); return true; }
                catch (TicketInvalideException e) { return false; }
            }));
            assertEquals(RETIREE, orders.get(student,id).statut());
            assertEquals(StatutTicket.UTILISE, payments.ticket(student,id).statut());
            var daily = new ReportingDAO(db.db).daily(LocalDate.now(clock),clock.getZone());
            assertEquals(new BigDecimal("5.70"), daily.total());
            assertEquals(1, daily.meilleuresVentes().size());
            var next = orders.place(student,cart);
            var later = new OrderService(tx, stock, Clock.offset(clock,Duration.ofMinutes(16)), Discounts::forCode, listener);
            later.expire();
            later.expire();
            assertEquals(ANNULEE,orders.get(student,next.id()).statut());
            assertStock(stock, manager, 3);
        }
    }
    private static void assertStock(InventoryService stock, Actor manager, int quantity) {
        Supply oranges = stock.list(manager,false).stream().filter(s -> s.ingredientId()==5).findFirst().orElseThrow();
        assertEquals(0, oranges.quantite().compareTo(BigDecimal.valueOf(quantity)));
    }
}
