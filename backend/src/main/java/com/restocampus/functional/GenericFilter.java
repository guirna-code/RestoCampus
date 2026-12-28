package com.restocampus.functional;

import java.util.*;
import java.util.function.Predicate;

public final class GenericFilter<T> {
    public List<T> select(Collection<? extends T> items, Predicate<? super T> test, Comparator<? super T> order) {
        return new ArrayList<T>(items).stream().filter(test).sorted(order).toList();
    }
}
