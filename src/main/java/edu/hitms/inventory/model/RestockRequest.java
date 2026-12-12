package edu.hitms.inventory.model;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A request to restock a product. RestockRequest is immutable so a request
 * already waiting in a FIFO queue cannot have its contents changed in place.
 * Queue-only enqueue/remove/peek are O(1); scanning a snapshot is O(n), with
 * any additional InventoryService checks counted separately.
 */
public class RestockRequest {

    private final String requestId;
    private final String productId;
    private final int requestedQuantity;
    private final LocalDateTime requestDate;

    /**
     * Creates a restock request. Jackson uses this constructor for deserialization.
     */
    @JsonCreator
    public RestockRequest(
            @JsonProperty("requestId") String requestId,
            @JsonProperty("productId") String productId,
            @JsonProperty("requestedQuantity") int requestedQuantity,
            @JsonProperty("requestDate") LocalDateTime requestDate) {
        this.requestId = requestId;
        this.productId = productId;
        this.requestedQuantity = requestedQuantity;
        this.requestDate = requestDate;
    }

    /** Copy constructor for returning safe snapshots. */
    public RestockRequest(RestockRequest source) {
        if (source == null) {
            throw new IllegalArgumentException("source restock request must not be null");
        }
        this.requestId = source.requestId;
        this.productId = source.productId;
        this.requestedQuantity = source.requestedQuantity;
        this.requestDate = source.requestDate;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getProductId() {
        return productId;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }

    public LocalDateTime getRequestDate() {
        return requestDate;
    }
}
