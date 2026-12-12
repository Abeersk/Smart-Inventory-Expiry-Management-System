package edu.hitms.inventory.dto;

/**
 * JSON input for a new FIFO restock request.
 * requestDate is intentionally absent: InventoryService records it.
 */
public record RestockRequestCreate(
        String requestId,
        String productId,
        Integer requestedQuantity) {
}
