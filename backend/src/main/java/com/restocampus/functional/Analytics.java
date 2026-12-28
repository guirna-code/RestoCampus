package com.restocampus.functional;

import com.restocampus.enums.*;
import com.restocampus.model.*;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static java.util.stream.Collectors.*;

public final class Analytics {
    private Analytics() {}

    public static final Comparator<Commande> PRIORITY = new Comparator<>() {
        @Override public int compare(Commande a, Commande b) {
            int rank = Integer.compare(b.getPriorite(), a.getPriorite());
            return rank != 0 ? rank : a.getDate().compareTo(b.getDate());
        }
    };
    public static final Comparator<Commande> BY_PRIORITY =
            Comparator.comparingInt(Commande::getPriorite).reversed().thenComparing(Commande::getDate);

    public record Overview(BigDecimal total, BigDecimal moyenne, long nombre, Map<StatutCommande,Long> parStatut,
                           Map<String, BigDecimal> parJour, Map<ModePaiement,BigDecimal> parMode,
                           Map<String,Integer> meilleuresVentes) {}

    // Only for the bounded list of recent payments. Full reports run through SQL.
    public static Overview summarize(List<Paiement> payments, ZoneId zone) {
        var groups = payments.stream().collect(partitioningBy(p -> p.getStatut() == StatutPaiement.ACCEPTE));
        var sales = groups.get(true);
        BigDecimal total = sales.stream().map(Paiement::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
        long count = sales.stream().count();
        BigDecimal average = count == 0 ? BigDecimal.ZERO : total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        var orders = sales.stream().map(Paiement::getCommande).toList();
        var statuses = orders.stream().collect(groupingBy(Commande::getStatut, counting()));
        var money = Collectors.reducing(BigDecimal.ZERO, Paiement::getMontant, BigDecimal::add);
        var days = sales.stream().collect(groupingBy(p -> p.getDate().atZone(zone).toLocalDate().toString(),
                TreeMap::new, money));
        var methods = sales.stream().collect(groupingBy(Paiement::getMode, money));
        var top = orders.stream().flatMap(c -> c.getLignes().stream())
                .collect(groupingBy(LigneCommande::getNom, summingInt(LigneCommande::getQuantite)))
                .entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey())).limit(10)
                .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, Integer::sum, LinkedHashMap::new));
        return new Overview(total, average, count, statuses, days, methods, top);
    }
}
