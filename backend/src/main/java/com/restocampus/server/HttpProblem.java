package com.restocampus.server;

import com.google.gson.JsonParseException;
import com.restocampus.exception.*;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.NoSuchElementException;
import java.nio.charset.CharacterCodingException;

final class HttpProblem extends RuntimeException {
    final int status;
    HttpProblem(int status, String message) {
        super(message);
        this.status = status;
    }

    static HttpProblem of(Exception e) {
        return switch (e) {
            case HttpProblem problem -> problem;
            case AuthentificationException ex -> new HttpProblem(401, "Identifiants ou session invalides");
            case AccesRefuseException ex -> new HttpProblem(403, "Accès refusé");
            case RateLimitException ex -> new HttpProblem(429, "Trop de tentatives");
            case NoSuchElementException ex -> missing();
            case ProduitIntrouvableException ex -> missing();
            case CommandeIntrouvableException ex -> missing();
            case StockInsuffisantException ex -> new HttpProblem(409, ex.getMessage());
            case TicketInvalideException ex -> new HttpProblem(409, ex.getMessage());
            case PaiementException ex -> new HttpProblem(409, ex.getMessage());
            case IllegalStateException ex -> new HttpProblem(409, "Opération incompatible avec l’état actuel");
            case ValidationException ex -> new HttpProblem(400, ex.getMessage());
            case FileImportException ex -> new HttpProblem(400, ex.getMessage());
            case IllegalArgumentException ex -> invalid();
            case JsonParseException ex -> invalid();
            case CharacterCodingException ex -> invalid();
            case DateTimeException ex -> invalid();
            case ArithmeticException ex -> invalid();
            case DatabaseException ex -> database(ex);
            default -> new HttpProblem(500, "Erreur interne");
        };
    }

    private static HttpProblem database(Throwable cause) {
        for (Throwable t = cause; t != null; t = t.getCause()) {
            if (t instanceof jakarta.persistence.OptimisticLockException ||
                    t instanceof SQLException sql && sql.getSQLState() != null &&
                    (sql.getSQLState().startsWith("23") || sql.getSQLState().startsWith("40")))
                return new HttpProblem(409, "Conflit avec des données existantes");
        }
        return new HttpProblem(503, "Base de données indisponible");
    }
    static HttpProblem invalid() { return new HttpProblem(400, "Données invalides"); }
    static HttpProblem missing() { return new HttpProblem(404, "Ressource introuvable"); }
}
