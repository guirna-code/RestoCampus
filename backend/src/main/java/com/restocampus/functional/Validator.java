package com.restocampus.functional;

import com.restocampus.exception.ValidationException;

@FunctionalInterface
public interface Validator<T> {
    boolean valid(T value);
    default void check(T value) { if (!valid(value)) throw new ValidationException(); }
}
