package com.restocampus.exceptions;

public final class FileImportException extends Exception {
    public FileImportException(String message) { super(message); }
    public FileImportException(String message, Throwable cause) { super(message, cause); }
}
