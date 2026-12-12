package edu.hitms.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;
import edu.hitms.inventory.service.InventoryService.ExpiryStatus;
import edu.hitms.inventory.service.InventoryService.StockStatus;

class InventoryServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    // ------------------------------------------------------------------
    // Models and required collection invariants
    // ------------------------------------------------------------------

    @Test
    void productContainsRequiredFieldsAndImmutableId() throws Exception {
        LocalDate expiryDate = TODAY.plusDays(20);
        Product product = new Product(
                "P1", "Rice", "Food", 25, new BigDecimal("49.90"), "Local Supplier", expiryDate);

        assertEquals("P1", product.getProductId());
        assertEquals("Rice", product.getProductName());
        assertEquals("Food", product.getCategory());
        assertEquals(25, product.getQuantity());
        assertEquals(new BigDecimal("49.90"), product.getUnitPrice());
        assertEquals("Local Supplier", product.getSupplierName());
        assertEquals(expiryDate, product.getExpiryDate());
        assertThrows(NoSuchMethodException.class, () -> Product.class.getMethod("setProductId", String.class));
    }

    @Test
    void optionalSupplierNameCanBeOmitted() {
        Product product = productWithQuantity("P1", 5);
        assertNull(product.getSupplierName());

        Product withSupplier = new Product(
                "P2", "Pen", "Stationery", 5, BigDecimal.ONE, TODAY.plusDays(5));
        // This constructor omits supplierName; expiryDate remains correctly aligned.
        assertEquals(TODAY.plusDays(5), withSupplier.getExpiryDate());
        assertNull(withSupplier.getSupplierName());
    }

    @Test
    void restockRequestContainsRequiredFields() {
        LocalDateTime requestDate = LocalDateTime.of(2026, 12, 10, 9, 30);
        RestockRequest request = new RestockRequest("R1", "P1", 15, requestDate);

        assertEquals("R1", request.getRequestId());
        assertEquals("P1", request.getProductId());
        assertEquals(15, request.getRequestedQuantity());
        assertEquals(requestDate, request.getRequestDate());
    }

    @Test
    @SuppressWarnings("unchecked")
    void hashMapArrayListAndPriorityQueueShareIdenticalProductReferences() throws Exception {
        InventoryService service = new InventoryService();
        Product product = product("P1", TODAY.plusDays(3));
        service.addProduct(product);

        Field mapField = InventoryService.class.getDeclaredField("productMap");
        Field listField = InventoryService.class.getDeclaredField("productList");
        Field queueField = InventoryService.class.getDeclaredField("expiryQueue");
        Field restockField = InventoryService.class.getDeclaredField("restockQueue");
        mapField.setAccessible(true);
        listField.setAccessible(true);
        queueField.setAccessible(true);
        restockField.setAccessible(true);

        HashMap<String, Product> productMap = (HashMap<String, Product>) mapField.get(service);
        ArrayList<Product> productList = (ArrayList<Product>) listField.get(service);
        PriorityQueue<Product> expiryQueue = (PriorityQueue<Product>) queueField.get(service);
        Queue<RestockRequest> restockQueue = (Queue<RestockRequest>) restockField.get(service);

        Product sharedProduct = productMap.get("P1");
        assertSame(sharedProduct, productList.get(0));
        assertTrue(queueContainsSameReference(expiryQueue, sharedProduct));
        assertEquals(1, productMap.size());
        assertEquals(1, productList.size());
        assertEquals(1, expiryQueue.size());
        assertTrue(restockQueue instanceof ArrayDeque);
        assertNotSame(product, sharedProduct); // caller's object is not retained

        service.ensureConsistency();
    }

    // ------------------------------------------------------------------
    // PriorityQueue ordering and rebuilding
    // ------------------------------------------------------------------

    @Test
    void expiryQueueUsesEarliestExpiryThenProductIdTieBreaker() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P2", TODAY));
        service.addProduct(product("P0", TODAY.plusDays(1)));
        service.addProduct(product("P1", TODAY));
        service.addProduct(product("P3", TODAY.minusDays(1)));
        service.addProduct(product("P4", TODAY));
        service.addProduct(product("P5", TODAY.plusDays(1)));

        List<String> orderedIds = ids(service.getProductsByExpiry());
        assertEquals(List.of("P3", "P1", "P2", "P4", "P0", "P5"), orderedIds);
        service.ensureConsistency();
    }

    @Test
    void expiryDateChangeRebuildsPriorityQueueInUpdateExpiryDate() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY));
        service.addProduct(product("P2", TODAY.plusDays(1)));
        service.addProduct(product("P3", TODAY.plusDays(2)));

        service.updateExpiryDate("P3", TODAY.minusDays(1));

        assertEquals(List.of("P3", "P1", "P2"), ids(service.getProductsByExpiry()));
        service.ensureConsistency();
    }

    @Test
    void expiryDateChangeRebuildsPriorityQueueInFullUpdate() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY));
        service.addProduct(product("P2", TODAY.plusDays(1)));
        service.addProduct(product("P3", TODAY.plusDays(2)));

        Product updated = service.getProduct("P3");
        updated.setExpiryDate(TODAY.minusDays(1));
        updated.setQuantity(99); // Another field changes too; expiry triggers rebuild.
        service.updateProduct("P3", updated);

        assertEquals(List.of("P3", "P1", "P2"), ids(service.getProductsByExpiry()));
        assertEquals(99, service.getProduct("P3").getQuantity());
        service.ensureConsistency();
    }

    @Test
    void nonExpiryUpdatesPreserveSharedReferenceAndDoNotRequireHeapDamage() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY));
        service.addProduct(product("P2", TODAY.plusDays(1)));

        Product updated = service.getProduct("P1");
        updated.setProductName("Updated name");
        updated.setCategory("Updated category");
        updated.setQuantity(50);
        updated.setUnitPrice(new BigDecimal("12.50"));
        updated.setSupplierName("Updated supplier");
        service.updateProduct("P1", updated); // expiryDate is unchanged.

        Product current = service.getProduct("P1");
        assertEquals("Updated name", current.getProductName());
        assertEquals("Updated category", current.getCategory());
        assertEquals(50, current.getQuantity());
        assertEquals(new BigDecimal("12.50"), current.getUnitPrice());
        assertEquals("Updated supplier", current.getSupplierName());
        service.ensureConsistency();
    }

    @Test
    void deletionRemovesProductAndRebuildsPriorityQueueWithoutStaleReferences() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY));
        service.addProduct(product("P2", TODAY.plusDays(1)));
        service.addProduct(product("P3", TODAY.plusDays(2)));

        assertTrue(service.deleteProduct("P1"));
        assertFalse(service.deleteProduct("P1"));
        assertNull(service.getProduct("P1"));
        assertEquals(List.of("P2", "P3"), ids(service.getProductsByExpiry()));
        assertEquals(List.of("P2", "P3"), ids(service.getProductList().stream()
                .sorted(InventoryService.EXPIRY_ORDER)
                .toList())); // Harmless extra check; no internals are exposed.
        service.ensureConsistency();
    }

    @Test
    void productIdCannotBeChangedOrReusedUnlessOriginalWasDeleted() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY));

        assertThrows(IllegalArgumentException.class, () -> service.addProduct(product("P1", TODAY)));
        Product differentIdUpdate = service.getProduct("P1");
        // Product has no setProductId; construct an update with a different immutable ID.
        Product invalidUpdate = new Product(
                "P2", "Name", "Category", 1, BigDecimal.ONE, TODAY);
        assertThrows(IllegalArgumentException.class, () -> service.updateProduct("P1", invalidUpdate));
        assertNotSame(differentIdUpdate, invalidUpdate);

        service.deleteProduct("P1");
        service.addProduct(product("P1", TODAY.plusDays(1)));
        service.ensureConsistency();
    }

    // ------------------------------------------------------------------
    // Validation occurs before application state changes
    // ------------------------------------------------------------------

    @Test
    void invalidProductsAreRejectedWithoutChangingExistingInventory() {
        InventoryService service = new InventoryService();
        service.addProduct(product("SAFE", TODAY));

        ArrayList<Product> invalidProducts = new ArrayList<>();
        invalidProducts.add(null);
        invalidProducts.add(new Product(null, "Name", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product(" ", "Name", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", " ", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", null, 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", -1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", 1, null, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", 1, new BigDecimal("-0.01"), TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", 1, BigDecimal.ONE, null));

        for (Product invalidProduct : invalidProducts) {
            assertThrows(IllegalArgumentException.class, () -> service.addProduct(invalidProduct));
            assertEquals(1, service.getProductList().size());
            assertEquals("Product SAFE", service.getProduct("SAFE").getProductName());
            service.ensureConsistency();
        }
    }

    @Test
    void invalidUpdateIsAtomicAndLeavesOriginalProductUnchanged() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY));
        Product before = service.getProduct("P1");

        Product invalidUpdate = service.getProduct("P1");
        invalidUpdate.setProductName("Should not be applied");
        invalidUpdate.setExpiryDate(TODAY.minusDays(5));
        invalidUpdate.setUnitPrice(new BigDecimal("-1"));

        assertThrows(IllegalArgumentException.class, () -> service.updateProduct("P1", invalidUpdate));
        assertEquals(before.getProductName(), service.getProduct("P1").getProductName());
        assertEquals(before.getExpiryDate(), service.getProduct("P1").getExpiryDate());
        assertEquals(before.getUnitPrice(), service.getProduct("P1").getUnitPrice());
        service.ensureConsistency();

        Product validUpdate = service.getProduct("P1");
        validUpdate.setExpiryDate(TODAY.plusDays(1));
        assertThrows(IllegalArgumentException.class,
                () -> service.updateExpiryDate("P1", null));
        assertEquals(before.getExpiryDate(), service.getProduct("P1").getExpiryDate());
    }

    @Test
    void validProductBoundariesIncludeZeroQuantityPriceExpiredDateAndOptionalSupplier() {
        InventoryService service = new InventoryService();
        Product product = new Product(
                "P1", "Name", "Category", 0, BigDecimal.ZERO, null, TODAY.minusDays(100));
        product.setSupplierName(null);
        service.addProduct(product); // Expired inventory is still validly stored.
        service.ensureConsistency();
    }

    // ------------------------------------------------------------------
    // External mutation protection
    // ------------------------------------------------------------------

    @Test
    void internalProductsCannotBeModifiedThroughCallerReferencesOrSnapshots() {
        InventoryService service = new InventoryService();
        Product callerProduct = product("P1", TODAY.plusDays(10));
        callerProduct.setProductName("Original");
        callerProduct.setQuantity(5);
        service.addProduct(callerProduct);

        callerProduct.setProductName("Caller mutation");
        callerProduct.setExpiryDate(TODAY.minusDays(10));
        callerProduct.setQuantity(500);
        assertEquals("Original", service.getProduct("P1").getProductName());
        assertEquals(TODAY.plusDays(10), service.getProduct("P1").getExpiryDate());
        assertEquals(5, service.getProduct("P1").getQuantity());

        Product returnedCopy = service.getProduct("P1");
        returnedCopy.setProductName("Returned mutation");
        returnedCopy.setExpiryDate(TODAY.minusDays(10));
        returnedCopy.setQuantity(999);
        assertEquals("Original", service.getProduct("P1").getProductName());
        assertEquals(TODAY.plusDays(10), service.getProduct("P1").getExpiryDate());
        assertEquals(5, service.getProduct("P1").getQuantity());

        ArrayList<Product> listSnapshot = service.getProductList();
        Product listElement = listSnapshot.get(0);
        listElement.setProductName("List mutation");
        listSnapshot.clear();
        assertEquals(1, service.getProductList().size());
        assertEquals("Original", service.getProduct("P1").getProductName());

        ArrayList<Product> expirySnapshot = service.getProductsByExpiry();
        expirySnapshot.get(0).setExpiryDate(TODAY.minusDays(10));
        expirySnapshot.clear();
        service.ensureConsistency();
    }

    // ------------------------------------------------------------------
    // Expiry/stock calculations and configurable settings
    // ------------------------------------------------------------------

    @Test
    void inventorySettingsHaveRequiredDefaultsAndCanBeConfigured() {
        InventorySettings settings = new InventorySettings();
        assertEquals(10, settings.getLowStockThreshold());
        assertEquals(30, settings.getExpiryWarningDays());
        assertEquals(10, InventorySettings.DEFAULT_LOW_STOCK_THRESHOLD);
        assertEquals(30, InventorySettings.DEFAULT_EXPIRY_WARNING_DAYS);

        settings.setLowStockThreshold(25);
        settings.setExpiryWarningDays(14);
        assertEquals(25, settings.getLowStockThreshold());
        assertEquals(14, settings.getExpiryWarningDays());

        assertThrows(IllegalArgumentException.class, () -> settings.setLowStockThreshold(-1));
        assertEquals(25, settings.getLowStockThreshold());
        assertThrows(IllegalArgumentException.class, () -> settings.setExpiryWarningDays(-1));
        assertEquals(14, settings.getExpiryWarningDays());
    }

    @Test
    void inventoryServiceReadsAndUpdatesConfiguredSettingsWithoutLeakingReferences() {
        InventorySettings settings = new InventorySettings(3, 7);
        InventoryService service = new InventoryService(settings);
        assertEquals(3, service.getInventorySettings().getLowStockThreshold());
        assertEquals(7, service.getInventorySettings().getExpiryWarningDays());

        settings.setLowStockThreshold(100); // constructor made a defensive copy
        assertEquals(3, service.getInventorySettings().getLowStockThreshold());

        InventorySettings returnedSettings = service.getInventorySettings();
        returnedSettings.setLowStockThreshold(100);
        assertEquals(3, service.getInventorySettings().getLowStockThreshold());

        service.setLowStockThreshold(4);
        service.setExpiryWarningDays(8);
        assertEquals(4, service.getInventorySettings().getLowStockThreshold());
        assertEquals(8, service.getInventorySettings().getExpiryWarningDays());

        InventorySettings replacement = new InventorySettings(5, 9);
        service.setInventorySettings(replacement);
        replacement.setLowStockThreshold(50);
        assertEquals(5, service.getInventorySettings().getLowStockThreshold());

        assertThrows(IllegalArgumentException.class, () -> service.setLowStockThreshold(-1));
        assertEquals(5, service.getInventorySettings().getLowStockThreshold());
        assertThrows(IllegalArgumentException.class, () -> service.setExpiryWarningDays(-1));
        assertEquals(9, service.getInventorySettings().getExpiryWarningDays());
    }

    @Test
    void expiryStatusIncludesExpiredTodayNearExpiryBoundaryAndSafe() {
        InventoryService service = new InventoryService(); // expiryWarningDays = 30

        assertEquals(ExpiryStatus.EXPIRED,
                service.calculateExpiryStatus(product("P1", TODAY.minusDays(1)), TODAY));
        assertEquals(ExpiryStatus.EXPIRES_TODAY,
                service.calculateExpiryStatus(product("P1", TODAY), TODAY));
        assertEquals(ExpiryStatus.NEAR_EXPIRY,
                service.calculateExpiryStatus(product("P1", TODAY.plusDays(1)), TODAY));
        assertEquals(ExpiryStatus.NEAR_EXPIRY,
                service.calculateExpiryStatus(product("P1", TODAY.plusDays(30)), TODAY));
        assertEquals(ExpiryStatus.SAFE,
                service.calculateExpiryStatus(product("P1", TODAY.plusDays(31)), TODAY));

        service.setExpiryWarningDays(0);
        assertEquals(ExpiryStatus.EXPIRES_TODAY,
                service.calculateExpiryStatus(product("P1", TODAY), TODAY));
        assertEquals(ExpiryStatus.SAFE,
                service.calculateExpiryStatus(product("P1", TODAY.plusDays(1)), TODAY));
    }

    @Test
    void stockStatusIncludesOutOfStockLowStockThresholdAndInStock() {
        InventoryService service = new InventoryService(); // lowStockThreshold = 10

        assertEquals(StockStatus.OUT_OF_STOCK, service.calculateStockStatus(productWithQuantity("P1", 0)));
        assertEquals(StockStatus.LOW_STOCK, service.calculateStockStatus(productWithQuantity("P1", 1)));
        assertEquals(StockStatus.LOW_STOCK, service.calculateStockStatus(productWithQuantity("P1", 10)));
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(productWithQuantity("P1", 11)));

        service.setLowStockThreshold(0);
        assertEquals(StockStatus.OUT_OF_STOCK, service.calculateStockStatus(productWithQuantity("P1", 0)));
        assertEquals(StockStatus.IN_STOCK, service.calculateStockStatus(productWithQuantity("P1", 1)));
    }

    // ------------------------------------------------------------------
    // FIFO restock queue and synchronization
    // ------------------------------------------------------------------

    @Test
    void restockRequestsAreProcessedFifoByEnqueueOrderNotRequestDate() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY.plusDays(10)));
        service.addProduct(product("P2", TODAY.plusDays(10)));
        RestockRequest firstArrival = new RestockRequest(
                "R1", "P1", 5, LocalDateTime.of(2026, 12, 10, 12, 0));
        RestockRequest secondArrivalEarlierDate = new RestockRequest(
                "R2", "P1", 3, LocalDateTime.of(2026, 12, 1, 9, 0));
        RestockRequest thirdArrival = new RestockRequest(
                "R3", "P2", 7, LocalDateTime.of(2026, 12, 10, 13, 0));

        service.enqueueRestockRequest(firstArrival);
        service.enqueueRestockRequest(secondArrivalEarlierDate);
        service.enqueueRestockRequest(thirdArrival);

        assertEquals(List.of("R1", "R2", "R3"),
                service.getRestockRequests().stream().map(RestockRequest::getRequestId).toList());
        assertEquals("R1", service.peekRestockRequest().getRequestId());
        assertEquals("R1", service.peekRestockRequest().getRequestId()); // peek does not remove
        assertEquals("R1", service.removeNextRestockRequest().getRequestId());
        assertEquals("R2", service.removeNextRestockRequest().getRequestId());
        assertEquals("R3", service.removeNextRestockRequest().getRequestId());
        assertNull(service.removeNextRestockRequest());
        assertNull(service.peekRestockRequest());
        service.ensureConsistency();
    }

    @Test
    void invalidRestockRequestsDoNotChangeQueue() {
        InventoryService service = new InventoryService();
        service.addProduct(product("P1", TODAY.plusDays(10)));
        service.enqueueRestockRequest(new RestockRequest("R1", "P1", 1, LocalDateTime.now()));
        int originalSize = service.getRestockRequests().size();

        ArrayList<RestockRequest> invalidRequests = new ArrayList<>();
        invalidRequests.add(null);
        invalidRequests.add(new RestockRequest(" ", "P1", 1, LocalDateTime.now()));
        invalidRequests.add(new RestockRequest("R2", " ", 1, LocalDateTime.now()));
        invalidRequests.add(new RestockRequest("R2", "P1", 0, LocalDateTime.now()));
        invalidRequests.add(new RestockRequest("R2", "P1", -1, LocalDateTime.now()));
        invalidRequests.add(new RestockRequest("R2", "P1", 1, null));
        invalidRequests.add(new RestockRequest("R1", "P1", 1, LocalDateTime.now())); // duplicate ID

        for (RestockRequest invalidRequest : invalidRequests) {
            assertThrows(IllegalArgumentException.class, () -> service.enqueueRestockRequest(invalidRequest));
            assertEquals(originalSize, service.getRestockRequests().size());
            service.ensureConsistency();
        }
    }

    @Test
    void concurrentSharedCollectionOperationsRemainConsistent() throws Exception {
        InventoryService service = new InventoryService();
        int threadCount = 8;
        int productsPerThread = 25;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        try {
            ArrayList<Future<?>> futures = new ArrayList<>();
            for (int threadIndex = 0; threadIndex < threadCount; threadIndex++) {
                final int currentThread = threadIndex;
                futures.add(executor.submit(() -> {
                    for (int productIndex = 0; productIndex < productsPerThread; productIndex++) {
                        String productId = "T" + currentThread + "-P" + productIndex;
                        service.addProduct(productWithQuantity(productId, productIndex));
                    }
                }));
            }
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(threadCount * productsPerThread, service.getProductList().size());
        service.ensureConsistency();
    }

    // ------------------------------------------------------------------
    // Test helpers
    // ------------------------------------------------------------------

    private static Product product(String productId, LocalDate expiryDate) {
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
                TODAY.plusDays(10));
    }

    private static boolean queueContainsSameReference(Iterable<Product> products, Product wanted) {
        for (Product product : products) {
            if (product == wanted) {
                return true;
            }
        }
        return false;
    }

    private static List<String> ids(Iterable<Product> products) {
        ArrayList<String> ids = new ArrayList<>();
        for (Product product : products) {
            ids.add(product.getProductId());
        }
        return ids;
    }
}
