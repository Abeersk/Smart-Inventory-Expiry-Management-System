package edu.hitms.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * JSON input for creating or replacing a product.
 * Supplier name is optional; every other field must contain valid data.
 * For PUT, productId in the body, when supplied, must match the path id.
 */
public record ProductRequest(
        String productId,
        String productName,
        String category,
        Integer quantity,
        BigDecimal unitPrice,
        String supplierName,
        LocalDate expiryDate) {
}
