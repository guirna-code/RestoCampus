package com.restocampus.services;

import com.restocampus.dto.Views.Overview;
import com.restocampus.enums.*;
import com.restocampus.models.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.*;

public final class Analytics {
    private Analytics() {}

    public static final Comparator<Commande> BY_PRIORITY =
            Comparator.comparingInt(Commande::getPriorite).reversed().thenComparing(Commande::getDate);

    // Les statistiques récentes ne prennent en compte que les paiements acceptés.
    public static Overview summarize(List<Paiement> payments, ZoneId zone) {
        BigDecimal total = BigDecimal.ZERO;
        long count = 0;
        Map<StatutCommande, Long> statuses = new EnumMap<>(StatutCommande.class);
        Map<String, BigDecimal> days = new TreeMap<>();
        Map<ModePaiement, BigDecimal> modes = new EnumMap<>(ModePaiement.class);
        Map<String, Integer> sales = new HashMap<>();

        for (Paiement payment : payments) {
            if (payment.getStatut() != StatutPaiement.ACCEPTE) continue;

            count++;
            total = total.add(payment.getMontant());
            String day = payment.getDate().atZone(zone).toLocalDate().toString();
            days.merge(day, payment.getMontant(), BigDecimal::add);
            modes.merge(payment.getMode(), payment.getMontant(), BigDecimal::add);

            Commande order = payment.getCommande();
            statuses.merge(order.getStatut(), 1L, Long::sum);
            for (LigneCommande item : order.getLignes()) {
                sales.merge(item.getNom(), item.getQuantite(), Integer::sum);
            }
        }

        BigDecimal average = BigDecimal.ZERO;
        if (count > 0) {
            average = total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        }
        return new Overview(total, average, count, statuses, days, modes, bestSellers(sales));
    }

    private static Map<String, Integer> bestSellers(Map<String, Integer> sales) {
        // En cas d'égalité, afficher les produits par ordre alphabétique.
        List<String> names = new ArrayList<>(sales.keySet());
        names.sort(Comparator.<String>comparingInt(sales::get).reversed().thenComparing(String::compareTo));
        Map<String, Integer> top = new LinkedHashMap<>();
        for (String name : names) {
            if (top.size() == 10) break;
            top.put(name, sales.get(name));
        }
        return top;
    }
}
