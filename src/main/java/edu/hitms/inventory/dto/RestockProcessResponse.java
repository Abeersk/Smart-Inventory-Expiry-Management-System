package edu.hitms.inventory.dto;

/** Result of attempting to process one oldest FIFO restock request. */
public record RestockProcessResponse(
        boolean processed,
        RestockRequestResponse restockRequest,
        String message) {
}
