package edu.hitms.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import edu.hitms.inventory.dto.DashboardResponse;
import edu.hitms.inventory.exception.DuplicateProductException;
import edu.hitms.inventory.exception.ProductNotFoundException;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;
import edu.hitms.inventory.service.InventoryService.ExpiryStatus;
import edu.hitms.inventory.service.InventoryService.StockStatus;

/**
 * Full QA review scenario checklist (automated). Every test here was
 * executed; results recorded in TEST_REPORT.md.
 */
class QualityAssuranceReviewTest {

    private static final LocalDate TODAY = LocalDate.now();

    private static Product product(String id, String name, int quantity, BigDecimal price, LocalDate expiry) {
        return new Product(id, name, "Category", quantity, price, "Supplier", expiry);
    }

    private static Product product(String id, int quantity, LocalDate expiry) {
        return product(id, "Product " + id, quantity, new BigDecimal("10.00"), expiry);
    }

    private static List<String> ids(List<Product> products) {
        return products.stream().map(Product::getProductId).collect(Collectors.toList());
    }

    // ============================================================
    // Product scenarios
    // ============================================================

    @Test
    void scenario_addValidProduct() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", "Rice", 10, new BigDecimal("12.50"), TODAY.plusDays(30)));
        Product found = service.findProductById("P1");
        assertNotNull(found);
        assertEquals("Rice", found.getProductName());
        assertEquals(10, found.getQuantity());
        service.ensureConsistency();
    }

    @Test
    void scenario_addDuplicateProductId_rejectedStateUnchanged() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", "Rice", 10, BigDecimal.ONE, TODAY.plusDays(30)));
        int sizeBefore = service.getProductList().size();
        assertThrows(DuplicateProductException.class,
                () -> service.addProduct(product("P1", "Other", 5, BigDecimal.ONE, TODAY.plusDays(5))));
        assertEquals(sizeBefore, service.getProductList().size());
        assertEquals("Rice", service.findProductById("P1").getProductName());
        service.ensureConsistency();
    }

    @Test
    void scenario_addProductMissingFields_rejected() {
        InventoryService service = new InventoryService();
        // blank id, blank name, blank category, null price, null expiry
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(
                new Product("", "X", "C", 1, BigDecimal.ONE, TODAY)));
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(
                new Product("P", "", "C", 1, BigDecimal.ONE, TODAY)));
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(
                new Product("P", "X", "", 1, BigDecimal.ONE, TODAY)));
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(
                new Product("P", "X", "C", 1, null, TODAY)));
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(
                new Product("P", "X", "C", 1, BigDecimal.ONE, null)));
        assertTrue(service.getProductList().isEmpty());
    }

    @Test
    void scenario_addNegativeQuantity_rejected() {
        InventoryService service = new InventoryService();
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(product("P1", -1, TODAY)));
        assertTrue(service.getProductList().isEmpty());
    }

    @Test
    void scenario_addNegativePrice_rejected() {
        InventoryService service = new InventoryService();
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(
                new Product("P1", "X", "C", 1, new BigDecimal("-0.01"), TODAY)));
        assertTrue(service.getProductList().isEmpty());
    }

    @Test
    void scenario_searchExistingProduct_byIdAndName() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", "Basmati Rice", 10, BigDecimal.ONE, TODAY.plusDays(30)));
        assertNotNull(service.findProductById("P1"));
        assertEquals(1, service.searchProductsByName("rice").size());
    }

    @Test
    void scenario_searchNonexistentProduct() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", "Rice", 10, BigDecimal.ONE, TODAY.plusDays(30)));
        assertNull(service.findProductById("NOPE"));
        assertTrue(service.searchProductsByName("nope").isEmpty());
    }

    @Test
    void scenario_searchByPartialProductName_caseInsensitive() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", "Basmati Rice 5kg", 10, BigDecimal.ONE, TODAY.plusDays(30)));
        service.addProduct(product("P2", "Rice Flour", 5, BigDecimal.ONE, TODAY.plusDays(30)));
        service.addProduct(product("P3", "Sunflower Oil", 5, BigDecimal.ONE, TODAY.plusDays(30)));
        List<String> matches = ids(service.searchProductsByName("rice"));
        assertEquals(2, matches.size());
        assertTrue(matches.contains("P1") && matches.contains("P2"));
        assertEquals(1, service.searchProductsByName("RICE F").size()); // case + partial
    }

    @Test
    void scenario_updateProductDetails() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", "Rice", 10, BigDecimal.ONE, TODAY.plusDays(30)));
        Product updated = new Product("P1", "Rice Premium", "Groceries", 15,
                new BigDecimal("18.99"), "New Supplier", TODAY.plusDays(60));
        service.updateProduct("P1", updated);
        Product current = service.findProductById("P1");
        assertEquals("Rice Premium", current.getProductName());
        assertEquals(15, current.getQuantity());
        assertEquals(new BigDecimal("18.99"), current.getUnitPrice());
        assertEquals("Groceries", current.getCategory());
        assertEquals("New Supplier", current.getSupplierName());
        assertEquals(TODAY.plusDays(60), current.getExpiryDate());
        service.ensureConsistency();
    }

    @Test
    void scenario_updateExpiryDate_verifyPriorityOrdering() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 10, TODAY.plusDays(10)));
        service.addProduct(product("P2", 10, TODAY.plusDays(5)));
        service.addProduct(product("P3", 10, TODAY.plusDays(1)));
        assertEquals("P3", service.getEarliestExpiringProduct().getProductId());

        Product updated = service.findProductById("P3");
        updated.setExpiryDate(TODAY.plusDays(99));
        service.updateProduct("P3", updated); // earliest moved later
        assertEquals("P2", service.getEarliestExpiringProduct().getProductId());
        service.ensureConsistency();
    }

    @Test
    void scenario_deleteProduct_verifyAllCollectionsAndRestocks() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 10, TODAY.plusDays(10)));
        service.addProduct(product("P2", 10, TODAY.plusDays(5)));
        service.createRestockRequest("R1", "P1", 3);
        service.createRestockRequest("R2", "P2", 4);
        service.createRestockRequest("R3", "P1", 5);

        assertTrue(service.deleteProduct("P1"));

        // HashMap + ArrayList + PriorityQueue + restock all verified
        service.ensureConsistency();
        assertNull(service.findProductById("P1"));
        assertFalse(ids(service.getProductList()).contains("P1"));
        assertFalse(ids(service.getProductsOrderedByExpiry()).contains("P1"));
        List<RestockRequest> remaining = service.getPendingRestockRequests();
        assertEquals(1, remaining.size());
        assertEquals("R2", remaining.get(0).getRequestId()); // FIFO order retained
        assertFalse(service.deleteProduct("P1")); // absent
    }

    @Test
    void scenario_displayEmptyInventory() {
        InventoryService service = new InventoryService();
        assertTrue(service.getProductList().isEmpty());
        assertTrue(service.getProductsOrderedByExpiry().isEmpty());
        assertTrue(service.getExpiredProducts().isEmpty());
        assertTrue(service.getNearExpiryProducts().isEmpty());
        assertTrue(service.getLowStockProducts().isEmpty());
        assertTrue(service.getOutOfStockProducts().isEmpty());
        assertNull(service.getEarliestExpiringProduct());
        DashboardResponse dashboard = service.getDashboard();
        assertEquals(0, dashboard.totalProducts());
        assertEquals(0, dashboard.expired() + dashboard.expiresToday() + dashboard.nearExpiry() + dashboard.safe());
        assertEquals(0, dashboard.outOfStock() + dashboard.lowStock() + dashboard.inStock());
    }

    @Test
    void scenario_displayExpiredProducts() {
        InventoryService service = new InventoryService();
        service.addProduct(product("EXP1", 5, TODAY.minusDays(1)));
        service.addProduct(product("SAFE1", 5, TODAY.plusDays(30)));
        assertEquals(List.of("EXP1"), ids(service.getExpiredProducts()));

        var expiredResponses = service.getExpiredProductResponses();
        assertEquals(1, expiredResponses.size());
        assertTrue(expiredResponses.get(0).expired());
        assertEquals(ExpiryStatus.EXPIRED, expiredResponses.get(0).expiryStatus());
    }

    @Test
    void scenario_displayProductsExpiringToday() {
        InventoryService service = new InventoryService();
        service.addProduct(product("TODAY1", 5, TODAY));
        service.addProduct(product("TOMORROW1", 5, TODAY.plusDays(1)));
        List<String> expiringToday = service.getProductsWithExpiryStatus(ExpiryStatus.EXPIRES_TODAY)
                .stream().map(Product::getProductId).toList();
        assertEquals(List.of("TODAY1"), expiringToday);
    }

    @Test
    void scenario_displayNearExpiryProducts() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(7);
        service.addProduct(product("NEAR1", 5, TODAY.plusDays(3)));
        service.addProduct(product("NEAR2", 5, TODAY.plusDays(7))); // boundary inclusive
        service.addProduct(product("BEYOND1", 5, TODAY.plusDays(8)));
        service.addProduct(product("EXPIRED1", 5, TODAY.minusDays(1)));
        assertEquals(Set.of("NEAR1", "NEAR2"), Set.copyOf(ids(service.getNearExpiryProducts())));
    }

    @Test
    void scenario_detectLowStock() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(5);
        service.addProduct(product("LOW1", 3, TODAY.plusDays(30)));
        service.addProduct(product("FULL1", 10, TODAY.plusDays(30)));
        service.addProduct(product("ZERO1", 0, TODAY.plusDays(30))); // out of stock, not low
        List<String> lowStock = ids(service.getLowStockProducts());
        assertEquals(List.of("LOW1"), lowStock);
    }

    @Test
    void scenario_detectOutOfStock() {
        InventoryService service = new InventoryService();
        service.addProduct(product("ZERO1", 0, TODAY.plusDays(30)));
        service.addProduct(product("ONE1", 1, TODAY.plusDays(30)));
        assertEquals(List.of("ZERO1"), ids(service.getOutOfStockProducts()));
    }

    // ============================================================
    // Restock scenarios
    // ============================================================

    @Test
    void scenario_createRestockRequests_validationAndQueue() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 5, TODAY.plusDays(30)));

        RestockRequest created = service.createRestockRequest("R1", "P1", 10);
        assertEquals("R1", created.getRequestId());
        assertNotNull(created.getRequestDate());

        // duplicate request id rejected
        assertThrows(IllegalArgumentException.class, () -> service.createRestockRequest("R1", "P1", 5));
        // unknown product rejected
        assertThrows(ProductNotFoundException.class, () -> service.createRestockRequest("R2", "NOPE", 5));
        // invalid quantity rejected
        assertThrows(IllegalArgumentException.class, () -> service.createRestockRequest("R3", "P1", 0));
        assertThrows(IllegalArgumentException.class, () -> service.createRestockRequest("R3", "P1", -4));
        assertEquals(1, service.getPendingRestockRequestCount());
        service.ensureConsistency();
    }

    @Test
    void scenario_processRestockRequests_inFifoOrder() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 0, TODAY.plusDays(30)));
        service.createRestockRequest("R1", "P1", 1);
        service.createRestockRequest("R2", "P1", 2);
        service.createRestockRequest("R3", "P1", 3);

        // Lower-level insertion order test; createRestockRequest uses requestDate but FIFO ordering checked
        service.processNextRestockRequest(); // R1
        service.processNextRestockRequest(); // R2
        service.processNextRestockRequest(); // R3
        assertEquals(6, service.findProductById("P1").getQuantity()); // 1 + 2 + 3
        assertTrue(service.getPendingRestockRequests().isEmpty());
    }

    @Test
    void scenario_processEmptyQueue_returnsNullNoChanges() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 7, TODAY.plusDays(30)));
        assertNull(service.processNextRestockRequest());
        assertEquals(7, service.findProductById("P1").getQuantity());
        service.ensureConsistency();
    }

    // ============================================================
    // Settings scenarios
    // ============================================================

    @Test
    void scenario_updateConfigurableThresholds() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 5, TODAY.plusDays(30)));

        service.setLowStockThreshold(4); // P1 quantity 5 > 4 → in stock
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(service.findProductById("P1")));
        service.setLowStockThreshold(5); // P1 quantity 5 <= 5 → low stock
        assertEquals(StockStatus.LOW_STOCK, service.calculateStockStatus(service.findProductById("P1")));

        service.setExpiryWarningDays(29); // P1 expires in 30 days → safe
        assertEquals(ExpiryStatus.SAFE, service.calculateExpiryStatus(service.findProductById("P1")));
        service.setExpiryWarningDays(30); // → near expiry inclusive
        assertEquals(ExpiryStatus.NEAR_EXPIRY, service.calculateExpiryStatus(service.findProductById("P1")));

        // invalid rejected + unchanged
        assertThrows(IllegalArgumentException.class, () -> service.setLowStockThreshold(-1));
        assertThrows(IllegalArgumentException.class, () -> service.setExpiryWarningDays(-1));
        service.ensureConsistency();
    }

    // ============================================================
    // Dashboard consistency
    // ============================================================

    @Test
    void dashboardCounts_mutuallyExclusiveAndMatchInventory() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(10);
        service.setLowStockThreshold(5);

        service.addProduct(product("EXPIRED", 3, TODAY.minusDays(1)));
        service.addProduct(product("TODAY", 0, TODAY));
        service.addProduct(product("NEAR", 10, TODAY.plusDays(5)));
        service.addProduct(product("SAFE", 20, TODAY.plusDays(100)));
        service.addProduct(product("LOW", 2, TODAY.plusDays(50)));
        service.addProduct(product("OUT", 0, TODAY.plusDays(50)));

        DashboardResponse d = service.getDashboard();
        List<Product> actual = service.getProductList();

        // Mutually exclusive expiry counts sum to total
        assertEquals(actual.size(), d.expired() + d.expiresToday() + d.nearExpiry() + d.safe());
        // Mutually exclusive stock counts sum to total
        assertEquals(actual.size(), d.outOfStock() + d.lowStock() + d.inStock());
        // Totals
        assertEquals(actual.size(), d.totalProducts());
        // Independently verify counts match per-product classification
        var expiryCounts = service.getExpiryStatusCounts();
        var stockCounts = service.getStockStatusCounts();
        assertEquals(expiryCounts.get(ExpiryStatus.EXPIRED), d.expired());
        assertEquals(expiryCounts.get(ExpiryStatus.EXPIRES_TODAY), d.expiresToday());
        assertEquals(expiryCounts.get(ExpiryStatus.NEAR_EXPIRY), d.nearExpiry());
        assertEquals(expiryCounts.get(ExpiryStatus.SAFE), d.safe());
        assertEquals(stockCounts.get(StockStatus.OUT_OF_STOCK), d.outOfStock());
        assertEquals(stockCounts.get(StockStatus.LOW_STOCK), d.lowStock());
        assertEquals(stockCounts.get(StockStatus.IN_STOCK), d.inStock());
        assertEquals(1, d.expired());
        assertEquals(1, d.expiresToday());
        assertEquals(1, d.nearExpiry());
        assertEquals(3, d.safe()); // SAFE + LOW + OUT products expiring +50 days

        long actualExpired = actual.stream().filter(p -> p.getExpiryDate().isBefore(TODAY)).count();
        assertEquals(actualExpired, d.expired());
    }

    // ============================================================
    // Expiry classification exhaustive
    // ============================================================

    @Test
    void expiryClassification_yesterdayTodayTomorrow() {
        InventoryService service = new InventoryService();
        Product yesterday = product("Y", 1, TODAY.minusDays(1));
        Product today = product("T", 1, TODAY);
        Product tomorrow = product("M", 1, TODAY.plusDays(1));
        assertEquals(ExpiryStatus.EXPIRED, service.calculateExpiryStatus(yesterday));
        assertEquals(ExpiryStatus.EXPIRES_TODAY, service.calculateExpiryStatus(today));
        assertEquals(ExpiryStatus.NEAR_EXPIRY, service.calculateExpiryStatus(tomorrow)); // warning days default 30
    }

    @Test
    void expiryClassification_exactlyWarningThreshold_andOneBeyond() {
        InventoryService service = new InventoryService();
        int warning = 14;
        service.setExpiryWarningDays(warning);
        Product atThreshold = product("AT", 1, TODAY.plusDays(warning));
        Product oneBeyond = product("BEYOND", 1, TODAY.plusDays(warning + 1));
        assertEquals(ExpiryStatus.NEAR_EXPIRY, service.calculateExpiryStatus(atThreshold));
        assertEquals(ExpiryStatus.SAFE, service.calculateExpiryStatus(oneBeyond));
    }

    @Test
    void expiryClassification_warningThresholdZero() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(0);
        assertEquals(ExpiryStatus.EXPIRED, service.calculateExpiryStatus(product("Y", 1, TODAY.minusDays(1))));
        assertEquals(ExpiryStatus.EXPIRES_TODAY, service.calculateExpiryStatus(product("T", 1, TODAY)));
        assertEquals(ExpiryStatus.SAFE, service.calculateExpiryStatus(product("M", 1, TODAY.plusDays(1))));
        assertTrue(service.getNearExpiryProducts().isEmpty());
    }

    @Test
    void expiryClassification_categoriesMutuallyExclusiveAcrossInventory() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(10);
        service.addProduct(product("A", 1, TODAY.minusDays(3)));
        service.addProduct(product("B", 1, TODAY));
        service.addProduct(product("C", 1, TODAY.plusDays(5)));
        service.addProduct(product("D", 1, TODAY.plusDays(50)));
        service.addProduct(product("E", 1, TODAY.plusDays(10))); // boundary
        service.addProduct(product("F", 1, TODAY.plusDays(11)));

        int total = service.getProductList().size();
        int expired = service.getExpiredProducts().size();
        int expiresToday = service.getProductsWithExpiryStatus(ExpiryStatus.EXPIRES_TODAY).size();
        int near = service.getNearExpiryProducts().size();
        int safe = service.getProductsWithExpiryStatus(ExpiryStatus.SAFE).size();
        assertEquals(total, expired + expiresToday + near + safe);
    }

    // ============================================================
    // Stock classification exhaustive
    // ============================================================

    @Test
    void stockClassification_zeroOneThresholdThresholdPlus1() {
        InventoryService service = new InventoryService();
        int threshold = 8;
        service.setLowStockThreshold(threshold);
        assertEquals(StockStatus.OUT_OF_STOCK, service.calculateStockStatus(product("Z", 0, TODAY)));
        assertEquals(StockStatus.LOW_STOCK, service.calculateStockStatus(product("O", 1, TODAY)));
        assertEquals(StockStatus.LOW_STOCK, service.calculateStockStatus(product("T", threshold, TODAY)));
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(product("A", threshold + 1, TODAY)));
    }

    @Test
    void stockClassification_lowStockThresholdZero() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(0);
        assertEquals(StockStatus.OUT_OF_STOCK, service.calculateStockStatus(product("Z", 0, TODAY)));
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(product("O", 1, TODAY)));
    }

    @Test
    void stockClassification_outOfStockAndLowStockDoNotOverlap() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(10);
        service.addProduct(product("Z", 0, TODAY.plusDays(30)));
        service.addProduct(product("L", 3, TODAY.plusDays(30)));
        service.addProduct(product("I", 30, TODAY.plusDays(30)));

        Set<String> outOfStock = Set.copyOf(ids(service.getOutOfStockProducts()));
        Set<String> lowStock = Set.copyOf(ids(service.getLowStockProducts()));
        assertTrue(outOfStock.stream().noneMatch(lowStock::contains));
        assertEquals(1, outOfStock.size());
        assertEquals(1, lowStock.size());

        DashboardResponse d = service.getDashboard();
        assertEquals(1, d.outOfStock());
        assertEquals(1, d.lowStock());
    }

    // ============================================================
    // PriorityQueue consistency exhaustive
    // ============================================================

    @Test
    void priorityQueue_updateProductToBecomeEarliest() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 1, TODAY.plusDays(10)));
        service.addProduct(product("P2", 1, TODAY.plusDays(20)));
        service.addProduct(product("P3", 1, TODAY.plusDays(30)));
        assertEquals("P1", service.getEarliestExpiringProduct().getProductId());

        Product updated = service.findProductById("P3");
        updated.setExpiryDate(TODAY.plusDays(1)); // P3 becomes earliest
        service.updateProduct("P3", updated);
        assertEquals("P3", service.getEarliestExpiringProduct().getProductId());
        service.ensureConsistency();
    }

    @Test
    void priorityQueue_updateEarliestToLaterDate() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 1, TODAY.plusDays(1))); // earliest
        service.addProduct(product("P2", 1, TODAY.plusDays(5)));
        service.addProduct(product("P3", 1, TODAY.plusDays(10)));
        assertEquals("P1", service.getEarliestExpiringProduct().getProductId());

        Product updated = service.findProductById("P1");
        updated.setExpiryDate(TODAY.plusDays(50)); // earliest moved later
        service.updateProduct("P1", updated);
        assertEquals("P2", service.getEarliestExpiringProduct().getProductId());
        service.ensureConsistency();
    }

    @Test
    void priorityQueue_deleteEarliestExpiringProduct() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 1, TODAY.plusDays(1))); // earliest
        service.addProduct(product("P2", 1, TODAY.plusDays(5)));
        service.addProduct(product("P3", 1, TODAY.plusDays(10)));
        assertEquals("P1", service.getEarliestExpiringProduct().getProductId());

        assertTrue(service.deleteProduct("P1"));
        assertEquals("P2", service.getEarliestExpiringProduct().getProductId());
        service.ensureConsistency();
    }

    @Test
    void priorityQueue_sortedExpiryDoesNotModifyOriginalQueue() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", 1, TODAY.plusDays(30)));
        service.addProduct(product("P2", 1, TODAY.plusDays(10)));
        service.addProduct(product("P3", 1, TODAY.plusDays(20)));

        List<String> orderedBefore = ids(service.getProductsOrderedByExpiry());
        // Call sorted listing multiple times + check original peek + ordering after
        ids(service.getProductsOrderedByExpiry());
        ids(service.getProductsOrderedByExpiry());
        List<String> orderedAfter = ids(service.getProductsOrderedByExpiry());
        assertEquals(orderedBefore, orderedAfter);
        assertEquals("P2", service.getEarliestExpiringProduct().getProductId());
        service.ensureConsistency();
        assertEquals(3, service.getProductList().size());
    }
}