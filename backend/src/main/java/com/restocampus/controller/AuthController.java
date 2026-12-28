package com.restocampus.controller;

import com.restocampus.server.Router;
import com.restocampus.service.AuthService;
import com.restocampus.service.AuthService.*;
import java.util.Map;
import static com.restocampus.enums.Role.*;

public final class AuthController {
    public AuthController(Router r, AuthService auth) {
        r.open("GET", "/health", 200, q -> Map.of("status","UP"));
        r.open("POST", "/auth/register", 201, q -> auth.register(q.body(Signup.class)));
        r.open("POST", "/auth/login", 200, q -> auth.login(q.body(Credentials.class),q.ip()));
        r.on("POST", "/auth/logout", 200, q -> {
            auth.logout(q.token());
            return true;
        });
        r.on("GET", "/profil", 200, q -> auth.profile(q.actor()));
        r.on("PUT", "/profil", 200, q -> auth.update(q.actor(),q.actor().id(),q.body(Edit.class)));
        r.on("GET", "/utilisateurs", 200, q -> auth.users(q.actor()), MANAGER);
        r.on("POST", "/utilisateurs", 201, q -> auth.create(q.actor(),q.body(NewUser.class)), MANAGER);
        r.on("PUT", "/utilisateurs/{id}", 200, q -> auth.update(q.actor(),q.id(),q.body(Edit.class)), MANAGER);
        r.on("GET", "/cuisiniers", 200, q -> auth.cooks(q.actor()), CHEF, MANAGER);
        r.on("GET", "/notifications", 200, q -> auth.notifications(q.actor()));
    }
}
