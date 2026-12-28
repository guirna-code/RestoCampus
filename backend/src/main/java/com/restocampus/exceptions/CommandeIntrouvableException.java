package com.restocampus.exceptions;

public final class CommandeIntrouvableException extends RuntimeException {
    public CommandeIntrouvableException() { super("Commande introuvable"); }
}
