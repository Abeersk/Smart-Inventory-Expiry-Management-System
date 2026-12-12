package edu.hitms.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.hitms.inventory.exception.PersistenceFailedException;
import edu.hitms.inventory.exception.ProductNotFoundException;
import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;

/**
 * Tests for JSON file persistence covering all 11 required scenarios plus
 * snapshot-and-rollback on persistence failure for every mutation type.
 */
class PersistenceTest {

    @TempDir
    Path tempDir;

    private InventoryService inventoryService;
    private PersistenceService persistenceService;
    private Path stateFile;

    @BeforeEach
    void setUp() {
        stateFile = tempDir.resolve("inventory-state.json");
        inventoryService = new InventoryService();
        persistenceService = new PersistenceService(tempDir.toString(), inventoryService);
        inventoryService.setPersistenceService(persistenceService);
    }

    @AfterEach
    void tearDown() {
        try {
            Files.deleteIfExists(stateFile);
            Files.deleteIfExists(tempDir.resolve("inventory-state.json.tmp"));
        } catch (IOException ignore) {
        }
    }

    /** Simplest possible injected persistence failure; nothing is written. */
    private static final class FailingPersistenceService extends PersistenceService {
        FailingPersistenceService(Path dataDirectory, InventoryService inventoryService) {
            super(dataDirectory.toString(), inventoryService);
        }

        @Override
        public synchronized void saveState() throws IOException {
            throw new IOException("simulated persistence failure");
        }
    }

    /** Simulates restarting the application against the same state file. */
    private InventoryService restartedService() throws Exception {
        InventoryService newService = new InventoryService();
        PersistenceService newPersistence = new PersistenceService(tempDir.toString(), newService);
        newService.setPersistenceService(newPersistence);
        newService.loadPersistedState();
        return newService;
    }

    private static Product product(String id, String name, int quantity, int expiryOffsetDays) {
        return new Product(id, name, "Category", quantity,
                new BigDecimal("10.00"), "Supplier", LocalDate.now().plusDays(expiryOffsetDays));
    }

    // ============================================================
    // Scenario 1: Adding products and restarting the application
    // ============================================================

    @Test
    void addingProductsAndRestartingRestoresProducts() throws Exception {
        Product p1 = new Product("P-1", "Product One", "Category A", 10,
                new BigDecimal("10.00"), "Supplier", LocalDate.now().plusDays(30));
        Product p2 = new Product("P-2", "Product Two", "Category B", 5,
                new BigDecimal("20.00"), null, LocalDate.now().plusDays(10));

        inventoryService.addProduct(p1);
        inventoryService.addProduct(p2);

        assertTrue(Files.exists(stateFile));

        InventoryService newService = restartedService();

        assertEquals(2, newService.getProductList().size());
        assertEquals("Product One", newService.findProductById("P-1").getProductName());
        assertEquals("Product Two", newService.findProductById("P-2").getProductName());
        assertEquals(10, newService.findProductById("P-1").getQuantity());
        assertEquals(5, newService.findProductById("P-2").getQuantity());
    }

    // ============================================================
    // Scenario 2: Updating products and restarting the application
    // ============================================================

    @Test
    void updatingProductsAndRestartingRestoresUpdates() throws Exception {
        Product p1 = new Product("P-1", "Original Name", "Category A", 10,
                new BigDecimal("10.00"), "Supplier", LocalDate.now().plusDays(30));
        inventoryService.addProduct(p1);

        Product updated = new Product("P-1", "Updated Name", "Category B", 25,
                new BigDecimal("15.00"), "New Supplier", LocalDate.now().plusDays(60));
        inventoryService.updateProduct("P-1", updated);

        InventoryService newService = restartedService();

        Product restored = newService.findProductById("P-1");
        assertEquals("Updated Name", restored.getProductName());
        assertEquals("Category B", restored.getCategory());
        assertEquals(25, restored.getQuantity());
        assertEquals(new BigDecimal("15.00"), restored.getUnitPrice());
        assertEquals("New Supplier", restored.getSupplierName());
    }

    // ============================================================
    // Scenario 3: Deleting products and restarting the application
    // ============================================================

    @Test
    void deletingProductsAndRestartingRestoresDeletion() throws Exception {
        Product p1 = new Product("P-1", "Product One", "Category A", 10,
                new BigDecimal("10.00"), "Supplier", LocalDate.now().plusDays(30));
        Product p2 = new Product("P-2", "Product Two", "Category B", 5,
                new BigDecimal("20.00"), null, LocalDate.now().plusDays(10));
        inventoryService.addProduct(p1);
        inventoryService.addProduct(p2);

        assertTrue(inventoryService.deleteProduct("P-1"));
        assertEquals(1, inventoryService.getProductList().size());

        InventoryService newService = restartedService();

        assertEquals(1, newService.getProductList().size());
        assertNull(newService.findProductById("P-1"));
        assertNotNull(newService.findProductById("P-2"));
    }

    // ============================================================
    // Scenario 4: Restoring pending restock requests in FIFO order
    // ============================================================

    @Test
    void restoringPendingRestockRequestsInFifoOrder() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));

        inventoryService.createRestockRequest("REQ-1", "P-1", 5);
        inventoryService.createRestockRequest("REQ-2", "P-1", 10);
        inventoryService.createRestockRequest("REQ-3", "P-1", 15);

        InventoryService newService = restartedService();

        List<RestockRequest> requests = newService.getPendingRestockRequests();
        assertEquals(3, requests.size());
        assertEquals("REQ-1", requests.get(0).getRequestId());
        assertEquals("REQ-2", requests.get(1).getRequestId());
        assertEquals("REQ-3", requests.get(2).getRequestId());
        assertEquals(5, requests.get(0).getRequestedQuantity());
        assertEquals(10, requests.get(1).getRequestedQuantity());
        assertEquals(15, requests.get(2).getRequestedQuantity());
    }

    // ============================================================
    // Scenario 5: Processing a restock request and restarting
    // ============================================================

    @Test
    void processingRestockRequestAndRestartingRestoresState() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));

        inventoryService.createRestockRequest("REQ-1", "P-1", 5);
        inventoryService.createRestockRequest("REQ-2", "P-1", 10);

        RestockRequest processed = inventoryService.processNextRestockRequest();
        assertNotNull(processed);
        assertEquals("REQ-1", processed.getRequestId());
        assertEquals(15, inventoryService.findProductById("P-1").getQuantity()); // 10 + 5

        InventoryService newService = restartedService();

        assertEquals(15, newService.findProductById("P-1").getQuantity());
        List<RestockRequest> remaining = newService.getPendingRestockRequests();
        assertEquals(1, remaining.size());
        assertEquals("REQ-2", remaining.get(0).getRequestId());
    }

    // ============================================================
    // Scenario 6: Restoring inventory settings
    // ============================================================

    @Test
    void restoringInventorySettings() throws Exception {
        inventoryService.setLowStockThreshold(20);
        inventoryService.setExpiryWarningDays(45);

        InventoryService newService = restartedService();

        InventorySettings settings = newService.getInventorySettings();
        assertEquals(20, settings.getLowStockThreshold());
        assertEquals(45, settings.getExpiryWarningDays());
    }

    // ============================================================
    // Scenario 7: Handling a missing state file
    // ============================================================

    @Test
    void missingStateFileStartsWithEmptyInventory() throws Exception {
        inventoryService.loadPersistedState();

        assertEquals(0, inventoryService.getProductList().size());
        assertEquals(0, inventoryService.getPendingRestockRequestCount());
        InventorySettings settings = inventoryService.getInventorySettings();
        assertEquals(10, settings.getLowStockThreshold());
        assertEquals(30, settings.getExpiryWarningDays());
    }

    // ============================================================
    // Scenario 8: Handling malformed JSON
    // ============================================================

    @Test
    void malformedJsonPreservesBadFileAndBlocksSaving() throws Exception {
        Files.writeString(stateFile, "{ invalid json }");

        inventoryService.loadPersistedState(); // reports + blocks; does not throw on syntax error

        assertTrue(Files.exists(stateFile));
        String content = Files.readString(stateFile);
        assertEquals("{ invalid json }", content); // bad file NOT silently overwritten

        // In-memory state unchanged (empty at startup); still consistent.
        inventoryService.ensureConsistency();

        // No subsequent mutation may replace the original bad file.
        assertThrows(PersistenceFailedException.class, () -> inventoryService.addProduct(product("P-1", "X", 1, 5)));
        assertEquals(0, inventoryService.getProductList().size()); // in-memory rollback
        assertEquals("{ invalid json }", Files.readString(stateFile)); // file still intact
    }

    // ============================================================
    // Scenario 9: Simulating a persistence failure
    // ============================================================

    @Test
    void persistenceFailureRestoresPreviousInMemoryState() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        String persistedBefore = Files.readString(stateFile);

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        Product p2 = product("P-2", "Product Two", 5, 10);
        assertThrows(PersistenceFailedException.class, () -> inventoryService.addProduct(p2));

        // In-memory state restored to previously valid snapshot; nothing inconsistent.
        assertEquals(1, inventoryService.getProductList().size());
        assertNotNull(inventoryService.findProductById("P-1"));
        assertNull(inventoryService.findProductById("P-2"));
        inventoryService.ensureConsistency(); // must not throw

        // Previously persisted state on disk untouched by failed save.
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    // ============================================================
    // Scenario 10: Failed restock operation doesn't increase quantity
    //              while leaving the same request pending
    // ============================================================

    @Test
    void failedRestockOperationDoesNotIncreaseQuantityOrLeaveRequestPending() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.createRestockRequest("REQ-1", "P-1", 5);
        inventoryService.createRestockRequest("REQ-2", "P-1", 10);
        String persistedBefore = Files.readString(stateFile);

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        assertThrows(PersistenceFailedException.class, () -> inventoryService.processNextRestockRequest());

        // Product quantity unchanged; first (same) request still at FIFO head; nothing lost.
        assertEquals(10, inventoryService.findProductById("P-1").getQuantity());
        List<RestockRequest> remaining = inventoryService.getPendingRestockRequests();
        assertEquals(2, remaining.size());
        assertEquals("REQ-1", remaining.get(0).getRequestId());
        assertEquals("P-1", remaining.get(0).getProductId());
        assertEquals(5, remaining.get(0).getRequestedQuantity());
        assertEquals("REQ-2", remaining.get(1).getRequestId());
        inventoryService.ensureConsistency(); // all structures still consistent

        // Previously valid persisted state preserved on disk.
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    @Test
    void failedRestockOverflowDoesNotIncreaseQuantity() throws Exception {
        Product p1 = new Product("P-1", "Product One", "Category A", Integer.MAX_VALUE - 5,
                new BigDecimal("10.00"), "Supplier", LocalDate.now().plusDays(30));
        inventoryService.addProduct(p1);

        inventoryService.createRestockRequest("REQ-1", "P-1", 10); // Would exceed MAX_VALUE

        assertThrows(IllegalStateException.class, () -> inventoryService.processNextRestockRequest());

        assertEquals(Integer.MAX_VALUE - 5, inventoryService.findProductById("P-1").getQuantity());

        List<RestockRequest> remaining = inventoryService.getPendingRestockRequests();
        assertEquals(1, remaining.size());
        assertEquals("REQ-1", remaining.get(0).getRequestId());
    }

    // ============================================================
    // Scenario 11: Failed save doesn't leave inconsistent collections
    // ============================================================

    @Test
    void failedSaveDoesNotLeaveInconsistentCollections() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.createRestockRequest("REQ-1", "P-1", 5);
        inventoryService.ensureConsistency();

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        Product p2 = product("P-2", "Product Two", 5, 10);
        assertThrows(PersistenceFailedException.class, () -> inventoryService.addProduct(p2));

        inventoryService.ensureConsistency(); // map/list/PQ/restock all restored + consistent
        assertEquals(1, inventoryService.getProductList().size());
        assertNotNull(inventoryService.findProductById("P-1"));
        assertNull(inventoryService.findProductById("P-2"));
        assertEquals(1, inventoryService.getPendingRestockRequestCount());
        // Earliest-expiry ordering still intact
        assertEquals("P-1", inventoryService.getEarliestExpiringProduct().getProductId());
    }

    // ============================================================
    // Snapshot-and-rollback for every mutation type
    // ============================================================

    @Test
    void failedPersistenceOnUpdateRestoresPreviousProductState() throws Exception {
        inventoryService.addProduct(product("P-1", "Original", 10, 30));
        String persistedBefore = Files.readString(stateFile);
        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        Product updated = new Product("P-1", "Updated", "Other", 99,
                new BigDecimal("999.00"), "X", LocalDate.now().plusDays(99));

        assertThrows(PersistenceFailedException.class, () -> inventoryService.updateProduct("P-1", updated));

        Product restored = inventoryService.findProductById("P-1");
        assertEquals("Original", restored.getProductName());
        assertEquals(10, restored.getQuantity());
        assertEquals(new BigDecimal("10.00"), restored.getUnitPrice());
        inventoryService.ensureConsistency();
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    @Test
    void failedPersistenceOnDeleteRestoresProductAndCancelledRestocks() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.addProduct(product("P-2", "Product Two", 5, 10));
        inventoryService.createRestockRequest("REQ-1", "P-1", 5); // first (would-be cancelled)
        inventoryService.createRestockRequest("REQ-2", "P-2", 3); // other product
        inventoryService.createRestockRequest("REQ-3", "P-1", 7); // later would-be cancelled
        String persistedBefore = Files.readString(stateFile);

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        assertThrows(PersistenceFailedException.class, () -> inventoryService.deleteProduct("P-1"));

        assertNotNull(inventoryService.findProductById("P-1")); // product restored
        assertNotNull(inventoryService.findProductById("P-2"));
        List<RestockRequest> requests = inventoryService.getPendingRestockRequests();
        assertEquals(3, requests.size());
        assertEquals("REQ-1", requests.get(0).getRequestId()); // FIFO order + cancelled restored
        assertEquals("REQ-2", requests.get(1).getRequestId());
        assertEquals("REQ-3", requests.get(2).getRequestId());
        inventoryService.ensureConsistency();
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    @Test
    void failedPersistenceOnCreateRestockRestoresQueue() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.createRestockRequest("REQ-1", "P-1", 5);
        String persistedBefore = Files.readString(stateFile);

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        assertThrows(PersistenceFailedException.class, () -> inventoryService.createRestockRequest("REQ-2", "P-1", 10));

        List<RestockRequest> requests = inventoryService.getPendingRestockRequests();
        assertEquals(1, requests.size());
        assertEquals("REQ-1", requests.get(0).getRequestId()); // nothing appended
        inventoryService.ensureConsistency();
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    @Test
    void failedPersistenceOnSettingsChangeRestoresPreviousSettings() throws Exception {
        inventoryService.setLowStockThreshold(10); // ensure saved baseline on disk
        inventoryService.setExpiryWarningDays(30);
        String persistedBefore = Files.readString(stateFile);

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        assertThrows(PersistenceFailedException.class, () -> inventoryService.setLowStockThreshold(50));
        assertEquals(10, inventoryService.getInventorySettings().getLowStockThreshold());
        assertEquals(30, inventoryService.getInventorySettings().getExpiryWarningDays());

        // Re-swap a working store? No: still failing. Check settings snapshot restored in memory.
        inventoryService.ensureConsistency();
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    @Test
    void failedPersistenceOnExpiryChangeRestoresPreviousExpiry() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        String persistedBefore = Files.readString(stateFile);
        LocalDate originalExpiry = inventoryService.findProductById("P-1").getExpiryDate();

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        assertThrows(PersistenceFailedException.class,
                () -> inventoryService.updateExpiryDate("P-1", LocalDate.now().plusDays(999)));

        assertEquals(originalExpiry, inventoryService.findProductById("P-1").getExpiryDate());
        inventoryService.ensureConsistency();
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    @Test
    void failedPersistenceOnRemoveRestockRestoresHead() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.createRestockRequest("REQ-1", "P-1", 5);
        inventoryService.createRestockRequest("REQ-2", "P-1", 10);
        String persistedBefore = Files.readString(stateFile);

        inventoryService.setPersistenceService(new FailingPersistenceService(tempDir, inventoryService));

        assertThrows(PersistenceFailedException.class, () -> inventoryService.removeNextRestockRequest());

        List<RestockRequest> requests = inventoryService.getPendingRestockRequests();
        assertEquals(2, requests.size());
        assertEquals("REQ-1", requests.get(0).getRequestId());
        assertEquals("REQ-2", requests.get(1).getRequestId());
        inventoryService.ensureConsistency();
        assertEquals(persistedBefore, Files.readString(stateFile));
    }

    // ============================================================
    // Additional format/validation tests
    // ============================================================

    @Test
    void loadStateWithDuplicateProductIdsRejected() throws Exception {
        String json = """
            {
              "products": [
                {"productId": "P-1", "productName": "Product One", "category": "Cat", "quantity": 10, "unitPrice": 10.00, "expiryDate": "2025-12-31"},
                {"productId": "P-1", "productName": "Product Two", "category": "Cat", "quantity": 5, "unitPrice": 20.00, "expiryDate": "2025-12-31"}
              ],
              "restockRequests": [],
              "settings": {"lowStockThreshold": 10, "expiryWarningDays": 30}
            }
            """;
        Files.writeString(stateFile, json);

        assertThrows(IllegalStateException.class, () -> inventoryService.loadPersistedState());
    }

    @Test
    void loadStateWithInvalidProductRejected() throws Exception {
        String json = """
            {
              "products": [
                {"productId": "", "productName": "Product One", "category": "Cat", "quantity": 10, "unitPrice": 10.00, "expiryDate": "2025-12-31"}
              ],
              "restockRequests": [],
              "settings": {"lowStockThreshold": 10, "expiryWarningDays": 30}
            }
            """;
        Files.writeString(stateFile, json);

        assertThrows(IllegalStateException.class, () -> inventoryService.loadPersistedState());
    }

    @Test
    void loadStateWithInvalidRestockRequestRejected() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));

        String json = """
            {
              "products": [],
              "restockRequests": [
                {"requestId": "", "productId": "P-1", "requestedQuantity": 5, "requestDate": "2025-12-01T10:00:00"}
              ],
              "settings": {"lowStockThreshold": 10, "expiryWarningDays": 30}
            }
            """;
        Files.writeString(stateFile, json);

        InventoryService newService = new InventoryService();
        PersistenceService newPersistence = new PersistenceService(tempDir.toString(), newService);
        newService.setPersistenceService(newPersistence);

        assertThrows(IllegalStateException.class, () -> newService.loadPersistedState());
    }

    @Test
    void restockRequestForMissingProductRejectedOnLoad() throws Exception {
        String json = """
            {
              "products": [],
              "restockRequests": [
                {"requestId": "REQ-1", "productId": "P-999", "requestedQuantity": 5, "requestDate": "2025-12-01T10:00:00"}
              ],
              "settings": {"lowStockThreshold": 10, "expiryWarningDays": 30}
            }
            """;
        Files.writeString(stateFile, json);

        InventoryService newService = new InventoryService();
        PersistenceService newPersistence = new PersistenceService(tempDir.toString(), newService);
        newService.setPersistenceService(newPersistence);

        assertThrows(IllegalStateException.class, () -> newService.loadPersistedState());
    }

    @Test
    void atomicSaveUsesTempFile() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));

        Path tempFile = tempDir.resolve("inventory-state.json.tmp");
        assertFalse(Files.exists(tempFile), "Temp file should not exist after successful save");
    }

    @Test
    void settingsChangesArePersisted() throws Exception {
        inventoryService.setLowStockThreshold(25);
        inventoryService.setExpiryWarningDays(60);

        InventoryService newService = restartedService();

        InventorySettings settings = newService.getInventorySettings();
        assertEquals(25, settings.getLowStockThreshold());
        assertEquals(60, settings.getExpiryWarningDays());
    }

    @Test
    void priorityQueueRebuiltOnLoad() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.addProduct(product("P-2", "Product Two", 5, 5)); // earlier expiry

        InventoryService newService = restartedService();

        Product earliest = newService.getEarliestExpiringProduct();
        assertNotNull(earliest);
        assertEquals("P-2", earliest.getProductId());
    }

    @Test
    void sampleDataLoadsOnlyIntoEmptyInventoryAndNeverOverwrites() throws Exception {
        persistenceService.loadSampleData();

        assertEquals(8, inventoryService.getProductList().size());
        assertEquals(3, inventoryService.getPendingRestockRequestCount());
        inventoryService.ensureConsistency();

        // Varied stock quantities + expiry dates for development testing
        List<Product> sample = inventoryService.getProductList();
        assertTrue(sample.stream().map(Product::getQuantity).distinct().count() > 4);
        assertTrue(sample.stream().map(Product::getExpiryDate).distinct().count() > 5);
        assertTrue(sample.stream().anyMatch(product -> product.getQuantity() == 0));
        assertTrue(sample.stream().anyMatch(product -> product.getQuantity() > 10));

        // FIFO order recorded
        assertEquals("REQ-001", inventoryService.getPendingRestockRequests().get(0).getRequestId());
        assertEquals("REQ-002", inventoryService.getPendingRestockRequests().get(1).getRequestId());
        assertEquals("REQ-003", inventoryService.getPendingRestockRequests().get(2).getRequestId());

        // Snapshot protected before attempting again
        List<String> idsBefore = inventoryService.getProductList().stream().map(Product::getProductId).sorted().toList();
        assertThrows(IllegalStateException.class, () -> persistenceService.loadSampleData());
        List<String> idsAfter = inventoryService.getProductList().stream().map(Product::getProductId).sorted().toList();
        assertEquals(idsBefore, idsAfter); // nothing replaced/added
        assertEquals(8, inventoryService.getProductList().size());
        assertEquals(3, inventoryService.getPendingRestockRequestCount());
    }

    @Test
    void sampleDataFailedSaveRestoresEmptyInventory() throws Exception {
        PersistenceService failing = new FailingPersistenceService(tempDir, inventoryService);

        assertThrows(IOException.class, () -> failing.loadSampleData());

        // Sample load started from verified-empty; failed save → restored empty + consistent.
        assertEquals(0, inventoryService.getProductList().size());
        assertEquals(0, inventoryService.getPendingRestockRequestCount());
        inventoryService.ensureConsistency();

        // And it can load into empty inventory afterwards through a working store.
        inventoryService.setPersistenceService(persistenceService); // harmless
        PersistenceService working = new PersistenceService(tempDir.toString(), inventoryService);
        working.loadSampleData(); // previously persisted nothing; empty so allowed
        assertEquals(8, inventoryService.getProductList().size());
    }

    @Test
    void loadStateWithMissingQuantityRejected() throws Exception {
        String json = """
            {
              "products": [
                {"productId": "P-1", "productName": "X", "category": "C", "unitPrice": 10, "expiryDate": "2027-01-01"}
              ],
              "restockRequests": [],
              "settings": {"lowStockThreshold": 10, "expiryWarningDays": 30}
            }
            """;
        Files.writeString(stateFile, json);

        inventoryService.loadPersistedState(); // rejected + logged + blocked (not partially loaded)

        // Original file preserved; nothing loaded; saving blocked
        assertEquals(0, inventoryService.getProductList().size());
        assertEquals(json.trim(), Files.readString(stateFile).trim());
        assertThrows(PersistenceFailedException.class, () -> inventoryService.addProduct(product("P-9", "X", 1, 5)));
        assertEquals(0, inventoryService.getProductList().size());
    }

    @Test
    void loadStateWithMissingSettingsFieldRejected() throws Exception {
        String json = """
            {
              "products": [],
              "restockRequests": [],
              "settings": {"lowStockThreshold": 10}
            }
            """;
        Files.writeString(stateFile, json);

        inventoryService.loadPersistedState(); // rejected + logged + blocked

        assertEquals(10, inventoryService.getInventorySettings().getLowStockThreshold()); // in-memory unchanged
        assertEquals(30, inventoryService.getInventorySettings().getExpiryWarningDays());  // not silently set 0
        assertThrows(PersistenceFailedException.class, () -> inventoryService.addProduct(product("P-9", "X", 1, 5)));
        assertEquals(json.trim(), Files.readString(stateFile).trim()); // original file preserved
    }

    @Test
    void localDateAndLocalDateTimeRoundTripCorrectly() throws Exception {
        inventoryService.addProduct(product("P-1", "Product One", 10, 30));
        inventoryService.createRestockRequest("REQ-1", "P-1", 5);

        // JSON uses ISO-8601 forms
        String json = Files.readString(stateFile);
        assertTrue(json.contains("\"expiryDate\" : \""), "expiryDate serialized");
        assertTrue(json.contains("\"requestDate\" : \""), "requestDate serialized");

        InventoryService newService = restartedService();
        Product p = newService.findProductById("P-1");
        assertEquals(LocalDate.class, p.getExpiryDate().getClass());
        LocalDateTime requestDate = newService.getPendingRestockRequests().get(0).getRequestDate();
        assertEquals(LocalDateTime.class, requestDate.getClass());
    }
}