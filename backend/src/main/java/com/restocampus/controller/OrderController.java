package com.restocampus.controller;

import com.restocampus.dto.Inputs.*;
import com.restocampus.file.FileService;
import com.restocampus.server.Router;
import com.restocampus.server.Router.Download;
import com.restocampus.service.*;
import com.restocampus.util.TicketQr;
import static com.restocampus.enums.Role.*;

public final class OrderController {
    public OrderController(Router r, OrderService orders, PaymentService payments, FileService files) {
        r.on("POST", "/commandes", 201, q -> orders.place(q.actor(),q.body(OrderData.class)), CLIENT);
        r.on("GET", "/commandes", 200, q -> orders.list(q.actor(),q.number("page",0),q.number("size",50)));
        r.on("GET", "/commandes/{id}", 200, q -> orders.get(q.actor(),q.id()));
        r.on("POST", "/commandes/{id}/annulation", 200, q -> orders.cancel(q.actor(),q.id()), CLIENT, MANAGER);
        r.on("POST", "/commandes/{id}/affectation", 200, q -> orders.assign(q.actor(),q.id(),q.body(Assignment.class)), CHEF);
        r.on("PATCH", "/commandes/{id}/statut", 200, q -> orders.status(q.actor(),q.id(),q.body(Status.class).statut()), CUISINIER);
        r.on("POST", "/commandes/{id}/validation", 200, q -> orders.approve(q.actor(),q.id()), CHEF);
        r.on("GET", "/commandes/{id}/recu", 200, q -> new Download("recu-"+q.id()+".txt","text/plain; charset=utf-8",
                files.receipt(orders.get(q.actor(),q.id()),payments.payment(q.actor(),q.id()))), CLIENT);
        r.on("POST", "/paiements", 201, q -> payments.pay(q.actor(),q.body(Charge.class)), CLIENT);
        r.on("GET", "/paiements", 200, q -> payments.list(q.actor()), MANAGER);
        r.on("GET", "/tickets/{id}", 200, q -> payments.ticket(q.actor(),q.id()), CLIENT);
        r.on("GET", "/tickets/{id}/qr", 200, q -> new Download("ticket-"+q.id()+".png","image/png",
                TicketQr.png(payments.ticket(q.actor(),q.id()).code())), CLIENT);
        r.on("POST", "/tickets/validation", 200, q -> payments.validate(q.actor(),q.body(Scan.class).code()), CHEF, CUISINIER);
    }
}
