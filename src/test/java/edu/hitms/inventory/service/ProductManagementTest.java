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
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;

import org.junit.jupiter.api.Test;

import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;
import edu.hitms.inventory.service.InventoryService.ExpiryStatus;

/** Complete product-management tests for this development phase. */
class ProductManagementTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    // ------------------------------ Insertion ------------------------------

    @Test
    void addProductValidatesEveryRequiredFieldAndRejectsDuplicateIdsWithoutChanges() {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "Original", TODAY.plusDays(10)));
        Product original = service.findProductById("P1");

        ArrayList<Product> invalidProducts = new ArrayList<>();
        invalidProducts.add(null);
        invalidProducts.add(new Product(null, "Name", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("", "Name", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("   ", "Name", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", null, "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "   ", "Category", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", null, 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "   ", 1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", -1, BigDecimal.ONE, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", 1, null, TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", 1, new BigDecimal("-0.01"), TODAY));
        invalidProducts.add(new Product("BAD", "Name", "Category", 1, BigDecimal.ONE, null));

        for (Product invalidProduct : invalidProducts) {
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> service.addProduct(invalidProduct));
            assertFalse(exception.getMessage() == null || exception.getMessage().isBlank());
            assertEquals(1, service.getProductList().size());
            assertProductUnchanged(original, service.findProductById("P1"));
            service.ensureConsistency();
        }

        Product duplicate = namedProduct("P1", "Duplicate must not replace original", TODAY);
        assertThrows(IllegalArgumentException.class, () -> service.addProduct(duplicate));
        assertProductUnchanged(original, service.findProductById("P1"));
        assertNull(service.findProductById("BAD"));

        // Java LocalDate rejects invalid calendar dates before service insertion.
        assertThrows(DateTimeException.class, () -> LocalDate.of(2026, 2, 30));
    }

    @Test
    void validInsertionStoresZeroQuantityZeroPriceExpiredDateAndOptionalSupplier() {
        InventoryService service = new InventoryService();
        Product expired = new Product(
                "OLD", "Expired item", "Archive", 0, BigDecimal.ZERO, null, TODAY.minusDays(1));
        service.addProduct(expired); // supplierName omitted/null; expired inventory allowed.

        Product returned = service.findProductById("OLD");
        assertEquals(0, returned.getQuantity());
        assertEquals(0, BigDecimal.ZERO.compareTo(returned.getUnitPrice()));
        assertNull(returned.getSupplierName());
        assertEquals(TODAY.minusDays(1), returned.getExpiryDate());
        assertTrue(service.isExpired(returned));
        assertEquals(ExpiryStatus.EXPIRED, service.calculateExpiryStatus(returned, TODAY));
        service.ensureConsistency();
    }

    @Test
    @SuppressWarnings("unchecked")
    void insertionInsertsOneSharedReferenceIntoHashMapArrayListAndPriorityQueue() throws Exception {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "Shared", TODAY.plusDays(3)));

        Field mapField = InventoryService.class.getDeclaredField("productMap");
        Field listField = InventoryService.class.getDeclaredField("productList");
        Field queueField = InventoryService.class.getDeclaredField("expiryQueue");
        mapField.setAccessible(true);
        listField.setAccessible(true);
        queueField.setAccessible(true);

        HashMap<String, Product> productMap = (HashMap<String, Product>) mapField.get(service);
        ArrayList<Product> productList = (ArrayList<Product>) listField.get(service);
        PriorityQueue<Product> expiryQueue = (PriorityQueue<Product>) queueField.get(service);

        Product sharedProduct = productMap.get("P1");
        assertSame(sharedProduct, productList.get(0));
        assertSame(sharedProduct, findSameReference(expiryQueue, sharedProduct));
        service.ensureConsistency();
    }

    // ------------------------------ Searching ------------------------------

    @Test
    void findProductByIdUsesUniqueIdAndReturnsSafeCopyOrNull() {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "Apple Pie", TODAY.plusDays(4)));
        service.addProduct(namedProduct("P2", "Apple Pie", TODAY.plusDays(4)));

        Product found = service.findProductById("P1"); // unique ID, not name
        assertEquals("P1", found.getProductId());
        assertNotSame(service.findProductById("P1"), found); // already safe; two snapshots are independent
        Product secondSnapshot = service.findProductById("P1");
        found.setProductName("Changed external copy");
        assertEquals("Apple Pie", secondSnapshot.getProductName()); // secondSnapshot was made before change
        assertEquals("Apple Pie", service.findProductById("P1").getProductName());
        assertNull(service.findProductById("MISSING"));
        assertThrows(IllegalArgumentException.class, () -> service.findProductById(" "));
    }

    @Test
    void searchProductsByNameSupportsCaseInsensitivePartialMatchingAndSafeResults() {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "Apple Pie", TODAY.plusDays(4)));
        service.addProduct(namedProduct("P2", "apple juice", TODAY.plusDays(4)));
        service.addProduct(namedProduct("P3", "Green Apple", TODAY.plusDays(4)));
        service.addProduct(namedProduct("P4", "Orange", TODAY.plusDays(4)));
        service.addProduct(namedProduct("P5", "Pineapple", TODAY.plusDays(4))); // no apple word boundary needed

        List<String> matchingIds = ids(service.searchProductsByName("aPpLe"));
        assertEquals(List.of("P1", "P2", "P3", "P5"), matchingIds); // ArrayList insertion order
        assertEquals(List.of("P1", "P2", "P3", "P4", "P5"), ids(service.searchProductsByName("")));
        assertTrue(service.searchProductsByName("not present").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.searchProductsByName(null));

        ArrayList<Product> results = service.searchProductsByName("apple");
        results.get(0).setProductName("External edit");
        results.clear();
        assertEquals(4, service.searchProductsByName("apple").size());
        assertEquals("Apple Pie", service.findProductById("P1").getProductName());
        service.ensureConsistency();
    }

    @Test
    void displayAllProductsReturnsIndependentCopiesAndIndependentList() {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "First", TODAY.plusDays(2)));
        service.addProduct(namedProduct("P2", "Second", TODAY.plusDays(1)));

        ArrayList<Product> allProducts = service.getProductList();
        assertEquals(List.of("P1", "P2"), ids(allProducts)); // insertion order retained
        allProducts.get(0).setProductName("External edit");
        allProducts.clear();
        assertEquals(2, service.getProductList().size());
        assertEquals("First", service.findProductById("P1").getProductName());
        service.ensureConsistency();
    }

    // ------------------------------- Update -------------------------------

    @Test
    void updateFindsByHashMapValidatesAllFieldsBeforeChangingAndEditsExistingSharedObject() throws Exception {
        InventoryService service = new InventoryService();
        Product product = new Product(
                "P1", "Original name", "Original category", 1, BigDecimal.ONE, null, TODAY.plusDays(5));
        service.addProduct(product);
        Product other = namedProduct("P2", "Other", TODAY.plusDays(6));
        service.addProduct(other);

        Product sharedProduct = sharedProduct(service, "P1");
        Product originalCopy = service.findProductById("P1");

        Product updated = service.findProductById("P1");
        updated.setProductName("Updated name");
        updated.setCategory("Updated category");
        updated.setQuantity(42);
        updated.setUnitPrice(new BigDecimal("12.75"));
        updated.setSupplierName("Updated supplier"); // optional; new value okay
        // Expiry intentionally unchanged for this full-field update.
        service.updateProduct("P1", updated);

        Product current = service.findProductById("P1");
        assertEquals("P1", current.getProductId());
        assertEquals("Updated name", current.getProductName());
        assertEquals("Updated category", current.getCategory());
        assertEquals(42, current.getQuantity());
        assertEquals(0, new BigDecimal("12.75").compareTo(current.getUnitPrice()));
        assertEquals("Updated supplier", current.getSupplierName());
        assertEquals(originalCopy.getExpiryDate(), current.getExpiryDate());
        assertSame(sharedProduct, sharedProduct(service, "P1")); // not replaced
        assertSame(sharedProduct, findSameReference(expiryQueue(service), sharedProduct));
        service.ensureConsistency();

        // Convenience overload uses updatedProduct.productId.
        Product secondUpdate = current;
        secondUpdate.setProductName("Updated again");
        service.updateProduct(secondUpdate);
        assertEquals("Updated again", service.findProductById("P1").getProductName());
    }

    @Test
    void invalidUpdateIsAtomicAcrossEveryFieldAndCannotChangeProductId() {
        InventoryService service = new InventoryService();
        service.addProduct(new Product(
                "P1", "Name", "Category", 3, BigDecimal.ONE, "Supplier", TODAY.plusDays(5)));
        Product before = service.findProductById("P1");

        ArrayList<Product> invalidUpdates = new ArrayList<>();
        invalidUpdates.add(new Product("P1", null, "Category", 3, BigDecimal.ONE, "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", " ", "Category", 3, BigDecimal.ONE, "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", "Name", null, 3, BigDecimal.ONE, "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", "Name", " ", 3, BigDecimal.ONE, "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", "Name", "Category", -1, BigDecimal.ONE, "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", "Name", "Category", 3, null, "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", "Name", "Category", 3, new BigDecimal("-1"), "Supplier", TODAY));
        invalidUpdates.add(new Product("P1", "Name", "Category", 3, BigDecimal.ONE, "Supplier", null));

        // Invalid full update includes an expiry change + negative price; no field may leak through.
        Product invalidWithExpiryChange = new Product(
                "P1", "Name", "Category", 3, BigDecimal.ONE, "Supplier", TODAY.plusDays(1));
        invalidWithExpiryChange.setUnitPrice(new BigDecimal("-1"));
        invalidUpdates.add(invalidWithExpiryChange);

        for (Product invalidUpdate : invalidUpdates) {
            assertThrows(IllegalArgumentException.class, () -> service.updateProduct("P1", invalidUpdate));
            Product current = service.findProductById("P1");
            assertProductUnchanged(before, current);
            service.ensureConsistency();
        }

        // Several invalid fields are changed together; none may leak through.
        Product multiFieldInvalid = service.findProductById("P1");
        multiFieldInvalid.setProductName("Should not apply");
        multiFieldInvalid.setCategory("Should not apply");
        multiFieldInvalid.setQuantity(-5);
        multiFieldInvalid.setUnitPrice(new BigDecimal("-2"));
        multiFieldInvalid.setExpiryDate(TODAY.minusDays(5));
        multiFieldInvalid.setSupplierName("Should not apply");
        assertThrows(IllegalArgumentException.class, () -> service.updateProduct("P1", multiFieldInvalid));
        assertProductUnchanged(before, service.findProductById("P1"));

        Product idChangeAttempt = new Product(
                "P2", "Name", "Category", 3, BigDecimal.ONE, "Supplier", TODAY.plusDays(5));
        assertThrows(IllegalArgumentException.class, () -> service.updateProduct("P1", idChangeAttempt));
        assertProductUnchanged(before, service.findProductById("P1"));
        assertNull(service.findProductById("P2"));

        // There is no setProductId; an update cannot accidentally rename key P1 to P2.
        assertThrows(NoSuchMethodException.class, () -> Product.class.getMethod("setProductId", String.class));
    }

    @Test
    void updatingExpiryDateToEarlierDateChangesPriorityQueuePeekCorrectly() throws Exception {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "First", TODAY.plusDays(1)));
        service.addProduct(namedProduct("P2", "Second", TODAY.plusDays(3)));
        service.addProduct(namedProduct("P3", "Third", TODAY.plusDays(5)));

        PriorityQueue<Product> expiryQueue = expiryQueue(service);
        assertEquals("P1", expiryQueue.peek().getProductId()); // currently earliest
        assertEquals("P1", service.getProductsByExpiry().get(0).getProductId());

        Product updated = service.findProductById("P2");
        updated.setExpiryDate(TODAY.minusDays(1)); // earlier than P1 +1
        service.updateProduct("P2", updated);

        Product earliest = expiryQueue.peek();
        assertEquals("P2", earliest.getProductId());
        assertEquals(TODAY.minusDays(1), earliest.getExpiryDate());
        assertSame(sharedProduct(service, "P2"), earliest);
        assertEquals("P2", service.getProductsByExpiry().get(0).getProductId());
        service.ensureConsistency();
    }

    @Test
    void updatingOnlyNameCategorySupplierPriceOrQuantityLeavesExpiryAndOtherProductsUnchanged() {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "First", TODAY));
        service.addProduct(namedProduct("P2", "Second", TODAY.plusDays(1)));
        service.addProduct(namedProduct("P3", "Third", TODAY.plusDays(2)));
        List<String> orderedBefore = ids(service.getProductsByExpiry());

        Product updated = service.findProductById("P2");
        updated.setProductName("Renamed");
        updated.setCategory("Renamed category");
        updated.setSupplierName("Supplier");
        updated.setUnitPrice(new BigDecimal("99.99"));
        updated.setQuantity(999);
        service.updateProduct("P2", updated); // expiryDate not changed

        assertEquals(orderedBefore, ids(service.getProductsByExpiry()));
        assertEquals(TODAY.plusDays(1), service.findProductById("P2").getExpiryDate());
        service.ensureConsistency();
    }

    // ------------------------------- Deletion -------------------------------

    @Test
    void deleteRemovesProductFromAllInventoryCollectionsAndRebuildsPriorityQueue() throws Exception {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "First", TODAY));
        service.addProduct(namedProduct("P2", "Second", TODAY.plusDays(1)));
        service.addProduct(namedProduct("P3", "Third", TODAY.plusDays(2)));
        Product deletedReference = sharedProduct(service, "P1");

        assertTrue(service.deleteProduct("P1"));

        assertNull(service.findProductById("P1"));
        assertFalse(ids(service.getProductList()).contains("P1"));
        assertFalse(service.searchProductsByName("First").stream()
                .anyMatch(product -> product.getProductId().equals("P1")));
        assertFalse(service.getProductsByExpiry().stream()
                .anyMatch(product -> product.getProductId().equals("P1")));
        assertFalse(expiryQueueContainsId(expiryQueue(service), "P1"));
        assertFalse(containsSameReference(expiryQueue(service), deletedReference));
        assertEquals(List.of("P2", "P3"), ids(service.getProductsByExpiry()));
        assertEquals("P2", expiryQueue(service).peek().getProductId());
        service.ensureConsistency();

        // A second deletion has no partial changes.
        assertFalse(service.deleteProduct("P1"));
        service.ensureConsistency();
    }

    @Test
    void deleteCancelsOnlyAssociatedPendingRestockRequestsAndPreservesFifoOrderOfRemainingRequests() {
        InventoryService service = new InventoryService();
        service.addProduct(namedProduct("P1", "First", TODAY));
        service.addProduct(namedProduct("P2", "Second", TODAY));
        service.addProduct(namedProduct("P3", "Third", TODAY));

        service.enqueueRestockRequest(restockRequest("R1", "P1"));
        service.enqueueRestockRequest(restockRequest("R2", "P2"));
        service.enqueueRestockRequest(restockRequest("R3", "P1"));
        service.enqueueRestockRequest(restockRequest("R4", "P2"));
        service.enqueueRestockRequest(restockRequest("R5", "P3"));
        service.enqueueRestockRequest(restockRequest("R6", "P1"));

        // Original FIFO: R1/P1, R2/P2, R3/P1, R4/P2, R5/P3, R6/P1.
        service.deleteProduct("P1");

        List<String> remainingRequestIds = requestIds(service.getRestockRequests());
        assertEquals(List.of("R2", "R4", "R5"), remainingRequestIds);
        assertFalse(service.getRestockRequests().stream()
                .anyMatch(request -> request.getProductId().equals("P1")));
        assertEquals("R2", service.peekRestockRequest().getRequestId());
        assertEquals("R2", service.removeNextRestockRequest().getRequestId());
        assertEquals("R4", service.removeNextRestockRequest().getRequestId());
        assertEquals("R5", service.removeNextRestockRequest().getRequestId());
        assertNull(service.removeNextRestockRequest());
        service.ensureConsistency();
    }

    // ------------------------------- Helpers -------------------------------

    private static Product namedProduct(String productId, String productName, LocalDate expiryDate) {
        return new Product(
                productId,
                productName,
                "General",
                5,
                BigDecimal.ONE,
                null,
                expiryDate);
    }

    private static RestockRequest restockRequest(String requestId, String productId) {
        return new RestockRequest(
                requestId,
                productId,
                1,
                LocalDateTime.of(2026, 12, 10, 10, 0));
    }

    private static List<String> ids(Iterable<Product> products) {
        ArrayList<String> ids = new ArrayList<>();
        for (Product product : products) {
            ids.add(product.getProductId());
        }
        return ids;
    }

    private static List<String> requestIds(Iterable<RestockRequest> requests) {
        ArrayList<String> ids = new ArrayList<>();
        for (RestockRequest request : requests) {
            ids.add(request.getRequestId());
        }
        return ids;
    }

    private static void assertProductUnchanged(Product expected, Product actual) {
        assertEquals(expected.getProductId(), actual.getProductId());
        assertEquals(expected.getProductName(), actual.getProductName());
        assertEquals(expected.getCategory(), actual.getCategory());
        assertEquals(expected.getQuantity(), actual.getQuantity());
        assertEquals(expected.getUnitPrice(), actual.getUnitPrice());
        assertEquals(expected.getSupplierName(), actual.getSupplierName());
        assertEquals(expected.getExpiryDate(), actual.getExpiryDate());
    }

    @SuppressWarnings("unchecked")
    private static HashMap<String, Product> productMap(InventoryService service) throws Exception {
        Field field = InventoryService.class.getDeclaredField("productMap");
        field.setAccessible(true);
        return (HashMap<String, Product>) field.get(service);
    }

    private static Product sharedProduct(InventoryService service, String productId) throws Exception {
        return productMap(service).get(productId);
    }

    @SuppressWarnings("unchecked")
    private static PriorityQueue<Product> expiryQueue(InventoryService service) {
        try {
            Field field = InventoryService.class.getDeclaredField("expiryQueue");
            field.setAccessible(true);
            return (PriorityQueue<Product>) field.get(service);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static boolean containsSameReference(Iterable<Product> products, Product wanted) {
        return findSameReference(products, wanted) != null;
    }

    private static Product findSameReference(Iterable<Product> products, Product wanted) {
        for (Product product : products) {
            if (product == wanted) {
                return product;
            }
        }
        return null;
    }

    private static boolean expiryQueueContainsId(Iterable<Product> products, String productId) {
        for (Product product : products) {
            if (product.getProductId().equals(productId)) {
                return true;
            }
        }
        return false;
    }
}
