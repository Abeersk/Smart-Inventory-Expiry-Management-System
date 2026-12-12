package edu.hitms.inventory.dto;

/** Meaningful JSON error returned by GlobalExceptionHandler. */
public record ErrorResponse(
        int status,
        String error,
        String message) {
}
