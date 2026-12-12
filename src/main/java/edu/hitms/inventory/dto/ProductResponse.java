package edu.hitms.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import edu.hitms.inventory.service.InventoryService.ExpiryStatus;
import edu.hitms.inventory.service.InventoryService.StockStatus;

/**
 * Safe JSON product output. Expiry/stock statuses and remainingDays are
 * calculated by InventoryService; clients must not reimplement classification.
 */
public record ProductResponse(
        String productId,
        String productName,
        String category,
        int quantity,
        BigDecimal unitPrice,
        String supplierName,
        LocalDate expiryDate,
        ExpiryStatus expiryStatus,
        StockStatus stockStatus,
        long remainingDays,
        boolean expired) {
}
