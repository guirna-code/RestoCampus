package com.restocampus.controllers;

import com.google.gson.Gson;
import com.restocampus.dto.ApiResponse;
import com.restocampus.enums.Role;
import com.restocampus.exceptions.AuthentificationException;
import com.restocampus.dto.Actor;
import com.sun.net.httpserver.*;
import java.io.*;
import java.util.*;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Router implements HttpHandler {
    @FunctionalInterface public interface Endpoint { Object handle(Request request) throws Exception; }
    public record Download(String name, String type, byte[] content) {}
    private record Route(String method, String template, Pattern path, int status, boolean secured,
                         Role[] roles, Endpoint handler) {}
    private final List<Route> routes = new ArrayList<>();
    private final Function<String, Actor> authenticate;
    private final Gson gson;
    private final Logger log;
    private final String origin;

    public Router(Function<String,Actor> authenticate, Gson gson, Logger log, String origin) {
        this.authenticate = authenticate;
        this.gson = gson;
        this.log = log;
        this.origin = origin;
    }
    public void open(String method, String path, int status, Endpoint handler) {
        add(method, path, status, false, new Role[0], handler);
    }
    public void on(String method, String path, int status, Endpoint handler, Role... roles) {
        add(method, path, status, true, roles, handler);
    }
    private void add(String method, String path, int status, boolean secured, Role[] roles, Endpoint handler) {
        var pattern = Pattern.compile("/api" + path.replace("{id}", "([1-9][0-9]{0,18})"));
        routes.add(new Route(method,path,pattern,status,secured,roles,handler));
    }

    private void dispatch(HttpExchange exchange) throws Exception {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getRawPath();
        Set<String> allowed = new TreeSet<>();
        for (Route route : routes) {
            var match = route.path.matcher(path);
            if (!match.matches()) continue;
            allowed.add(route.method);
            if (!route.method.equals(method)) continue;
            String token = null;
            Actor actor = null;
            if (route.secured) {
                String auth = exchange.getRequestHeaders().getFirst("Authorization");
                if (auth == null || !auth.startsWith("Bearer ")) throw new AuthentificationException();
                token = auth.substring(7);
                actor = authenticate.apply(token);
                if (route.roles.length > 0) actor.require(route.roles);
            }
            var request = new Request(exchange, gson, actor, token, match.groupCount() == 0 ? null : match.group(1));
            Object result = route.handler.handle(request);
            if (result instanceof Download file) {
                exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + file.name + "\"");
                write(exchange, route.status, file.type, file.content);
            } else json(exchange, route.status, ApiResponse.ok(result));
            return;
        }
        if (allowed.isEmpty()) throw HttpProblem.missing();
        exchange.getResponseHeaders().set("Allow", String.join(", ", allowed));
        throw new HttpProblem(405, "Méthode non autorisée");
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        long start = System.nanoTime();
        try (exchange) {
            var headers = exchange.getResponseHeaders();
            headers.set("Cache-Control","no-store");
            headers.set("X-Content-Type-Options","nosniff");
            headers.set("Vary","Origin");
            try {
                String requested = exchange.getRequestHeaders().getFirst("Origin");
                if (requested != null) {
                    if (!requested.equals(origin)) throw new HttpProblem(403, "Origine refusée");
                    headers.set("Access-Control-Allow-Origin",origin);
                    headers.set("Access-Control-Allow-Headers","Authorization,Content-Type");
                    headers.set("Access-Control-Allow-Methods","GET,POST,PUT,PATCH,DELETE,OPTIONS");
                }
                if (exchange.getRequestMethod().equals("OPTIONS")) exchange.sendResponseHeaders(204,-1);
                else dispatch(exchange);
            } catch (Exception failure) {
                if (exchange.getResponseCode() != -1) {
                    log.warning("Response interrupted");
                    return;
                }
                HttpProblem p = HttpProblem.of(failure);
                if (p.status >= 500) log.severe("Request failure " + failure.getClass().getName());
                if (p.status == 401) headers.set("WWW-Authenticate", "Bearer");
                if (p.status == 429) headers.set("Retry-After","60");
                json(exchange, p.status, ApiResponse.failure(p.status,p.getMessage()));
            }
        } finally {
            String path = exchange.getRequestURI().getRawPath();
            String template = routes.stream().filter(r -> r.path.matcher(path).matches())
                    .map(Route::template).findFirst().orElse("unknown");
            log.info(exchange.getRequestMethod()+" "+template+" "+exchange.getResponseCode()+" "+
                    (System.nanoTime()-start)/1_000_000+"ms");
        }
    }
    private void json(HttpExchange e, int status, Object value) throws IOException {
        write(e, status, "application/json; charset=utf-8", gson.toJson(value).getBytes(UTF_8));
    }
    private static void write(HttpExchange e, int status, String type, byte[] body) throws IOException {
        e.getResponseHeaders().set("Content-Type", type);
        e.sendResponseHeaders(status, body.length);
        try (var out = e.getResponseBody()) { out.write(body); }
    }
}
