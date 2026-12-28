package com.restocampus.console;

import com.restocampus.controllers.OrderController;
import com.restocampus.dto.Views.Order;
import com.restocampus.dto.Views.Pass;
import com.restocampus.enums.StatutTicket;

final class TicketConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final OrderController controller;

    TicketConsole(ConsoleUtils input, AuthConsole auth, OrderController controller) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
    }

    void show() {
        long id = input.id("N° commande payée");
        Pass ticket = controller.ticket(auth.actor(), id);
        System.out.printf("Ticket #%d  %s  Expiration %s%n", ticket.commandeId(), ticket.statut(), ticket.expiration());
        if (ticket.statut() == StatutTicket.VALIDE) {
            System.out.println("Code à présenter lors du retrait : " + ticket.code());
        }
    }

    void validate() {
        String code = input.text("Code du ticket");
        Order order = controller.validate(auth.actor(), code);
        System.out.println("Commande #" + order.id() + " retirée.");
    }
}
