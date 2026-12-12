package edu.hitms.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.service.InventoryService.ExpiryStatus;
import edu.hitms.inventory.service.InventoryService.StockStatus;

/** Boundary and dashboard tests for expiry and low-stock monitoring. */
class ExpiryAndStockMonitoringTest {

    // --------------------------- Expiry boundaries ---------------------------

    @Test
    void expiryBoundaryRemainingDaysMinus1Zero1WarningDaysAndWarningDaysPlus1() {
        InventoryService service = new InventoryService();
        int expiryWarningDays = 30;
        service.setExpiryWarningDays(expiryWarningDays);
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        int[] remainingDayBoundaries = {-1, 0, 1, expiryWarningDays, expiryWarningDays + 1};
        ExpiryStatus[] expectedStatuses = {
                ExpiryStatus.EXPIRED,
                ExpiryStatus.EXPIRES_TODAY,
                ExpiryStatus.NEAR_EXPIRY,
                ExpiryStatus.NEAR_EXPIRY,
                ExpiryStatus.SAFE
        };

        for (int boundaryIndex = 0; boundaryIndex < remainingDayBoundaries.length; boundaryIndex++) {
            int remainingDays = remainingDayBoundaries[boundaryIndex];
            Product product = productExpiringOn(
                    "BOUNDARY-" + boundaryIndex,
                    currentDate.plusDays(remainingDays));
            assertEquals(remainingDays, service.getRemainingDays(product, currentDate));
            assertEquals(expectedStatuses[boundaryIndex], service.calculateExpiryStatus(product, currentDate),
                    "remainingDays=" + remainingDays);
        }
    }

    @Test
    void expiryBoundaryWhenExpiryWarningDaysIsOne() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(1);
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        assertEquals(ExpiryStatus.NEAR_EXPIRY,
                service.calculateExpiryStatus(productExpiringOn("TOMORROW", currentDate.plusDays(1)), currentDate));
        assertEquals(ExpiryStatus.SAFE,
                service.calculateExpiryStatus(productExpiringOn("DAY-AFTER", currentDate.plusDays(2)), currentDate));
    }

    @Test
    void expiryBoundaryWhenExpiryWarningDaysIsZeroNearExpiryIsEmpty() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(0);
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        assertEquals(ExpiryStatus.EXPIRED,
                service.calculateExpiryStatus(productExpiringOn("EXPIRED", currentDate.minusDays(1)), currentDate));
        assertEquals(ExpiryStatus.EXPIRES_TODAY,
                service.calculateExpiryStatus(productExpiringOn("TODAY", currentDate), currentDate));
        assertEquals(ExpiryStatus.SAFE,
                service.calculateExpiryStatus(productExpiringOn("TOMORROW", currentDate.plusDays(1)), currentDate));
        assertTrue(service.getNearExpiryProducts().isEmpty()); // actual inventory currently empty; zero checked again below

        service.addProduct(productExpiringOn("EXPIRED-LIST", LocalDate.now().minusDays(1)));
        service.addProduct(productExpiringOn("TODAY-LIST", LocalDate.now()));
        service.addProduct(productExpiringOn("SAFE-LIST", LocalDate.now().plusDays(1)));
        assertTrue(service.getNearExpiryProducts().isEmpty());
        assertEquals(0, service.getExpiryStatusCounts().get(ExpiryStatus.NEAR_EXPIRY));
        assertEquals(1, service.getExpiryStatusCounts().get(ExpiryStatus.EXPIRED));
        assertEquals(1, service.getExpiryStatusCounts().get(ExpiryStatus.EXPIRES_TODAY));
        assertEquals(1, service.getExpiryStatusCounts().get(ExpiryStatus.SAFE));
    }

    @Test
    void expiryWarningDaysMustBeNonNegativeIntegerAndRejectedChangeLeavesValueUnchanged() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(14);
        assertEquals(14, service.getInventorySettings().getExpiryWarningDays());

        assertThrows(IllegalArgumentException.class, () -> service.setExpiryWarningDays(-1));
        assertEquals(14, service.getInventorySettings().getExpiryWarningDays());
        assertThrows(IllegalArgumentException.class, () -> service.setExpiryWarningDays(Integer.MIN_VALUE));
        assertEquals(14, service.getInventorySettings().getExpiryWarningDays());
        // Java int supplies integer values; invalid fractional/non-numeric HTTP conversion belongs to controller validation.

        service.setExpiryWarningDays(0);
        assertEquals(0, service.getInventorySettings().getExpiryWarningDays());
        service.setExpiryWarningDays(30);
        assertEquals(30, service.getInventorySettings().getExpiryWarningDays());
    }

    @Test
    void usesLocalDateNowAndChronoUnitWholeDaysWithoutRejectingExpiredProducts() {
        InventoryService service = new InventoryService();
        LocalDate today = LocalDate.now();

        Product expired = productExpiringOn("EXPIRED", today.minusDays(1));
        Product expiresToday = productExpiringOn("TODAY", today);
        Product nearExpiry = productExpiringOn("NEAR", today.plusDays(1));
        Product safe = productExpiringOn("SAFE", today.plusDays(service.getInventorySettings().getExpiryWarningDays() + 1));

        assertEquals(ExpiryStatus.EXPIRED, service.calculateExpiryStatus(expired));
        assertEquals(ExpiryStatus.EXPIRES_TODAY, service.calculateExpiryStatus(expiresToday));
        assertEquals(ExpiryStatus.NEAR_EXPIRY, service.calculateExpiryStatus(nearExpiry));
        assertEquals(ExpiryStatus.SAFE, service.calculateExpiryStatus(safe));
        assertEquals(-1, service.getRemainingDays(expired, today));
        assertEquals(0, service.getRemainingDays(expiresToday, today));
        assertEquals(1, service.getRemainingDays(nearExpiry, today));
        assertEquals(0, service.getRemainingDays(productExpiringOn("TIME", today), today));
        assertEquals(1, service.getRemainingDays(productExpiringOn("TOMORROW", today.plusDays(1))));
        assertTrue(service.isExpired(expired));

        service.addProduct(expired); // expired products may be recorded
        assertTrue(service.findProductById("EXPIRED") != null);
        service.ensureConsistency();
    }

    // ------------------------- Full expiry monitoring -------------------------

    @Test
    void earliestExpiringProductUsesPeekAndDoesNotRemoveOriginal() {
        InventoryService service = new InventoryService();
        LocalDate today = LocalDate.now();
        service.addProduct(productExpiringOn("LATER", today.plusDays(10)));
        service.addProduct(productExpiringOn("EARLIEST", today.minusDays(3)));
        service.addProduct(productExpiringOn("MIDDLE", today.plusDays(2)));

        List<String> orderedBefore = ids(service.getProductsOrderedByExpiry());
        Product earliest = service.getEarliestExpiringProduct();
        assertEquals("EARLIEST", earliest.getProductId());
        assertEquals(orderedBefore, ids(service.getProductsOrderedByExpiry()));
        assertEquals("EARLIEST", service.getEarliestExpiringProduct().getProductId()); // peek did not remove
        service.ensureConsistency();

        // Returned product is safe; changing it cannot reorder shared queue.
        earliest.setExpiryDate(today.plusDays(100));
        assertEquals("EARLIEST", service.getEarliestExpiringProduct().getProductId());
    }

    @Test
    void orderedExpiryListCopiesExistingPriorityQueueAndRepeatedlyPollsOnlyTemporaryCopy() {
        InventoryService service = new InventoryService();
        LocalDate today = LocalDate.now();
        service.addProduct(productExpiringOn("P4", today.plusDays(4)));
        service.addProduct(productExpiringOn("P1", today.plusDays(1)));
        service.addProduct(productExpiringOn("P3", today.plusDays(3)));
        service.addProduct(productExpiringOn("P2", today.plusDays(2)));

        List<String> originalEarliest = ids(service.getProductsOrderedByExpiry());
        ArrayList<Product> orderedProducts = service.getProductsOrderedByExpiry();
        assertEquals(List.of("P1", "P2", "P3", "P4"), ids(orderedProducts));
        assertEquals(originalEarliest, ids(orderedProducts));
        assertEquals(originalEarliest, ids(service.getProductsOrderedByExpiry())); // original still intact
        assertEquals(4, service.getProductList().size());
        service.ensureConsistency();

        orderedProducts.get(0).setExpiryDate(today.plusDays(50));
        orderedProducts.clear();
        assertEquals(originalEarliest, ids(service.getProductsOrderedByExpiry()));
    }

    @Test
    void expiredAndNearExpiryListsShareBackendClassificationAndReturnSafeCopies() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(30);
        LocalDate today = LocalDate.now();
        service.addProduct(productExpiringOn("EXPIRED-1", today.minusDays(5)));
        service.addProduct(productExpiringOn("EXPIRED-2", today.minusDays(1)));
        service.addProduct(productExpiringOn("TODAY", today));
        service.addProduct(productExpiringOn("NEAR-1", today.plusDays(1)));
        service.addProduct(productExpiringOn("NEAR-30", today.plusDays(30)));
        service.addProduct(productExpiringOn("SAFE", today.plusDays(31)));

        List<String> expiredIds = ids(service.getExpiredProducts());
        assertEquals(List.of("EXPIRED-1", "EXPIRED-2"), expiredIds); // ArrayList insertion order
        List<String> nearExpiryIds = ids(service.getNearExpiryProducts());
        assertEquals(List.of("NEAR-1", "NEAR-30"), nearExpiryIds); // insertion order, expiry order only in ordered list
        assertFalse(nearExpiryIds.contains("TODAY"));
        assertFalse(nearExpiryIds.contains("EXPIRED-1"));
        assertFalse(nearExpiryIds.contains("SAFE"));

        assertEquals(List.of("EXPIRED-1", "EXPIRED-2"), ids(service.getProductsWithExpiryStatus(ExpiryStatus.EXPIRED)));
        assertEquals(List.of("TODAY"), ids(service.getProductsWithExpiryStatus(ExpiryStatus.EXPIRES_TODAY)));
        assertEquals(nearExpiryIds, ids(service.getProductsWithExpiryStatus(ExpiryStatus.NEAR_EXPIRY)));
        assertEquals(List.of("SAFE"), ids(service.getProductsWithExpiryStatus(ExpiryStatus.SAFE)));
        assertThrows(IllegalArgumentException.class, () -> service.getProductsWithExpiryStatus(null));

        ArrayList<Product> expiredSnapshots = service.getExpiredProducts();
        expiredSnapshots.get(0).setProductName("External edit");
        expiredSnapshots.clear();
        assertEquals(expiredIds, ids(service.getExpiredProducts()));
    }

    @Test
    void separateExpiryDashboardCountsSumToInventoryAndAllKeysExist() {
        InventoryService service = new InventoryService();
        service.setExpiryWarningDays(30);
        LocalDate today = LocalDate.now();
        service.addProduct(productExpiringOn("EXPIRED", today.minusDays(1)));
        service.addProduct(productExpiringOn("TODAY", today));
        service.addProduct(productExpiringOn("NEAR-1", today.plusDays(1)));
        service.addProduct(productExpiringOn("NEAR-30", today.plusDays(30)));
        service.addProduct(productExpiringOn("SAFE", today.plusDays(31)));

        EnumMap<ExpiryStatus, Integer> counts = service.getExpiryStatusCounts();
        assertEquals(EnumSet.allOf(ExpiryStatus.class), counts.keySet());
        assertEquals(1, counts.get(ExpiryStatus.EXPIRED));
        assertEquals(1, counts.get(ExpiryStatus.EXPIRES_TODAY));
        assertEquals(2, counts.get(ExpiryStatus.NEAR_EXPIRY));
        assertEquals(1, counts.get(ExpiryStatus.SAFE));
        assertEquals(5, counts.values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(counts, service.getExpiryDashboardCounts());

        counts.put(ExpiryStatus.EXPIRED, 999);
        assertEquals(1, service.getExpiryStatusCounts().get(ExpiryStatus.EXPIRED));
    }

    @Test
    void emptyInventoryExpiryChecksReturnEmptyOrZero() {
        InventoryService service = new InventoryService();

        assertNull(service.getEarliestExpiringProduct());
        assertTrue(service.getExpiredProducts().isEmpty());
        assertTrue(service.getNearExpiryProducts().isEmpty());
        assertTrue(service.getProductsOrderedByExpiry().isEmpty());
        assertTrue(service.getProductsByExpiry().isEmpty());
        assertTrue(service.getProductsWithExpiryStatus(ExpiryStatus.EXPIRED).isEmpty());
        assertTrue(service.getProductsWithExpiryStatus(ExpiryStatus.EXPIRES_TODAY).isEmpty());
        assertTrue(service.getProductsWithExpiryStatus(ExpiryStatus.NEAR_EXPIRY).isEmpty());
        assertTrue(service.getProductsWithExpiryStatus(ExpiryStatus.SAFE).isEmpty());

        EnumMap<ExpiryStatus, Integer> counts = service.getExpiryStatusCounts();
        assertEquals(EnumSet.allOf(ExpiryStatus.class), counts.keySet());
        for (ExpiryStatus expiryStatus : ExpiryStatus.values()) {
            assertEquals(0, counts.get(expiryStatus));
        }
        service.ensureConsistency();
    }

    // ------------------------------ Stock status ------------------------------

    @Test
    void stockBoundaryQuantity0Quantity1LowStockThresholdAndLowStockThresholdPlus1() {
        InventoryService service = new InventoryService();
        int lowStockThreshold = 10;
        service.setLowStockThreshold(lowStockThreshold);

        int[] quantityBoundaries = {0, 1, lowStockThreshold, lowStockThreshold + 1};
        StockStatus[] expectedStatuses = {
                StockStatus.OUT_OF_STOCK,
                StockStatus.LOW_STOCK,
                StockStatus.LOW_STOCK,
                StockStatus.IN_STOCK
        };

        for (int boundaryIndex = 0; boundaryIndex < quantityBoundaries.length; boundaryIndex++) {
            int quantity = quantityBoundaries[boundaryIndex];
            Product product = productWithQuantity("BOUNDARY-" + boundaryIndex, quantity);
            assertEquals(expectedStatuses[boundaryIndex], service.calculateStockStatus(product),
                    "quantity=" + quantity);
        }
    }

    @Test
    void stockBoundaryWhenLowStockThresholdIsOne() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(1);
        assertEquals(StockStatus.OUT_OF_STOCK, service.calculateStockStatus(productWithQuantity("ZERO", 0)));
        assertEquals(StockStatus.LOW_STOCK, service.calculateStockStatus(productWithQuantity("ONE", 1)));
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(productWithQuantity("TWO", 2)));
    }

    @Test
    void stockBoundaryWhenLowStockThresholdIsZeroLowStockIsEmpty() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(0);
        assertEquals(StockStatus.OUT_OF_STOCK, service.calculateStockStatus(productWithQuantity("ZERO", 0)));
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(productWithQuantity("ONE", 1)));
        assertTrue(service.getLowStockProducts().isEmpty()); // empty inventory check

        service.addProduct(productWithQuantity("ZERO-LIST", 0));
        service.addProduct(productWithQuantity("ONE-LIST", 1));
        assertTrue(service.getLowStockProducts().isEmpty());
        assertEquals(List.of("ZERO-LIST"), ids(service.getOutOfStockProducts()));
        assertEquals(List.of("ONE-LIST"), ids(service.getProductsWithStockStatus(StockStatus.IN_STOCK)));
        EnumMap<StockStatus, Integer> counts = service.getStockStatusCounts();
        assertEquals(0, counts.get(StockStatus.LOW_STOCK));
        assertEquals(1, counts.get(StockStatus.OUT_OF_STOCK));
        assertEquals(1, counts.get(StockStatus.IN_STOCK));
    }

    @Test
    void stockValidationRequiresNonNegativeIntegerQuantityAndThreshold() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(10);
        assertEquals(10, service.getInventorySettings().getLowStockThreshold());

        assertThrows(IllegalArgumentException.class, () -> service.setLowStockThreshold(-1));
        assertEquals(10, service.getInventorySettings().getLowStockThreshold());
        assertThrows(IllegalArgumentException.class, () -> service.setLowStockThreshold(Integer.MIN_VALUE));
        assertEquals(10, service.getInventorySettings().getLowStockThreshold());
        // Java int supplies integer values; fractional/non-numeric JSON conversion must be rejected by controller validation.

        Product negativeQuantity = productWithQuantity("NEGATIVE", -1);
        assertThrows(IllegalArgumentException.class, () -> service.calculateStockStatus(negativeQuantity));
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(negativeQuantity));
        assertFalse(service.findProductById("NEGATIVE") != null);
        assertTrue(service.getProductList().stream().allMatch(product -> product.getQuantity() >= 0));

        service.setLowStockThreshold(0);
        assertEquals(0, service.getInventorySettings().getLowStockThreshold());
        service.setLowStockThreshold(30);
        assertEquals(30, service.getInventorySettings().getLowStockThreshold());
    }

    @Test
    void stockFiltersAndSeparateDashboardCountsShareOneBackendClassifier() {
        InventoryService service = new InventoryService();
        service.setLowStockThreshold(10);
        service.addProduct(productWithQuantity("OUT", 0));
        service.addProduct(productWithQuantity("LOW-1", 1));
        service.addProduct(productWithQuantity("LOW-10", 10));
        service.addProduct(productWithQuantity("IN-11", 11));
        service.addProduct(productWithQuantity("IN-100", 100));

        List<String> lowStockIds = List.of("LOW-1", "LOW-10");
        List<String> outOfStockIds = List.of("OUT");
        List<String> inStockIds = List.of("IN-11", "IN-100");
        assertEquals(outOfStockIds, ids(service.getOutOfStockProducts()));
        assertEquals(lowStockIds, ids(service.getLowStockProducts()));
        assertEquals(lowStockIds, ids(service.getProductsWithStockStatus(StockStatus.LOW_STOCK)));
        assertEquals(outOfStockIds, ids(service.getProductsWithStockStatus(StockStatus.OUT_OF_STOCK)));
        assertEquals(inStockIds, ids(service.getProductsWithStockStatus(StockStatus.IN_STOCK)));

        // Low Stock page may show both, but OUT is not counted in LOW_STOCK.
        List<String> combinedDisplayIds = ids(service.getLowStockAndOutOfStockProducts());
        assertEquals(List.of("OUT", "LOW-1", "LOW-10"), combinedDisplayIds);
        assertTrue(combinedDisplayIds.contains("OUT"));
        assertFalse(lowStockIds.contains("OUT"));

        EnumMap<StockStatus, Integer> counts = service.getStockStatusCounts();
        assertEquals(EnumSet.allOf(StockStatus.class), counts.keySet());
        assertEquals(1, counts.get(StockStatus.OUT_OF_STOCK));
        assertEquals(2, counts.get(StockStatus.LOW_STOCK));
        assertEquals(2, counts.get(StockStatus.IN_STOCK));
        assertEquals(5, counts.values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(counts, service.getStockDashboardCounts());

        counts.put(StockStatus.LOW_STOCK, 999);
        assertEquals(2, service.getStockStatusCounts().get(StockStatus.LOW_STOCK));
        assertThrows(IllegalArgumentException.class, () -> service.getProductsWithStockStatus(null));
    }

    @Test
    void emptyInventoryStockChecksReturnEmptyOrZero() {
        InventoryService service = new InventoryService();
        assertTrue(service.getLowStockProducts().isEmpty());
        assertTrue(service.getOutOfStockProducts().isEmpty());
        assertTrue(service.getLowStockAndOutOfStockProducts().isEmpty());
        assertTrue(service.getProductsWithStockStatus(StockStatus.OUT_OF_STOCK).isEmpty());
        assertTrue(service.getProductsWithStockStatus(StockStatus.LOW_STOCK).isEmpty());
        assertTrue(service.getProductsWithStockStatus(StockStatus.IN_STOCK).isEmpty());

        EnumMap<StockStatus, Integer> counts = service.getStockStatusCounts();
        assertEquals(EnumSet.allOf(StockStatus.class), counts.keySet());
        for (StockStatus stockStatus : StockStatus.values()) {
            assertEquals(0, counts.get(stockStatus));
        }
        service.ensureConsistency();
    }

    // --------------------------------- Helpers ---------------------------------

    private static Product productExpiringOn(String productId, LocalDate expiryDate) {
        return new Product(
                productId,
                "Product " + productId,
                "General",
                5,
                BigDecimal.ONE,
                null,
                expiryDate);
    }

    private static Product productWithQuantity(String productId, int quantity) {
        return new Product(
                productId,
                "Product " + productId,
                "General",
                quantity,
                BigDecimal.ONE,
                null,
                LocalDate.now().plusDays(10));
    }

    private static List<String> ids(Iterable<Product> products) {
        ArrayList<String> ids = new ArrayList<>();
        for (Product product : products) {
            ids.add(product.getProductId());
        }
        return ids;
    }
}
