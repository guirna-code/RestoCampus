package com.restocampus.console;

import com.restocampus.controllers.OrderController;
import com.restocampus.dto.Inputs.Assignment;
import com.restocampus.dto.Inputs.Line;
import com.restocampus.dto.Inputs.OrderData;
import com.restocampus.dto.Views.Item;
import com.restocampus.dto.Views.Order;
import com.restocampus.enums.StatutCommande;
import java.util.ArrayList;
import java.util.List;

final class CommandeConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final OrderController controller;
    private final MenuConsole menus;

    CommandeConsole(ConsoleUtils input, AuthConsole auth, OrderController controller, MenuConsole menus) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
        this.menus = menus;
    }

    void place() {
        if (!menus.display(input.today())) return;
        long menuId = input.id("N° du menu du jour");
        List<Line> cart = new ArrayList<>();
        do {
            long productId = input.id("N° du produit");
            int quantity = input.number("Quantité", 1, 100);
            cart.add(new Line(productId, quantity));
        } while (cart.size() < 50 && input.confirm("Ajouter un autre produit ?"));
        String promo = input.text("Code promo (facultatif)");
        if (input.confirm("Confirmer la réservation ?")) {
            OrderData data = new OrderData(menuId, cart, promo);
            display(controller.place(auth.actor(), data));
        }
    }

    void list() {
        int page = 0;
        int size = 10;
        while (true) {
            List<Order> orders = controller.list(auth.actor(), page, size).items();
            if (orders.isEmpty()) {
                System.out.println("Aucune commande sur cette page.");
                return;
            }
            System.out.println("N°      Statut                  Total (MAD)   Priorité   Cuisinier   Validation");
            for (Order order : orders) {
                System.out.printf("%-7d %-23s %-13s %-10d %-11s %s%n", order.id(), order.statut(),
                        order.total(), order.priorite(), order.cuisinierId() == null ? "-" : order.cuisinierId(),
                        order.validee() ? "oui" : "non");
            }
            if (orders.size() < size || page == 100000 || !input.confirm("Page suivante ?")) return;
            page++;
        }
    }

    void details() {
        long id = input.id("N° commande");
        display(controller.get(auth.actor(), id));
    }

    void cancel() {
        long id = input.id("N° commande");
        if (input.confirm("Annuler la commande #" + id + " ?")) {
            display(controller.cancel(auth.actor(), id));
        }
    }

    void assign() {
        long id = input.id("N° commande payée");
        auth.cooks();
        long cook = input.id("N° cuisinier");
        int priority = input.number("Priorité (0 à 9)", 0, 9);
        display(controller.assign(auth.actor(), id, new Assignment(cook, priority)));
    }

    void changeStatus(StatutCommande status) {
        long id = input.id("N° commande");
        display(controller.status(auth.actor(), id, status));
    }

    void approve() {
        long id = input.id("N° commande prête");
        display(controller.approve(auth.actor(), id));
    }

    private void display(Order order) {
        System.out.printf("Commande #%d  Restaurant #%d  %s  %s%n",
                order.id(), order.restaurantId(), order.date(), order.statut());
        for (Item item : order.lignes()) {
            System.out.printf("  %d x %s (#%d) à %s MAD%n", item.quantite(), item.nom(), item.produitId(), item.prix());
        }
        System.out.println("Total après remise : " + order.total() + " MAD");
        if (order.statut() == StatutCommande.EN_ATTENTE_PAIEMENT) {
            System.out.println("À payer avant le " + order.expiration());
        }
        if (order.cuisinierId() != null) {
            System.out.printf("Cuisinier #%d  Priorité %d%n", order.cuisinierId(), order.priorite());
        }
        if (order.validee()) System.out.println("Préparation validée par le chef.");
    }
}
