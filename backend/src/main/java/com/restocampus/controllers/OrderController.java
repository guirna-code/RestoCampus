package com.restocampus.controllers;

import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.dto.PageResponse;
import com.restocampus.enums.StatutCommande;
import com.restocampus.controllers.Router.Download;
import com.restocampus.services.*;
import com.restocampus.utils.TicketQr;
import java.util.List;
import static com.restocampus.enums.Role.*;

public final class OrderController {
    private final OrderService orders;
    private final PaymentService payments;
    private final FileService files;

    public OrderController(OrderService orders, PaymentService payments, FileService files) {
        this.orders = orders;
        this.payments = payments;
        this.files = files;
    }

    public Order place(Actor actor, OrderData data) {
        return orders.place(actor, data);
    }

    public PageResponse<Order> list(Actor actor, int page, int size) {
        return orders.list(actor, page, size);
    }

    public Order get(Actor actor, long id) {
        return orders.get(actor, id);
    }

    public Order assign(Actor actor, long id, Assignment assignment) {
        return orders.assign(actor, id, assignment);
    }

    public Order status(Actor actor, long id, StatutCommande next) {
        return orders.status(actor, id, next);
    }

    public Order approve(Actor actor, long id) {
        return orders.approve(actor, id);
    }

    public Order cancel(Actor actor, long id) {
        return orders.cancel(actor, id);
    }

    public Payment pay(Actor actor, Charge charge) {
        return payments.pay(actor, charge);
    }

    public List<Payment> list(Actor actor) {
        return payments.list(actor);
    }

    public Payment payment(Actor actor, long id) {
        return payments.payment(actor, id);
    }

    public Pass ticket(Actor actor, long id) {
        return payments.ticket(actor, id);
    }

    public Order validate(Actor actor, String code) {
        return payments.validate(actor, code);
    }

    public byte[] receipt(Actor actor, long orderId) {
        return files.receipt(get(actor, orderId), payment(actor, orderId));
    }

    public byte[] qr(Actor actor, long orderId) {
        return TicketQr.png(ticket(actor, orderId).code());
    }

    void routes(Router r) {
        r.on("POST", "/commandes", 201, q -> place(q.actor(), q.body(OrderData.class)), CLIENT);
        r.on("GET", "/commandes", 200, q -> list(q.actor(), q.number("page", 0), q.number("size", 50)));
        r.on("GET", "/commandes/{id}", 200, q -> get(q.actor(), q.id()));
        r.on("POST", "/commandes/{id}/annulation", 200, q -> cancel(q.actor(), q.id()), CLIENT, MANAGER);
        r.on("POST", "/commandes/{id}/affectation", 200, q -> assign(q.actor(), q.id(), q.body(Assignment.class)), CHEF);
        r.on("PATCH", "/commandes/{id}/statut", 200, q -> status(q.actor(), q.id(), q.body(Status.class).statut()), CUISINIER);
        r.on("POST", "/commandes/{id}/validation", 200, q -> approve(q.actor(), q.id()), CHEF);
        r.on("GET", "/commandes/{id}/recu", 200, q -> new Download("recu-"+q.id()+".txt", "text/plain; charset=utf-8",
                receipt(q.actor(), q.id())), CLIENT);
        r.on("POST", "/paiements", 201, q -> pay(q.actor(), q.body(Charge.class)), CLIENT);
        r.on("GET", "/paiements", 200, q -> list(q.actor()), MANAGER);
        r.on("GET", "/tickets/{id}", 200, q -> ticket(q.actor(), q.id()), CLIENT);
        r.on("GET", "/tickets/{id}/qr", 200, q -> new Download("ticket-"+q.id()+".png", "image/png",
                qr(q.actor(), q.id())), CLIENT);
        r.on("POST", "/tickets/validation", 200, q -> validate(q.actor(), q.body(Scan.class).code()), CHEF, CUISINIER);
    }
}
