package com.restocampus.service;

import com.restocampus.dao.*;
import com.restocampus.dto.Inputs.Charge;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.*;
import com.restocampus.exception.*;
import com.restocampus.factory.PaymentFactory;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.*;
import com.restocampus.observer.OrderListener;
import com.restocampus.security.Actor;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;

import static com.restocampus.enums.Role.*;
import static com.restocampus.util.Check.that;

public final class PaymentService {
    private final Transactions tx;
    private final Clock clock;
    private final PaymentFactory factory;
    private final OrderListener listener;
    private final OrderService orders;
    private final SecureRandom random = new SecureRandom();

    public PaymentService(Transactions tx, Clock clock, PaymentFactory factory, OrderListener listener,
                          OrderService orders) {
        this.tx = tx;
        this.clock = clock;
        this.factory = factory;
        this.listener = listener;
        this.orders = orders;
    }

    public Payment pay(Actor actor, Charge charge) {
        actor.require(CLIENT);
        that(charge.mode() != null && charge.commandeId() > 0);
        Payment result = tx.run(s -> {
            var order = new CommandeDAO(s).locked(charge.commandeId());
            actor.owner(order.getClient().getId());
            if (order.getStatut() != StatutCommande.EN_ATTENTE_PAIEMENT) throw new PaiementException();
            Instant now = clock.instant();
            if (!now.isBefore(order.getExpiration())) {
                orders.cancel(s, order);
                return null; // Commit the release before reporting expiry to the caller.
            }
            var simulation = factory.create(charge.mode()).pay(order);
            if (!simulation.accepted()) throw new PaiementException(simulation.message());
            order.payer(now);
            var paid = new PaiementDAO(s).save(new Paiement(order, charge.mode(), now, simulation.reference()));
            byte[] bytes = new byte[24];
            random.nextBytes(bytes);
            String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            s.persist(new Ticket(order, code, now.plus(Duration.ofHours(8))));
            listener.onChange(s, order);
            return ViewsMapper.payment(paid);
        });
        if (result == null) throw new PaiementException("Réservation expirée");
        return result;
    }

    public List<Payment> list(Actor actor) {
        actor.require(MANAGER);
        return tx.run(s -> new PaiementDAO(s).recent().stream().map(ViewsMapper::payment).toList());
    }
    public Payment payment(Actor actor, long id) {
        actor.require(CLIENT);
        return tx.run(s -> {
            var p = new PaiementDAO(s).payment(id).orElseThrow(NoSuchElementException::new);
            actor.owner(p.getCommande().getClient().getId());
            return ViewsMapper.payment(p);
        });
    }
    public Pass ticket(Actor actor, long id) {
        actor.require(CLIENT);
        return tx.run(s -> {
            var t = new PaiementDAO(s).ticket(id).orElseThrow(NoSuchElementException::new);
            actor.owner(t.getCommande().getClient().getId());
            return new Pass(id, t.getCode(), t.getExpiration().toString(), t.statut(clock.instant()));
        });
    }
    public Order validate(Actor actor, String code) {
        if (actor.role() != CHEF && !(actor.role() == CUISINIER && actor.distribution()))
            throw new AccesRefuseException();
        that(code != null && code.matches("[A-Za-z0-9_-]{32}"));
        return tx.run(s -> {
            var dao = new PaiementDAO(s);
            long id = dao.orderForCode(code).orElseThrow(TicketInvalideException::new);
            // All ticket writes serialize on the same order as payment and preparation.
            var order = new CommandeDAO(s).locked(id);
            var ticket = dao.ticket(id).orElseThrow(TicketInvalideException::new);
            Instant now = clock.instant();
            if (ticket.statut(now) != StatutTicket.VALIDE) throw new TicketInvalideException();
            ticket.utiliser(now);
            listener.onChange(s, order);
            return ViewsMapper.order(order);
        });
    }
}
