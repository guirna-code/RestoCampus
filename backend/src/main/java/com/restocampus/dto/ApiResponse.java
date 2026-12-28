package com.restocampus.dto;

public record ApiResponse<T>(boolean success, T data, Problem error) {
    public record Problem(int status, String message) {}
    public static <T> ApiResponse<T> ok(T data) { return new ApiResponse<>(true, data, null); }
    public static ApiResponse<Void> failure(int status, String message) {
        return new ApiResponse<>(false, null, new Problem(status, message));
    }
}
