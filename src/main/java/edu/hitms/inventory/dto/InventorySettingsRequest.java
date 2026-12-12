package edu.hitms.inventory.dto;

/** Full replacement JSON input; both values must be non-negative integers. */
public record InventorySettingsRequest(
        Integer lowStockThreshold,
        Integer expiryWarningDays) {
}
