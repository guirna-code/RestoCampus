package com.restocampus.services;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.Charge;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.*;
import com.restocampus.exceptions.*;
import com.restocampus.models.Commande;
import com.restocampus.models.Paiement;
import com.restocampus.models.Ticket;
import com.restocampus.repositories.CommandeRepository;
import com.restocampus.repositories.PaiementRepository;
import com.restocampus.utils.ViewsMapper;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static com.restocampus.enums.Role.*;
import static com.restocampus.utils.Check.that;

public final class PaymentService {
    private final Transactions transactions;
    private final Clock clock;
    private final OrderService orders;
    private final SecureRandom random = new SecureRandom();

    public PaymentService(Transactions transactions, Clock clock, OrderService orders) {
        this.transactions = transactions;
        this.clock = clock;
        this.orders = orders;
    }

    // Simulation pédagogique, avec un plafond en MAD pour chaque mode.
    static boolean accepts(ModePaiement mode, BigDecimal amount) {
        int limit = switch (mode) {
            case APPLICATION -> 500;
            case CASH -> 1000;
            case TPE -> 2000;
        };
        return amount.signum() > 0 && amount.compareTo(BigDecimal.valueOf(limit)) <= 0;
    }

    public Payment pay(Actor actor, Charge charge) {
        actor.require(CLIENT);
        that(charge != null && charge.mode() != null && charge.commandeId() > 0);
        Payment result = transactions.run(connection -> {
            Commande order = new CommandeRepository(connection).locked(charge.commandeId());
            actor.owner(order.getClient().getId());
            if (order.getStatut() != StatutCommande.EN_ATTENTE_PAIEMENT) {
                throw new PaiementException();
            }
            Instant now = clock.instant();
            if (!now.isBefore(order.getExpiration())) {
                orders.cancel(connection, order);
                // Valider la remise en stock avant de signaler l'expiration.
                return null;
            }
            if (!accepts(charge.mode(), order.getTotal())) {
                throw new PaiementException("Plafond simulé dépassé");
            }

            order.payer(now);
            String reference = "SIM-" + charge.mode() + "-" + UUID.randomUUID();
            Paiement payment = new Paiement(order, charge.mode(), now, reference);
            PaiementRepository repository = new PaiementRepository(connection);
            repository.save(payment);
            repository.saveTicket(new Ticket(order, generateCode(), now.plus(Duration.ofHours(8))));
            orders.saveChange(connection, order);
            return ViewsMapper.payment(payment);
        });
        if (result == null) throw new PaiementException("Réservation expirée");
        return result;
    }

    private String generateCode() {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public List<Payment> list(Actor actor) {
        actor.require(MANAGER);
        return transactions.run(connection -> new PaiementRepository(connection).recent()
                .stream().map(ViewsMapper::payment).toList());
    }

    public Payment payment(Actor actor, long id) {
        actor.require(CLIENT);
        return transactions.run(connection -> {
            Paiement payment = new PaiementRepository(connection).payment(id).orElseThrow();
            actor.owner(payment.getCommande().getClient().getId());
            return ViewsMapper.payment(payment);
        });
    }

    public Pass ticket(Actor actor, long id) {
        actor.require(CLIENT);
        return transactions.run(connection -> {
            Commande order = new CommandeRepository(connection).findById(id).orElseThrow();
            Ticket ticket = new PaiementRepository(connection).ticket(order).orElseThrow();
            actor.owner(order.getClient().getId());
            return new Pass(id, ticket.getCode(), ticket.getExpiration().toString(), ticket.statut(clock.instant()));
        });
    }

    public Order validate(Actor actor, String code) {
        if (actor.role() != CHEF && !(actor.role() == CUISINIER && actor.distribution())) {
            throw new AccesRefuseException();
        }
        that(code != null && code.matches("[A-Za-z0-9_-]{32}"));
        return transactions.run(connection -> {
            PaiementRepository repository = new PaiementRepository(connection);
            long id = repository.orderForCode(code).orElseThrow(TicketInvalideException::new);
            // Deux scans du même ticket prennent le même verrou avant de relire son statut.
            Commande order = new CommandeRepository(connection).locked(id);
            Ticket ticket = repository.ticket(order).orElseThrow(TicketInvalideException::new);
            Instant now = clock.instant();
            if (!code.equals(ticket.getCode()) || ticket.statut(now) != StatutTicket.VALIDE) {
                throw new TicketInvalideException();
            }
            ticket.utiliser(now);
            repository.updateTicket(ticket);
            orders.saveChange(connection, order);
            return ViewsMapper.order(order);
        });
    }
}
