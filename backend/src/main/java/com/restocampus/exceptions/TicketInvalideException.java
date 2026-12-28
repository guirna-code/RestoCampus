package com.restocampus.exceptions;

public final class TicketInvalideException extends RuntimeException {
    public TicketInvalideException() { super("Ticket invalide, expiré ou déjà utilisé"); }
}
