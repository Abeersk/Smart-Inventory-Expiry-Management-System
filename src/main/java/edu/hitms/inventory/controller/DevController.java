package edu.hitms.inventory.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.hitms.inventory.service.InventoryService;
import edu.hitms.inventory.service.PersistenceService;

/**
 * Development-only endpoints for testing persistence.
 * These endpoints are not part of the required API and should not be used in production.
 */
@RestController
@RequestMapping("/api/dev")
public class DevController {

    private final PersistenceService persistenceService;
    private final InventoryService inventoryService;

    public DevController(PersistenceService persistenceService, InventoryService inventoryService) {
        this.persistenceService = persistenceService;
        this.inventoryService = inventoryService;
    }

    /**
     * Loads a development sample dataset into an empty inventory.
     * Fails if inventory already contains data.
     * Sample data includes varied stock quantities and expiry dates for testing.
     */
    @PostMapping("/sample-data")
    public ResponseEntity<String> loadSampleData() {
        try {
            persistenceService.loadSampleData();
            return ResponseEntity.ok("Sample data loaded: 8 products, 3 restock requests");
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Failed to load sample data: " + e.getMessage());
        }
    }

    /**
     * Forces a save of the current state to disk.
     * Useful for testing persistence manually.
     */
    @PostMapping("/force-save")
    public ResponseEntity<String> forceSave() {
        try {
            persistenceService.saveState();
            return ResponseEntity.ok("State saved successfully");
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Failed to save state: " + e.getMessage());
        }
    }

    /**
     * Returns the path of the state file for debugging.
     */
    @GetMapping("/state-file")
    public ResponseEntity<String> getStateFilePath() {
        return ResponseEntity.ok("State file: data/inventory-state.json");
    }
}