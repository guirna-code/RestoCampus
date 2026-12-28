package com.restocampus.exceptions;

public final class RateLimitException extends RuntimeException {
    public RateLimitException() { super("Trop de tentatives"); }
}
