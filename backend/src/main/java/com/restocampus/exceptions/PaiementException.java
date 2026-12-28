package com.restocampus.exceptions;

public final class PaiementException extends RuntimeException {
    public PaiementException() { super("Paiement impossible"); }
    public PaiementException(String message) { super(message); }
}
