package com.restocampus.exception;

public final class StockInsuffisantException extends RuntimeException {
    public StockInsuffisantException() { super("Stock insuffisant"); }
}
