package com.restocampus.service;
//Le service détermine les règles de fonctionnement du restaurant
import com.restocampus.dao.ClientDAO;
import com.restocampus.dao.ReferenceDAO;
import com.restocampus.dao.Transactions;
import com.restocampus.dto.Views;
import com.restocampus.enums.Role;
import com.restocampus.exception.*;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.*;
import com.restocampus.security.*;
import org.hibernate.Session;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static com.restocampus.enums.Role.*;
import static com.restocampus.util.Check.text;
import static com.restocampus.util.Check.that;

public final class AuthService {
    public record Credentials(String email, String password) {
        @Override public String toString() { return "Credentials [redacted]"; }
    }
    public record Signup(String nom, String email, String password) {
        @Override public String toString() { return "Signup [redacted]"; }
    }
    public record NewUser(String nom, String email, String password, Role role, boolean distribution) {
        @Override public String toString() { return "NewUser [redacted]"; }
    }
    public record Edit(String nom, String email, Boolean actif, Boolean distribution) {}
    public record Login(String token, Views.User user) {
        @Override public String toString() { return "Login [redacted]"; }
    }

    private static final Pattern EMAIL = Pattern.compile(
            "[a-z0-9_%+'-]+(?:[.][a-z0-9_%+'-]+)*@[a-z0-9-]+(?:[.][a-z0-9-]+)+");
    private final Transactions tx;
    private final TokenStore tokens;
    private final LoginLimits limits;

    public AuthService(Transactions tx, Clock clock) {
        this.tx = tx;
        tokens = new TokenStore(clock);
        limits = new LoginLimits(clock);
    }

    private static String email(String input) {
        String normalized = text(input, 254).toLowerCase(Locale.ROOT);
        that(EMAIL.matcher(normalized).matches());
        return normalized;
    }

    /** Only insert a manager into an installation without one. Never promote an existing user. */
    public void bootstrap(String email, String password) {
        if (email == null && password == null) return;
        String address = email(email);
        that(password != null);
        tx.run(s -> {
            if (new ReferenceDAO(s).of(Manager.class).findAll().isEmpty())
                insert(s, new Manager("Administration", address, Passwords.hash(password)));
            return null;
        });
    }

    public Views.User register(Signup data) {
        that(data != null);
        var client = new Client(text(data.nom()), email(data.email()), Passwords.hash(data.password()));
        return tx.run(s -> insert(s, client));
    }

    public Views.User create(Actor actor, NewUser data) {
        actor.require(MANAGER);
        that(data != null && data.role() != null && (!data.distribution() || data.role() == CUISINIER));
        String name = text(data.nom());
        String address = email(data.email());
        String hash = Passwords.hash(data.password());
        Personne user = switch (data.role()) {
            case CLIENT -> new Client(name, address, hash);
            case CHEF -> new Chef(name, address, hash);
            case MANAGER -> new Manager(name, address, hash);
            case CUISINIER -> {
                var cook = new Cuisinier(name, address, hash);
                cook.setDistribution(data.distribution());
                yield cook;
            }
        };
        return tx.run(s -> insert(s, user));
    }

    private static Views.User insert(Session session, Personne user) {
        if (new ClientDAO(session).byEmail(user.getEmail()).isPresent())
            throw new ValidationException("Adresse indisponible");
        return ViewsMapper.user(new ReferenceDAO(session).of(Personne.class).save(user));
    }

    public Login login(Credentials data, String ip) {
        that(data != null && data.password() != null && data.password().length() <= 128);
        String address = email(data.email());
        limits.begin(ip, address);
        var account = tx.run(s -> new ClientDAO(s).byEmail(address));
        // Derive the password outside the database transaction so slow checks release the connection.
        if (!Passwords.verify(data.password(), account.map(Personne::getPasswordHash).orElse(null)))
            throw new AuthentificationException();
        Personne person = account.orElseThrow(AuthentificationException::new);
        if (!person.isActif()) throw new AuthentificationException();
        String token = tokens.issue(person.getId());
        try {
            // Detect an account change or deactivation while the password was being verified.
            var current = active(person.getId());
            if (person.getVersion() != current.getVersion()) throw new AuthentificationException();
            limits.success(address);
            return new Login(token, ViewsMapper.user(current));
        } catch (RuntimeException failure) {
            tokens.revoke(token);
            throw failure;
        }
    }

    public Actor authenticate(String token) {
        Personne user = active(tokens.resolve(token));
        return new Actor(user.getId(), user.getRole(), user instanceof Cuisinier c && c.isDistribution());
    }

    private Personne active(long id) {
        return tx.run(s -> new ReferenceDAO(s).of(Personne.class).findById(id)
                .filter(Personne::isActif).orElseThrow(AuthentificationException::new));
    }

    public void logout(String token) { tokens.revoke(token); }

    public Views.User profile(Actor actor) { return ViewsMapper.user(active(actor.id())); }

    public Views.User update(Actor actor, long id, Edit data) {
        that(data != null);
        if (actor.role() != MANAGER) {
            actor.owner(id);
            if (data.actif() != null || data.distribution() != null) throw new AccesRefuseException();
        }
        if (actor.id() == id && Boolean.FALSE.equals(data.actif())) throw new AccesRefuseException();
        Views.User updated = tx.run(s -> {
            Personne person = new ReferenceDAO(s).of(Personne.class).require(id);
            String address = data.email() == null ? person.getEmail() : email(data.email());
            if (!person.getEmail().equals(address) && new ClientDAO(s).byEmail(address).isPresent())
                throw new ValidationException("Adresse indisponible");
            person.modifier(data.nom() == null ? person.getNom() : text(data.nom()), address);
            if (data.actif() != null) person.setActif(data.actif());
            if (data.distribution() != null) {
                if (person instanceof Cuisinier cook) cook.setDistribution(data.distribution());
                else that(!data.distribution());
            }
            return ViewsMapper.user(person);
        });
        if (!updated.actif()) tokens.revokeUser(id);
        return updated;
    }

    public List<Views.User> users(Actor actor) {
        actor.require(MANAGER);
        return tx.run(s -> new ReferenceDAO(s).people().stream().map(ViewsMapper::user).toList());
    }

    public List<Views.Ref> cooks(Actor actor) {
        actor.require(CHEF, MANAGER);
        return tx.run(s -> new ClientDAO(s).cooks().stream()
                .map(c -> new Views.Ref(c.getId(), c.getNom(), null)).toList());
    }

    public List<Views.Notice> notifications(Actor actor) {
        return tx.run(s -> new ClientDAO(s).notifications(actor.id()).stream()
                .map(n -> new Views.Notice(n.getId(), n.getMessage(), n.getDate().toString())).toList());
    }
}
