package com.restocampus.server;

import com.google.gson.Gson;
import com.restocampus.security.Actor;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.time.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Request {
    private final HttpExchange exchange;
    private final Gson gson;
    private final Actor actor;
    private final String token;
    private final String pathId;
    private final Map<String,String> params = new HashMap<>();

    Request(HttpExchange exchange, Gson gson, Actor actor, String token, String pathId) {
        this.exchange = exchange;
        this.gson = gson;
        this.actor = actor;
        this.token = token;
        this.pathId = pathId;
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null && !query.isEmpty()) {
            for (var pair : query.split("&")) {
                var fields = pair.split("=",2);
                String key = URLDecoder.decode(fields[0], UTF_8);
                String value = fields.length == 1 ? "" : URLDecoder.decode(fields[1], UTF_8);
                if (params.putIfAbsent(key,value) != null) throw HttpProblem.invalid();
            }
        }
    }
    public String ip() { return exchange.getRemoteAddress().getAddress().getHostAddress(); }
    public Actor actor() { return actor; }
    public String token() { return token; }
    public long id() { return Long.parseLong(pathId); }
    public String param(String name, String fallback) { return params.getOrDefault(name, fallback); }
    public int number(String name, int fallback) { return Integer.parseInt(param(name, Integer.toString(fallback))); }
    public Long optionalId(String name) { return params.containsKey(name) ? Long.valueOf(params.get(name)) : null; }
    public LocalDate day(Clock clock) {
        return LocalDate.parse(param("jour", LocalDate.now(clock).toString()));
    }
    private byte[] bytes(String mime, int max) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !mime.equalsIgnoreCase(contentType.split(";", 2)[0].strip()))
            throw new HttpProblem(415, "Type de contenu invalide");
        try (var stream = exchange.getRequestBody()) {
            byte[] raw = stream.readNBytes(max + 1);
            if (raw.length > max) throw new HttpProblem(413, "Requête trop grande");
            return raw;
        }
    }
    public byte[] csv() throws IOException { return bytes("text/csv", 1_048_576); }
    public <T> T body(Class<T> type) throws IOException {
        String json = UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes("application/json", 65536))).toString();
        T parsed = gson.fromJson(json, type);
        if (parsed == null) throw HttpProblem.invalid();
        return parsed;
    }
}
