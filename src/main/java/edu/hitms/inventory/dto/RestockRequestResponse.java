package edu.hitms.inventory.dto;

import java.time.LocalDateTime;

/** Safe immutable JSON snapshot of a pending restock request. */
public record RestockRequestResponse(
        String requestId,
        String productId,
        int requestedQuantity,
        LocalDateTime requestDate) {
}
