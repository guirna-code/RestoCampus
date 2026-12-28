package com.restocampus.strategy;

import java.util.UUID;

public record PaymentResult(boolean accepted, String reference, String message) {
    static PaymentResult simulate(String channel, boolean authorized) {
        return authorized
                ? new PaymentResult(true, "SIM-" + channel + "-" + UUID.randomUUID(), "Paiement simulé")
                : new PaymentResult(false, null, "Plafond simulé dépassé");
    }
}
