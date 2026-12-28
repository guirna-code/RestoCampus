package com.restocampus.services;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.*;
import com.restocampus.exceptions.*;
import com.restocampus.models.*;
import com.restocampus.repositories.PersonneRepository;
import com.restocampus.repositories.ReportingRepository;
import com.restocampus.support.TestDatabase;
import com.restocampus.utils.TicketQr;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static com.restocampus.enums.Role.*;
import static com.restocampus.enums.StatutCommande.*;

class WorkflowTest {
    @Test void simulatedLimitsAndQr() throws Exception {
        var c = new Commande(new Client("A","a@u.edu","unused"), new Restaurant("Cafe","A"), Instant.now());
        c.ajouter(new Produit("Menu", BigDecimal.valueOf(1200), new Categorie("A")));
        assertFalse(PaymentService.accepts(ModePaiement.APPLICATION, c.getTotal()));
        assertFalse(PaymentService.accepts(ModePaiement.CASH, c.getTotal()));
        assertTrue(PaymentService.accepts(ModePaiement.TPE, c.getTotal()));
        assertTrue(PaymentService.accepts(ModePaiement.APPLICATION, new BigDecimal("500.00")));
        assertFalse(PaymentService.accepts(ModePaiement.APPLICATION, new BigDecimal("500.01")));
        assertTrue(PaymentService.accepts(ModePaiement.CASH, new BigDecimal("1000.00")));
        assertTrue(PaymentService.accepts(ModePaiement.TPE, new BigDecimal("2000.00")));
        assertFalse(PaymentService.accepts(ModePaiement.TPE, new BigDecimal("2000.01")));
        byte[] png = TicketQr.png("0123456789abcdefghijklmnopqrstuv");
        assertArrayEquals(new byte[]{-119,80,78,71,13,10,26,10}, Arrays.copyOf(png,8));
        var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        var bits = new StringBuilder();
        for (int y = 0; y < 25; y++) for (int x = 0; x < 25; x++)
            bits.append((image.getRGB(54 + 12*x,54 + 12*y) & 255) == 0 ? '1' : '0');
        var hash = java.security.MessageDigest.getInstance("SHA-256");
        // Matrice de référence indépendante pour un QR version 2-L, masque 0.
        assertEquals("980a296f08d8d523fe26b2c2492ad0052c17adc0fa4766dd1c61a02c6d57a26c",
                HexFormat.of().formatHex(hash.digest(bits.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII))));
        assertThrows(IllegalArgumentException.class, () -> TicketQr.png("short"));
        assertEquals(StatutTicket.EXPIRE, new Ticket(c, "code", Instant.EPOCH).statut(Instant.EPOCH));
    }
    private static Actor create(Transactions tx, Personne p) {
        return tx.run(connection -> {
            new PersonneRepository(connection).save(p);
            return new Actor(p.getId(), p.getRole(), p instanceof Cuisinier cook && cook.isDistribution());
        });
    }
    private static long wins(Callable<Boolean> action) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            // Les deux requêtes partent ensemble pour tester le verrou de la commande.
            CyclicBarrier start = new CyclicBarrier(2);
            Callable<Boolean> request = () -> {
                start.await(10, TimeUnit.SECONDS);
                return action.call();
            };
            long total = 0;
            for (Future<Boolean> attempt : pool.invokeAll(List.of(request, request), 60, TimeUnit.SECONDS)) {
                if (attempt.get()) total++;
            }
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
            var orders = new OrderService(tx, stock, clock);
            var payments = new PaymentService(tx, clock, orders);
            stock.move(manager, new Movement(oranges(stock, manager).ingredientId(), BigDecimal.valueOf(-24), null));
            var menu = new CatalogService(tx, clock).menus(manager, LocalDate.now(clock)).getFirst();
            var juice = menu.produits().stream().filter(p -> p.nom().equals("Jus d'orange frais")).findFirst().orElseThrow();
            var cart = new OrderData(menu.id(), List.of(new Line(juice.id(), 1)), null);
            var outcomes = StudentSimulation.placeFive(orders, students, cart);
            assertEquals(3L, outcomes.stream().filter(StudentSimulation.Attempt::stockFailed).count());
            var reserved = outcomes.stream().flatMap(a -> a.order().stream()).toList();
            assertEquals(2, reserved.size());
            assertEquals(2, orders.list(manager,0,10).items().size());
            assertStock(stock, manager, 0);
            long id = reserved.getFirst().id();
            var student = new Actor(reserved.getFirst().clientId(), CLIENT, false);
            var otherStudent = new Actor(reserved.getLast().clientId(), CLIENT, false);
            assertThrows(AccesRefuseException.class, () -> orders.get(otherStudent, id));
            assertThrows(AccesRefuseException.class, () -> orders.cancel(otherStudent, id));
            assertThrows(AccesRefuseException.class, () -> payments.pay(otherStudent, new Charge(id, ModePaiement.CASH)));
            assertEquals(1, orders.list(student, 0, 10).items().size());
            assertTrue(orders.list(chef, 0, 10).items().isEmpty());
            assertEquals(1, wins(() -> {
                try { orders.cancel(manager, reserved.getLast().id()); return true; }
                catch (IllegalStateException alreadyCancelled) { return false; }
            }));
            assertThrows(IllegalStateException.class, () -> orders.cancel(manager, reserved.getLast().id()));
            assertStock(stock, manager, 3);
            assertEquals(1, wins(() -> {
                try { payments.pay(student, new Charge(id, ModePaiement.APPLICATION)); return true; }
                catch (PaiementException e) { return false; }
            }));
            assertEquals(1, payments.list(manager).size());
            assertEquals(new BigDecimal("5.70"), payments.payment(student, id).montant());
            assertThrows(AccesRefuseException.class, () -> payments.payment(otherStudent, id));
            assertThrows(AccesRefuseException.class, () -> payments.ticket(otherStudent, id));
            assertEquals(1, orders.list(chef,0,10).items().size());
            assertTrue(orders.list(cook, 0, 10).items().isEmpty());
            assertThrows(IllegalStateException.class, () -> orders.cancel(student, id));
            var pass = payments.ticket(student,id);
            assertEquals(32, pass.code().length());
            assertThrows(AccesRefuseException.class, () -> payments.validate(student,pass.code()));
            Actor noDistribution = new Actor(cook.id(), CUISINIER, false);
            assertThrows(AccesRefuseException.class, () -> payments.validate(noDistribution, pass.code()));
            assertThrows(IllegalStateException.class, () -> payments.validate(cook,pass.code()));
            orders.assign(chef,id,new Assignment(cook.id(), 6));
            assertEquals(6, orders.list(cook, 0, 10).items().getFirst().priorite());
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
            var daily = new ReportingRepository(tx).daily(LocalDate.now(clock),clock.getZone());
            assertEquals(new BigDecimal("5.70"), daily.total());
            assertEquals(1, daily.meilleuresVentes().size());
            assertEquals(1, new SearchService(tx).recent(manager, clock.getZone()).meilleuresVentes().get(juice.nom()));
            var next = orders.place(student,cart);
            Clock advanced = Clock.offset(clock, Duration.ofMinutes(16));
            var later = new OrderService(tx, stock, advanced);
            later.expire();
            later.expire();
            assertEquals(ANNULEE,orders.get(student,next.id()).statut());
            assertStock(stock, manager, 3);

            // Même sans tâche périodique, un paiement hors délai restitue le stock.
            var unpaid = orders.place(student, cart);
            var latePayment = new PaymentService(tx, advanced, later);
            assertThrows(PaiementException.class, () -> latePayment.pay(student, new Charge(unpaid.id(), ModePaiement.CASH)));
            assertEquals(ANNULEE, orders.get(student, unpaid.id()).statut());
            assertEquals(1, payments.list(manager).size());
            assertStock(stock, manager, 3);
        }
    }

    private static Supply oranges(InventoryService stock, Actor manager) {
        return stock.list(manager, false).stream().filter(s -> s.nom().equals("Orange")).findFirst().orElseThrow();
    }

    private static void assertStock(InventoryService stock, Actor manager, int quantity) {
        assertEquals(0, oranges(stock, manager).quantite().compareTo(BigDecimal.valueOf(quantity)));
    }

    @EnabledIfEnvironmentVariable(named="RESTO_TEST_DB_URL", matches=".+")
    @Test void ordersKeepTheirPricesAndOriginalReservations() throws Exception {
        try (var db = new TestDatabase()) {
            Clock clock = Clock.systemDefaultZone();
            Actor manager = create(db.tx, new Manager("M", "m@u.edu", "unused"));
            Actor client = create(db.tx, new Client("A", "a@u.edu", "unused"));
            var stock = new InventoryService(db.tx, clock);
            var orders = new OrderService(db.tx, stock, clock);
            var catalog = new CatalogService(db.tx, clock);
            DailyMenu menu = catalog.menus(client, LocalDate.now(clock)).getFirst();
            Product juice = menu.produits().stream().filter(p -> p.nom().equals("Jus d'orange frais"))
                    .findFirst().orElseThrow();
            Supply orange = oranges(stock, manager);

            // La rupture d'un ingrédient doit annuler les réservations déjà effectuées.
            Product salad = menu.produits().stream().filter(p -> p.nom().startsWith("Salade")).findFirst().orElseThrow();
            var tooMuch = new OrderData(menu.id(), List.of(new Line(salad.id(), 1), new Line(juice.id(), 11)), null);
            List<Supply> before = stock.list(manager, false);
            assertThrows(StockInsuffisantException.class, () -> orders.place(client, tooMuch));
            assertTrue(orders.list(client, 0, 10).items().isEmpty());
            assertEquals(before, stock.list(manager, false));

            var cart = new OrderData(menu.id(), List.of(new Line(juice.id(), 2)), "CAMPUS10");
            Order reservation = orders.place(client, cart);
            assertStock(stock, manager, 24);
            catalog.saveProduct(manager, juice.id(),
                    new ProductData("Nouveau jus", BigDecimal.TEN, juice.categorieId(), false));
            catalog.recipe(manager, juice.id(),
                    new RecipeData("Presser", List.of(new Component(orange.ingredientId(), BigDecimal.ONE))));
            Order history = orders.get(client, reservation.id());
            assertEquals(reservation.lignes(), history.lignes());
            assertEquals(new BigDecimal("10.80"), history.total());
            orders.cancel(client, reservation.id());
            assertStock(stock, manager, 30);
        }
    }
}
