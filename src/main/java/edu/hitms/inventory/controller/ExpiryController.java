package edu.hitms.inventory.controller;

import java.util.ArrayList;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.node.NullNode;

import edu.hitms.inventory.dto.ProductResponse;
import edu.hitms.inventory.service.InventoryService;

/** REST views for expiry monitoring; classifications originate in service. */
@RestController
@RequestMapping("/api/expiry")
public class ExpiryController {

    private final InventoryService inventoryService;

    public ExpiryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** GET /api/expiry; all products ordered earliest expiry + backend data. */
    @GetMapping
    public ArrayList<ProductResponse> getExpiryInventory() {
        return inventoryService.getExpiryProductResponses();
    }

    /** GET /api/expiry/earliest; uses PriorityQueue.peek in service; JSON null empty. */
    @GetMapping("/earliest")
    public ResponseEntity<?> getEarliestExpiringProduct() {
        ProductResponse earliestProduct = inventoryService.getEarliestExpiringProductResponse(); // no removal
        if (earliestProduct == null) {
            return ResponseEntity.ok(NullNode.getInstance()); // valid JSON null + content type + HTTP 200
        }
        return ResponseEntity.ok(earliestProduct);
    }

    /** GET /api/expiry/expired; EXPIRED only; empty inventory returns []. */
    @GetMapping("/expired")
    public ArrayList<ProductResponse> getExpiredProducts() {
        return inventoryService.getExpiredProductResponses();
    }

    /** GET /api/expiry/near-expiry; NEAR_EXPIRY only; empty returns []. */
    @GetMapping("/near-expiry")
    public ArrayList<ProductResponse> getNearExpiryProducts() {
        return inventoryService.getNearExpiryProductResponses();
    }
}
