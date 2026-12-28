package com.restocampus.services;

import com.restocampus.repositories.PersonneRepository;
import com.restocampus.database.Transactions;
import com.restocampus.dto.Views;
import com.restocampus.enums.Role;
import com.restocampus.exceptions.*;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.Login;
import com.restocampus.models.*;
import com.restocampus.utils.*;
import com.restocampus.dto.Actor;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static com.restocampus.enums.Role.*;
import static com.restocampus.utils.Check.text;
import static com.restocampus.utils.Check.that;

public final class AuthService {
    private static final Pattern EMAIL = Pattern.compile(
            "[a-z0-9_%+'-]+(?:[.][a-z0-9_%+'-]+)*@[a-z0-9-]+(?:[.][a-z0-9-]+)+");
    private final Transactions transactions;
    private final TokenStore tokens;
    private final LoginLimits limits;

    public AuthService(Transactions transactions, Clock clock) {
        this.transactions = transactions;
        tokens = new TokenStore(clock);
        limits = new LoginLimits(clock);
    }

    private static String email(String input) {
        String normalized = text(input, 254).toLowerCase(Locale.ROOT);
        that(EMAIL.matcher(normalized).matches());
        return normalized;
    }

    // Créer le premier manager sans modifier le rôle des comptes existants.
    public void bootstrap(String email, String password) {
        if (email == null && password == null) return;
        String address = email(email);
        that(password != null);
        transactions.run(connection -> {
            if (!new PersonneRepository(connection).hasManager())
                insert(connection, new Manager("Administration", address, Passwords.hash(password)));
            return null;
        });
    }

    public Views.User register(Signup data) {
        that(data != null);
        var client = new Client(text(data.nom()), email(data.email()), Passwords.hash(data.password()));
        return transactions.run(connection -> insert(connection, client));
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
        return transactions.run(connection -> insert(connection, user));
    }

    private static Views.User insert(Connection connection, Personne user) throws SQLException {
        PersonneRepository users = new PersonneRepository(connection);
        if (users.byEmail(user.getEmail()).isPresent())
            throw new ValidationException("Adresse indisponible");
        return ViewsMapper.user(users.save(user));
    }

    public Login login(Credentials data, String ip) {
        that(data != null && data.password() != null && data.password().length() <= 128);
        String address = email(data.email());
        limits.begin(ip, address);
        var account = transactions.run(connection -> new PersonneRepository(connection).byEmail(address));
        // La vérification du mot de passe ne bloque pas une connexion JDBC.
        if (!Passwords.verify(data.password(), account.map(Personne::getPasswordHash).orElse(null)))
            throw new AuthentificationException();
        Personne person = account.orElseThrow(AuthentificationException::new);
        if (!person.isActif()) throw new AuthentificationException();
        String token = tokens.issue(person.getId());
        try {
            // Relire le compte pour détecter une désactivation pendant la vérification.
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
        return transactions.run(connection -> new PersonneRepository(connection).findById(id)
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
        Views.User updated = transactions.run(connection -> {
            PersonneRepository users = new PersonneRepository(connection);
            Personne person = users.require(id);
            String address = data.email() == null ? person.getEmail() : email(data.email());
            if (!person.getEmail().equals(address) && users.byEmail(address).isPresent())
                throw new ValidationException("Adresse indisponible");
            person.modifier(data.nom() == null ? person.getNom() : text(data.nom()), address);
            if (data.actif() != null) person.setActif(data.actif());
            if (data.distribution() != null) {
                if (person instanceof Cuisinier cook) cook.setDistribution(data.distribution());
                else that(!data.distribution());
            }
            users.update(person);
            return ViewsMapper.user(person);
        });
        if (!updated.actif()) tokens.revokeUser(id);
        return updated;
    }

    public List<Views.User> users(Actor actor) {
        actor.require(MANAGER);
        return transactions.run(connection -> new PersonneRepository(connection).people().stream().map(ViewsMapper::user).toList());
    }

    public List<Views.Ref> cooks(Actor actor) {
        actor.require(CHEF, MANAGER);
        return transactions.run(connection -> new PersonneRepository(connection).cooks().stream()
                .map(c -> new Views.Ref(c.getId(), c.getNom(), null)).toList());
    }

    public List<Views.Notice> notifications(Actor actor) {
        return transactions.run(connection -> new PersonneRepository(connection).notifications(actor.id()));
    }
}
