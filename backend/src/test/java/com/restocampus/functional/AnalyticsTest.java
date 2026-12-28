package com.restocampus.functional;

import com.restocampus.model.*;
import com.restocampus.enums.*;
import com.restocampus.exception.ValidationException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnalyticsTest {
    private final Instant now = Instant.parse("2025-12-03T18:00:00Z");
    private final Client client = new Client("Test", "test@example.org", "unused");
    private Commande meal(Instant date) {
        Commande order = new Commande(client, new Restaurant("R", "Campus"), date);
        order.ajouter(new Produit("Salade", new BigDecimal("8.50"), new Categorie("Midi")), 2);
        return order;
    }
    @Test void discountsAndStreamGrouping() {
        Commande c = meal(now);
        assertEquals(new BigDecimal("0.85"), Discounts.forCode(null).calculer(c));
        assertThrows(ValidationException.class, () -> Discounts.forCode("FREE"));
        c.confirmer(Discounts.forCode("CAMPUS10").calculer(c));
        c.payer(now);
        Paiement paid = new Paiement(c, ModePaiement.TPE, now, "ticket");
        var stats = Analytics.summarize(List.of(paid), ZoneOffset.UTC);
        assertEquals(new BigDecimal("15.30"), stats.moyenne());
        assertEquals(stats.total(), stats.parJour().get("2025-12-03"));
        assertEquals(stats.total(), stats.parMode().get(ModePaiement.TPE));
        assertEquals(2, stats.meilleuresVentes().get("Salade"));
        assertEquals(1L, stats.parStatut().get(StatutCommande.PAYEE));
        assertEquals(BigDecimal.ZERO, Analytics.summarize(List.of(), ZoneOffset.UTC).moyenne());
    }
    @Test void priorityAndLifecycle() {
        var first = meal(now);
        var second = meal(now.plusSeconds(1));
        var cook = new Cuisinier("A", "a@example.org", "unused");
        for (var c : List.of(first, second)) {
            assertThrows(IllegalStateException.class, c::commencer);
            c.confirmer(BigDecimal.ZERO);
            c.payer(now.plusSeconds(2));
            assertThrows(IllegalStateException.class, c::annuler);
            c.affecter(cook, 3);
        }
        for (var order : List.of(Analytics.PRIORITY, Analytics.BY_PRIORITY)) {
            assertTrue(order.compare(first, second) < 0);
            second.affecter(cook, 8);
            assertSame(second, List.of(first, second).stream().sorted(order).findFirst().orElseThrow());
            second.affecter(cook, 3);
        }
        first.commencer();
        first.terminer();
        assertThrows(IllegalStateException.class, first::retirer);
        first.valider();
        first.retirer();
        assertEquals(StatutCommande.RETIREE, first.getStatut());
    }
    @Test void wildcardDestination() {
        List<Personne> target = new ArrayList<>();
        People.collectStudents(People.active(List.of(client, new Chef("A", "a@example.org", "unused"))), target);
        assertEquals(List.of(client), target);
    }
}
