package com.restocampus.exceptions;

public final class StockInsuffisantException extends RuntimeException {
    public StockInsuffisantException() { super("Stock insuffisant"); }
}
