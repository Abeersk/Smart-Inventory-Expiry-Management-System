package edu.hitms.inventory.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.hitms.inventory.dto.InventorySettingsRequest;
import edu.hitms.inventory.dto.InventorySettingsResponse;
import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.service.InventoryService;

/** Read/replace configurable monitoring thresholds. */
@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final InventoryService inventoryService;

    public SettingsController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** GET /api/settings; currently configured lowStockThreshold + expiryWarningDays. */
    @GetMapping
    public InventorySettingsResponse getInventorySettings() {
        InventorySettings settings = inventoryService.getInventorySettings(); // safe copy
        return new InventorySettingsResponse(
                settings.getLowStockThreshold(),
                settings.getExpiryWarningDays());
    }

    /**
     * PUT /api/settings; full replacement. Both values required non-negative
     * integers. Service validates before assigning; current settings unchanged
     * on invalid input. Frontend/backend share returned backend thresholds.
     */
    @PutMapping
    public InventorySettingsResponse updateInventorySettings(@RequestBody InventorySettingsRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("JSON request body must not be null");
        }
        if (request.lowStockThreshold() == null || request.expiryWarningDays() == null) {
            throw new IllegalArgumentException("lowStockThreshold and expiryWarningDays are required non-negative integers");
        }

        InventorySettings updatedSettings = new InventorySettings(
                request.lowStockThreshold(),
                request.expiryWarningDays());
        inventoryService.setInventorySettings(updatedSettings); // validation inside + outside; atomic service lock

        InventorySettings savedSettings = inventoryService.getInventorySettings();
        return new InventorySettingsResponse(
                savedSettings.getLowStockThreshold(),
                savedSettings.getExpiryWarningDays());
    }
}
