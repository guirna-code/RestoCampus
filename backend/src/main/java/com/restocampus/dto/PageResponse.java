package com.restocampus.dto;

import java.util.List;

public record PageResponse<T>(int page, int size, List<T> items) {
    public PageResponse { items = List.copyOf(items); }
}
