package edu.hitms.inventory.controller;

import java.util.ArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.node.NullNode;

import edu.hitms.inventory.dto.RestockProcessResponse;
import edu.hitms.inventory.dto.RestockRequestCreate;
import edu.hitms.inventory.dto.RestockRequestResponse;
import edu.hitms.inventory.model.RestockRequest;
import edu.hitms.inventory.service.InventoryService;

/** FIFO restock REST API; queue ordering + validation remain in service. */
@RestController
@RequestMapping("/api/restock")
public class RestockController {

    private final InventoryService inventoryService;

    public RestockController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** GET /api/restock; independent snapshot in actual FIFO received order. */
    @GetMapping
    public ArrayList<RestockRequestResponse> getPendingRestockRequests() {
        ArrayList<RestockRequestResponse> responses = new ArrayList<>();
        for (RestockRequest request : inventoryService.getPendingRestockRequests()) {
            responses.add(toResponse(request));
        }
        return responses;
    }

    /** GET /api/restock/next; oldest via peek; JSON null + HTTP 200 when empty. */
    @GetMapping("/next")
    public ResponseEntity<?> getNextRestockRequest() {
        RestockRequest request = inventoryService.peekRestockRequest(); // no removal
        if (request == null) {
            return ResponseEntity.ok(NullNode.getInstance());
        }
        return ResponseEntity.ok(toResponse(request));
    }

    /**
     * POST /api/restock; create + offer at tail. requestedQuantity JSON must
     * be an integer (not fractional/non-numeric); service checks positive.
     * requestDate is recorded automatically by InventoryService. HTTP 201.
     * Unknown product -> 404; invalid input -> 400; duplicate request id ->
     * meaningful 400 error (only duplicate product id specifically uses 409).
     */
    @PostMapping
    public ResponseEntity<RestockRequestResponse> createRestockRequest(@RequestBody RestockRequestCreate request) {
        if (request == null) {
            throw new IllegalArgumentException("JSON request body must not be null");
        }
        if (request.requestedQuantity() == null) {
            throw new IllegalArgumentException("requestedQuantity must be a positive integer");
        }

        RestockRequest createdRequest = inventoryService.createRestockRequest(
                request.requestId(),
                request.productId(),
                request.requestedQuantity());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(createdRequest));
    }

    /**
     * POST /api/restock/process; process oldest using poll only after checks.
     * Empty queue returns processed=false + message, HTTP 200. Invalid oldest
     * request returns meaningful error; no newer request can bypass it.
     */
    @PostMapping("/process")
    public RestockProcessResponse processNextRestockRequest() {
        RestockRequest processedRequest = inventoryService.processNextRestockRequest();
        if (processedRequest == null) {
            return new RestockProcessResponse(false, null, "No pending restock requests; nothing processed");
        }
        return new RestockProcessResponse(
                true,
                toResponse(processedRequest),
                "Oldest restock request processed; product quantity increased; inventory/dashboard refreshed");
    }

    private static RestockRequestResponse toResponse(RestockRequest request) {
        return new RestockRequestResponse(
                request.getRequestId(),
                request.getProductId(),
                request.getRequestedQuantity(),
                request.getRequestDate());
    }
}
