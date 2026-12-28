package com.restocampus.exception;

public final class RateLimitException extends RuntimeException {
    public RateLimitException() { super("Trop de tentatives"); }
}
