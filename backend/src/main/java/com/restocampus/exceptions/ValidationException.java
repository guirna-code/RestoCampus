package com.restocampus.exceptions;

public final class ValidationException extends RuntimeException {
    public ValidationException() { super("Données invalides"); }
    public ValidationException(String message) { super(message); }
}
