package com.restocampus.console;

import com.restocampus.controllers.OrderController;
import com.restocampus.dto.Inputs.Charge;
import com.restocampus.dto.Views.Order;
import com.restocampus.dto.Views.Payment;
import com.restocampus.enums.ModePaiement;
import java.nio.charset.StandardCharsets;
import java.util.List;

final class PaiementConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final OrderController controller;

    PaiementConsole(ConsoleUtils input, AuthConsole auth, OrderController controller) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
    }

    void pay() {
        long id = input.id("N° commande");
        Order order = controller.get(auth.actor(), id);
        int choice = input.menu("Paiement simulé de " + order.total() + " MAD", "Retour",
                "Application", "Terminal de paiement", "Espèces");
        ModePaiement mode;
        switch (choice) {
            case 1 -> mode = ModePaiement.APPLICATION;
            case 2 -> mode = ModePaiement.TPE;
            case 3 -> mode = ModePaiement.CASH;
            default -> { return; }
        }
        display(controller.pay(auth.actor(), new Charge(id, mode)));
        System.out.println("Votre ticket est disponible dans le menu client.");
    }

    void receipt() {
        long id = input.id("N° commande payée");
        byte[] receipt = controller.receipt(auth.actor(), id);
        System.out.println(new String(receipt, StandardCharsets.UTF_8));
    }

    void list() {
        List<Payment> payments = controller.list(auth.actor());
        if (payments.isEmpty()) System.out.println("Aucun paiement.");
        payments.forEach(this::display);
    }

    private void display(Payment payment) {
        System.out.printf("Paiement #%d  Commande #%d  %s  %s MAD  %s  %s%n",
                payment.id(), payment.commandeId(), payment.mode(), payment.montant(), payment.statut(), payment.date());
    }
}
