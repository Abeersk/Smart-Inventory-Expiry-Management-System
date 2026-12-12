package edu.hitms.inventory.dto;

/** Currently configured backend monitoring thresholds. */
public record InventorySettingsResponse(
        int lowStockThreshold,
        int expiryWarningDays) {
}
