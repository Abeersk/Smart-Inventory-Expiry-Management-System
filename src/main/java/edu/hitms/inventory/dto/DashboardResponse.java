package edu.hitms.inventory.dto;

/**
 * Real dashboard counts derived from current inventory + pending restocks.
 * Expiry keys remain separate; stock keys remain separate. Nothing cached.
 */
public record DashboardResponse(
        int totalProducts,
        int expired,
        int expiresToday,
        int nearExpiry,
        int safe,
        int outOfStock,
        int lowStock,
        int inStock,
        int pendingRestockRequests) {
}
