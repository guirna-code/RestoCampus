package com.restocampus.controllers;

import com.restocampus.dto.Actor;
import com.restocampus.dto.Views;
import com.restocampus.dto.Views.Login;
import com.restocampus.services.AuthService;
import com.restocampus.dto.Inputs.*;
import java.util.List;
import java.util.Map;
import static com.restocampus.enums.Role.*;

public final class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    public Views.User register(Signup data) {
        return auth.register(data);
    }

    public Views.User create(Actor actor, NewUser data) {
        return auth.create(actor, data);
    }

    public Login login(Credentials data, String ip) {
        return auth.login(data, ip);
    }

    public Actor authenticate(String token) {
        return auth.authenticate(token);
    }

    public void logout(String token) {
        auth.logout(token);
    }

    public Views.User profile(Actor actor) {
        return auth.profile(actor);
    }

    public Views.User update(Actor actor, long id, Edit data) {
        return auth.update(actor, id, data);
    }

    public List<Views.User> users(Actor actor) {
        return auth.users(actor);
    }

    public List<Views.Ref> cooks(Actor actor) {
        return auth.cooks(actor);
    }

    public List<Views.Notice> notifications(Actor actor) {
        return auth.notifications(actor);
    }

    void routes(Router r) {
        r.open("GET", "/health", 200, q -> Map.of("status", "UP"));
        r.open("POST", "/auth/register", 201, q -> register(q.body(Signup.class)));
        r.open("POST", "/auth/login", 200, q -> login(q.body(Credentials.class), q.ip()));
        r.on("POST", "/auth/logout", 200, q -> {
            logout(q.token());
            return true;
        });
        r.on("GET", "/profil", 200, q -> profile(q.actor()));
        r.on("PUT", "/profil", 200, q -> update(q.actor(), q.actor().id(), q.body(Edit.class)));
        r.on("GET", "/utilisateurs", 200, q -> users(q.actor()), MANAGER);
        r.on("POST", "/utilisateurs", 201, q -> create(q.actor(), q.body(NewUser.class)), MANAGER);
        r.on("PUT", "/utilisateurs/{id}", 200, q -> update(q.actor(), q.id(), q.body(Edit.class)), MANAGER);
        r.on("GET", "/cuisiniers", 200, q -> cooks(q.actor()), CHEF, MANAGER);
        r.on("GET", "/notifications", 200, q -> notifications(q.actor()));
    }
}
