package com.restocampus.exceptions;

public final class DatabaseException extends RuntimeException {
    public DatabaseException(Throwable cause) { super("Database operation failed", cause); }
}
