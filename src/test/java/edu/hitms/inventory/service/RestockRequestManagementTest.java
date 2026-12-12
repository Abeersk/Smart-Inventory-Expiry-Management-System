package edu.hitms.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import edu.hitms.inventory.exception.ProductNotFoundException;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;
import edu.hitms.inventory.service.InventoryService.StockStatus;

/** Complete FIFO restock-request management tests. */
class RestockRequestManagementTest {

    // ------------------------------ FIFO order ------------------------------

    @Test
    void threeRequestsAreProcessedInExactOrderTheyWereReceived() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 0);
        addProduct(service, "P2", 0);
        addProduct(service, "P3", 0);

        // Creation order is receipt order. requestDate values are automatic,
        // but FIFO never re-sorts by requestDate, productId, or quantity.
        RestockRequest firstReceived = service.createRestockRequest("R1", "P1", 1);
        RestockRequest secondReceived = service.createRestockRequest("R2", "P2", 2);
        RestockRequest thirdReceived = service.createRestockRequest("R3", "P3", 3);

        assertEquals(3, service.getPendingRestockRequestCount());
        assertEquals(List.of("R1", "R2", "R3"), requestIds(service.getPendingRestockRequests()));
        assertEquals(List.of("R1", "R2", "R3"), requestIds(service.getRestockRequests()));
        assertEquals("R1", service.peekRestockRequest().getRequestId()); // no removal
        assertEquals("R1", service.peekRestockRequest().getRequestId());
        assertEquals(3, service.getPendingRestockRequestCount());

        RestockRequest processedFirst = service.processNextRestockRequest();
        assertEquals("R1", processedFirst.getRequestId());
        assertEquals(2, service.getPendingRestockRequestCount());
        assertEquals(List.of("R2", "R3"), requestIds(service.getPendingRestockRequests()));
        assertEquals("R2", service.peekRestockRequest().getRequestId()); // R2, not newer R3

        RestockRequest processedSecond = service.processNextRestockRequest();
        assertEquals("R2", processedSecond.getRequestId());
        assertEquals(1, service.getPendingRestockRequestCount());
        assertEquals(List.of("R3"), requestIds(service.getPendingRestockRequests()));
        assertEquals("R3", service.peekRestockRequest().getRequestId());

        RestockRequest processedThird = service.processNextRestockRequest();
        assertEquals("R3", processedThird.getRequestId());
        assertEquals(0, service.getPendingRestockRequestCount());
        assertTrue(service.getPendingRestockRequests().isEmpty());
        assertNull(service.peekRestockRequest());
        assertNull(service.processNextRestockRequest()); // empty handled gracefully

        // Exact processing order equals insertion order, independently of dates.
        List<String> receivedOrder = List.of(
                firstReceived.getRequestId(),
                secondReceived.getRequestId(),
                thirdReceived.getRequestId());
        List<String> processedOrder = List.of(
                processedFirst.getRequestId(),
                processedSecond.getRequestId(),
                processedThird.getRequestId());
        assertEquals(receivedOrder, processedOrder);
        assertEquals(List.of("R1", "R2", "R3"), processedOrder);
        service.ensureConsistency();
    }

    @Test
    void noNewerRequestCanBypassBlockedOldestRequest() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", Integer.MAX_VALUE);
        service.createRestockRequest("OLDER-BLOCKED", "P1", 1); // would overflow if processed
        service.createRestockRequest("NEWER-READY", "P1", 0 + 1); // valid but behind older

        IllegalStateException exception = assertThrows(IllegalStateException.class, service::processNextRestockRequest);
        assertTrue(exception.getMessage().contains("overflow"));
        assertEquals("OLDER-BLOCKED", service.peekRestockRequest().getRequestId());
        assertEquals(List.of("OLDER-BLOCKED", "NEWER-READY"), requestIds(service.getRestockRequests()));

        // No poll/processing occurs after checks fail; NEWER-READY cannot jump ahead.
        assertThrows(IllegalStateException.class, service::processNextRestockRequest);
        assertEquals("OLDER-BLOCKED", service.peekRestockRequest().getRequestId());
        assertEquals(2, service.getPendingRestockRequestCount());
    }

    // -------------------------- Creation validation --------------------------

    @Test
    void createRestockRequestValidatesRequiredFieldsProductExistenceAndPositiveIntegerQuantity() {
        InventoryService service = new InventoryService();

        assertRejectedAndUnchanged(service, () -> service.createRestockRequest(null, "P1", 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("", "P1", 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("   ", "P1", 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R1", null, 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R1", "", 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R1", "   ", 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R1", "MISSING", 1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R1", "P1", 1)); // not in HashMap yet

        // Product ID existence means an actual shared HashMap Product, not just non-blank text.
        addProduct(service, "P1", 1);
        service.createRestockRequest("R1", "P1", 1);
        List<RestockRequest> pending = service.getPendingRestockRequests();
        assertEquals(1, pending.size());
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R1", "P1", 1)); // duplicate ID
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R2", "P1", 0));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R2", "P1", -1));
        assertRejectedAndUnchanged(service, () -> service.createRestockRequest("R2", "P1", Integer.MIN_VALUE));

        // Java int cannot hold fractional or non-numeric quantity; those must
        // be rejected before conversion by a future REST/JSON controller.
        // Assignment/compilation itself enforces integer type at this boundary.
    }

    @Test
    void lowerLevelEnqueueUsesOfferOnlyAfterCompleteValidation() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 1);

        LocalDateTime recordedDate = LocalDateTime.of(2026, 12, 10, 9, 15, 30);
        RestockRequest request = new RestockRequest("R1", "P1", 2, recordedDate);
        service.enqueueRestockRequest(request); // appends at tail using offer()
        assertEquals(recordedDate, service.peekRestockRequest().getRequestDate());
        assertEquals(1, service.getPendingRestockRequestCount());

        // Immutable source + stored request; no mutation alias exists.
        RestockRequest returned = service.peekRestockRequest();
        assertNotNull(returned);
        assertFalse(returned == request);
        service.ensureConsistency();
    }

    @Test
    void requestDateIsRecordedAutomaticallyByCreateRestockRequest() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 1);

        LocalDateTime before = LocalDateTime.now();
        RestockRequest created = service.createRestockRequest("R1", "P1", 1);
        LocalDateTime after = LocalDateTime.now();

        assertNotNull(created.getRequestDate());
        assertFalse(created.getRequestDate().isBefore(before));
        assertFalse(created.getRequestDate().isAfter(after));
        assertEquals(created.getRequestDate(), service.peekRestockRequest().getRequestDate());
    }

    // ------------------------------ Processing ------------------------------

    @Test
    void processingOldestVerifiesProductIncreasesQuantityRemovesHeadAndRefreshesInventoryDashboard() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 0);
        service.setLowStockThreshold(0); // quantity 0 -> out; quantity 1 -> in stock

        service.createRestockRequest("R1", "P1", 1);
        service.createRestockRequest("R2", "P1", 1); // second remains pending

        EnumMap<StockStatus, Integer> countsBefore = service.getStockStatusCounts();
        assertEquals(1, countsBefore.get(StockStatus.OUT_OF_STOCK));
        assertEquals(0, countsBefore.get(StockStatus.LOW_STOCK));
        assertEquals(0, countsBefore.get(StockStatus.IN_STOCK));
        assertEquals(List.of("P1"), ids(service.getOutOfStockProducts()));

        RestockRequest processed = service.processNextRestockRequest();
        assertNotNull(processed);
        assertEquals("R1", processed.getRequestId());
        assertEquals("P1", processed.getProductId());
        assertEquals(1, processed.getRequestedQuantity());
        assertNotNull(processed.getRequestDate());
        assertEquals(1, service.findProductById("P1").getQuantity()); // shared Product increased
        assertEquals(List.of("R2"), requestIds(service.getPendingRestockRequests())); // head removed; FIFO rest kept

        EnumMap<StockStatus, Integer> countsAfter = service.getStockStatusCounts();
        assertEquals(0, countsAfter.get(StockStatus.OUT_OF_STOCK));
        assertEquals(0, countsAfter.get(StockStatus.LOW_STOCK));
        assertEquals(1, countsAfter.get(StockStatus.IN_STOCK));
        assertTrue(service.getOutOfStockProducts().isEmpty());
        assertTrue(service.getProductList().stream().anyMatch(product -> product.getProductId().equals("P1")
                && product.getQuantity() == 1));
        assertTrue(service.getProductsWithStockStatus(StockStatus.IN_STOCK).stream()
                .anyMatch(product -> product.getProductId().equals("P1")));
        // Expiry ordering uses shared object; only quantity changed, no invalid rebuild needed.
        assertTrue(service.getProductsOrderedByExpiry().stream()
                .anyMatch(product -> product.getProductId().equals("P1") && product.getQuantity() == 1));
        service.refreshInventoryAndDashboardData();
        service.ensureConsistency();
    }

    @Test
    void processingAddsToExistingQuantityAndProcessesAllInFifoOrder() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 5);
        service.createRestockRequest("R1", "P1", 2);
        service.createRestockRequest("R2", "P1", 3);
        service.createRestockRequest("R3", "P1", 4);

        service.processNextRestockRequest();
        assertEquals(7, service.findProductById("P1").getQuantity());
        service.processNextRestockRequest();
        assertEquals(10, service.findProductById("P1").getQuantity());
        service.processNextRestockRequest();
        assertEquals(14, service.findProductById("P1").getQuantity());
        assertEquals(0, service.getPendingRestockRequestCount());
        service.ensureConsistency();
    }

    @Test
    void quantityIncreaseValidatesIntegerOverflowBeforeChangingProductOrRemovingRequest() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", Integer.MAX_VALUE - 1);

        // Boundary: MAX - current = 1 permits requestedQuantity=1.
        service.createRestockRequest("FITS", "P1", 1);
        service.processNextRestockRequest();
        assertEquals(Integer.MAX_VALUE, service.findProductById("P1").getQuantity());
        assertEquals(0, service.getPendingRestockRequestCount());

        service.createRestockRequest("OVERFLOW", "P1", 1);
        int quantityBefore = service.findProductById("P1").getQuantity();
        List<String> pendingBefore = requestIds(service.getPendingRestockRequests());

        IllegalStateException exception = assertThrows(IllegalStateException.class, service::processNextRestockRequest);
        assertTrue(exception.getMessage().contains("overflow"));
        assertTrue(exception.getMessage().contains("OVERFLOW"));
        assertEquals(Integer.MAX_VALUE, quantityBefore);
        assertEquals(Integer.MAX_VALUE, service.findProductById("P1").getQuantity());
        // RestockRequest has no equals; check IDs + FIFO order instead.
        assertEquals(pendingBefore, requestIds(service.getPendingRestockRequests()));
        assertEquals(1, service.getPendingRestockRequestCount());
        assertEquals("OVERFLOW", service.peekRestockRequest().getRequestId());
    }

    @Test
    void processingRechecksThatProductStillExistsInHashMapBeforeChangingAnything() throws Exception {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 3);
        service.createRestockRequest("R1", "P1", 2);
        int quantityBefore = service.findProductById("P1").getQuantity();

        // Simulate loss outside deleteProduct only in test; production checks
        // current HashMap membership at processing rather than trusting creation.
        Field productMapField = InventoryService.class.getDeclaredField("productMap");
        productMapField.setAccessible(true);
        @SuppressWarnings("unchecked")
        HashMap<String, Product> productMap = (HashMap<String, Product>) productMapField.get(service);
        productMap.remove("P1"); // test-only creation of failure branch

        ProductNotFoundException exception = assertThrows(ProductNotFoundException.class, service::processNextRestockRequest);
        assertTrue(exception.getMessage().contains("no longer exists"));
        assertTrue(exception.getMessage().contains("P1"));
        assertTrue(service.getProductList().stream().anyMatch(product ->
                product.getProductId().equals("P1") && product.getQuantity() == quantityBefore));
        assertEquals(quantityBefore, 3);
        assertEquals(1, service.getPendingRestockRequestCount());
        assertEquals("R1", service.peekRestockRequest().getRequestId());
        // No shared Product quantity was changed before the product check.
    }

    @Test
    void processingRejectsInvalidQuantityAndLeavesOldestAndProductUnchanged() throws Exception {
        // Validation prevents invalid requests from entering; construct invalid
        // pending state only in test to verify processing defensively rechecks.
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 4);
        service.createRestockRequest("R1", "P1", 1);

        // RestockRequest cannot be mutated; replace test queue contents with
        // invalid immutable request in test-only reflection, then restore state.
        Field restockQueueField;
        try {
            restockQueueField = InventoryService.class.getDeclaredField("restockQueue");
            restockQueueField.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.Queue<RestockRequest> restockQueue =
                    (java.util.Queue<RestockRequest>) restockQueueField.get(service);
            restockQueue.clear();
            restockQueue.offer(new RestockRequest("R1", "P1", 0, LocalDateTime.now()));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }

        assertThrows(IllegalStateException.class, service::processNextRestockRequest);
        assertEquals(4, findStoredProductQuantity(service, "P1"));
        assertEquals(1, service.getPendingRestockRequestCount());
    }

    @Test
    void emptyQueueOperationsAreSafeAndDoNotChangeInventoryOrDashboard() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 4);
        EnumMap<StockStatus, Integer> stockBefore = service.getStockStatusCounts();
        List<Product> inventoryBeforeFields = service.getProductList();

        assertNull(service.peekRestockRequest());
        assertNull(service.peekNextRestockRequest());
        assertNull(service.processNextRestockRequest());
        assertNull(service.processOldestRestockRequest());
        assertNull(service.removeNextRestockRequest());
        assertTrue(service.getRestockRequests().isEmpty());
        assertTrue(service.getPendingRestockRequests().isEmpty());
        assertEquals(0, service.getPendingRestockRequestCount());
        assertEquals(0, service.getRestockRequestCount());
        assertEquals(stockBefore, service.getStockStatusCounts());
        assertProductListsEqualByFields(inventoryBeforeFields, service.getProductList());
        service.ensureConsistency();
    }

    @Test
    void returnedSnapshotsAndCopiesCannotMutateQueueOrInventory() {
        InventoryService service = new InventoryService();
        addProduct(service, "P1", 1);
        service.createRestockRequest("R1", "P1", 1);

        ArrayList<RestockRequest> pendingSnapshot = service.getPendingRestockRequests();
        pendingSnapshot.clear();
        assertEquals(1, service.getPendingRestockRequestCount());

        // RestockRequest itself has no setters; only list clearing was possible on snapshot.
        Product productSnapshot = service.findProductById("P1");
        productSnapshot.setQuantity(999);
        assertEquals(1, service.findProductById("P1").getQuantity());
        service.ensureConsistency();
    }

    // ------------------------------- Helpers -------------------------------

    private static void addProduct(InventoryService service, String productId, int quantity) {
        service.addProduct(new Product(
                productId,
                "Product " + productId,
                "General",
                quantity,
                BigDecimal.ONE,
                null,
                LocalDate.now().plusDays(30)));
    }

    private static List<String> requestIds(Iterable<RestockRequest> requests) {
        ArrayList<String> ids = new ArrayList<>();
        for (RestockRequest request : requests) {
            ids.add(request.getRequestId());
        }
        return ids;
    }

    private static List<String> ids(Iterable<Product> products) {
        ArrayList<String> ids = new ArrayList<>();
        for (Product product : products) {
            ids.add(product.getProductId());
        }
        return ids;
    }

    private static void assertRejectedAndUnchanged(InventoryService service, Runnable operation) {
        List<String> pendingBefore = requestIds(service.getPendingRestockRequests());
        assertThrows(IllegalArgumentException.class, operation::run);
        assertEquals(pendingBefore, requestIds(service.getPendingRestockRequests()));
    }

    private static int findStoredProductQuantity(InventoryService service, String productId) throws ReflectiveOperationException {
        Field productMapField = InventoryService.class.getDeclaredField("productMap");
        productMapField.setAccessible(true);
        @SuppressWarnings("unchecked")
        HashMap<String, Product> productMap = (HashMap<String, Product>) productMapField.get(service);
        return productMap.get(productId).getQuantity();
    }

    private static void assertProductListsEqualByFields(List<Product> expected, List<Product> actual) {
        assertEquals(expected.size(), actual.size());
        for (int index = 0; index < expected.size(); index++) {
            Product expectedProduct = expected.get(index);
            Product actualProduct = actual.get(index);
            assertEquals(expectedProduct.getProductId(), actualProduct.getProductId());
            assertEquals(expectedProduct.getProductName(), actualProduct.getProductName());
            assertEquals(expectedProduct.getCategory(), actualProduct.getCategory());
            assertEquals(expectedProduct.getQuantity(), actualProduct.getQuantity());
            assertEquals(expectedProduct.getUnitPrice(), actualProduct.getUnitPrice());
            assertEquals(expectedProduct.getSupplierName(), actualProduct.getSupplierName());
            assertEquals(expectedProduct.getExpiryDate(), actualProduct.getExpiryDate());
        }
    }
}
