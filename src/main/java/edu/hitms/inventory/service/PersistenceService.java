package edu.hitms.inventory.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import edu.hitms.inventory.exception.DuplicateProductException;
import edu.hitms.inventory.exception.ProductNotFoundException;
import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.model.InventoryState;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;

/**
 * Handles JSON file persistence for the inventory application state.
 * Uses snapshot-and-rollback strategy for atomic mutations.
 * <p>
 * File format: single JSON file named {@code inventory-state.json} in a configurable data directory.
 * Contains products (one copy each), restock requests in FIFO order, and settings.
 * On load: reconstructs HashMap, ArrayList, PriorityQueue, and ArrayDeque from the saved lists.
 * </p>
 */
@Service
public class PersistenceService {

    private static final Logger log = LoggerFactory.getLogger(PersistenceService.class);

    private static final String STATE_FILE_NAME = "inventory-state.json";

    private final Path dataDirectory;
    private final ObjectMapper objectMapper;
    private final InventoryService inventoryService;

    public PersistenceService(
            @Value("${inventory.data-directory:data}") String dataDirectory,
            InventoryService inventoryService) {
        this.inventoryService = inventoryService;
        String directory = (dataDirectory == null || dataDirectory.isBlank()) ? "data" : dataDirectory;
        this.dataDirectory = Path.of(directory);
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        // ISO-8601 strings (e.g. "2025-12-31", "2025-12-01T10:00:00"), not numeric arrays.
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * When an existing state file cannot be read or contains malformed JSON /
     * invalid records, saving is BLOCKED so a failed mutation cannot replace
     * the user's original data. Cleared only by a later successful loadState()
     * (e.g. after repair/removal + restart) or by the missing-file path.
     */
    private boolean persistenceBlocked = false;

    /**
     * Loads application state from JSON file.
     * If file is missing, starts with empty inventory and default settings.
     * If file is malformed or contains invalid records, preserves the existing
     * file untouched, logs a clear error, leaves in-memory state unchanged,
     * and blocks saving (no silently overwriting existing data). Invalid
     * records are rejected rather than partially loaded. Nothing is written
     * to disk here.
     *
     * @throws IOException signature retained; read/parse/validation problems
     *         on an existing file are reported as runtime rejection + blocked
     *         saving instead of starting a destructive empty save
     */
    public synchronized void loadState() throws IOException {
        Path stateFile = dataDirectory.resolve(STATE_FILE_NAME);

        if (Files.notExists(stateFile)) { // confirmed missing file ONLY
            log.info("No existing state file found at {}; starting with empty inventory and default settings", stateFile);
            persistenceBlocked = false;
            initializeDefaults();
            return;
        }

        if (!Files.exists(stateFile)) { // can't confirm absence → don't risk overwriting
            persistenceBlocked = true;
            log.error("Cannot verify whether state file {} exists (I/O or permissions). "
                    + "Saving is blocked; no data will be overwritten.", stateFile);
            return;
        }

        InventoryState loadedState;
        try {
            String json = Files.readString(stateFile);
            loadedState = objectMapper.readValue(json, InventoryState.class);
        } catch (Exception e) {
            persistenceBlocked = true; // do NOT start empty + save over existing data
            log.error("Failed to read or parse state file {}: {}. Existing file preserved; saving is blocked "
                    + "until the file is repaired/removed and loading succeeds.", stateFile, e.getMessage());
            return;
        }

        if (loadedState == null) {
            persistenceBlocked = true;
            log.error("State file {} contains JSON null, not an InventoryState. Existing file preserved; saving is blocked.",
                    stateFile);
            return;
        }

        // Validate and reconstruct collections (nothing changed yet on invalid input)
        try {
            reconstructFromState(loadedState);
            persistenceBlocked = false;
            log.info("Loaded state from {}: {} products, {} restock requests", stateFile,
                    inventoryService.getProductList().size(), inventoryService.getPendingRestockRequestCount());
        } catch (RuntimeException e) {
            persistenceBlocked = true;
            log.error("State file {} contains invalid records: {}. Existing file preserved; saving is blocked.",
                    stateFile, e.getMessage());
            throw new IllegalStateException(
                    "Cannot load inventory-state.json: invalid records; original file preserved; "
                            + "fix or remove it and restart. Cause: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Saves the complete current application state to JSON file atomically.
     * Writes to a temporary file first, then atomically replaces the target.
     *
     * @throws IOException if write or atomic replace fails
     */
    public synchronized void saveState() throws IOException {
        Path stateFile = dataDirectory.resolve(STATE_FILE_NAME);
        Path tempFile = dataDirectory.resolve(STATE_FILE_NAME + ".tmp");

        // Never replace an existing file that could not be read/validated on
        // startup. User's original (malformed/invalid) data must not be lost.
        if (persistenceBlocked) {
            throw new IOException("Saving is blocked because the existing inventory-state.json could not be "
                    + "read or validated. Original file preserved. Repair or remove it, restart, then retry. "
                    + "State file: " + stateFile);
        }

        // Ensure data directory exists
        if (!Files.exists(dataDirectory)) {
            Files.createDirectories(dataDirectory);
        }

        // Build state snapshot from current in-memory collections
        InventoryState state = buildStateSnapshot();

        // Write to temporary file
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), state);
        } catch (Exception e) {
            // Clean up temp file on write failure
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignore) {
            }
            throw new IOException("Failed to write temporary state file: " + e.getMessage(), e);
        }

        // Atomic replace where supported; explicit fallback to copy+delete
        // only when atomic replacement is NOT supported on this FS/platform.
        // Any other IOException propagates, leaving the previously persisted
        // file untouched (no destructive fallback is attempted).
        try {
            Files.move(tempFile, stateFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException atomicNotSupported) {
            log.warn("Atomic move not supported ({}); falling back to backup + copy + restore-on-failure",
                    atomicNotSupported.getMessage());
            copyReplaceFallbackWithBackup(tempFile, stateFile);
        } catch (IOException e) {
            // Temporary file may remain; try to clean it up; target untouched by failed atomic move.
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignore) {
            }
            throw e;
        }

        log.debug("Saved state to {}: {} products, {} restock requests", stateFile,
                state.getProducts().size(), state.getRestockRequests().size());
    }

    /**
     * Explicit fallback when atomic replacement is unsupported. Keeps a
     * best-effort in-memory backup of any previously persisted bytes so a
     * failed copy can attempt to restore them; cleans up temporary files;
     * never silently reports success. Only used when AtomicMoveNotSupportedException
     * was thrown by Files.move(ATOMIC_MOVE, REPLACE_EXISTING).
     */
    private static void copyReplaceFallbackWithBackup(Path tempFile, Path stateFile) throws IOException {
        boolean targetExisted = Files.exists(stateFile);
        byte[] previousContents = null;
        if (targetExisted) {
            try {
                previousContents = Files.readAllBytes(stateFile); // best-effort backup
            } catch (IOException readFailure) {
                log.warn("Could not read existing state file for backup before fallback copy: {}",
                        readFailure.getMessage());
            }
        }

        try {
            Files.copy(tempFile, stateFile, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(tempFile);
        } catch (IOException copyFailure) {
            // Best-effort restore of previously persisted bytes (or remove truncated target).
            try {
                if (targetExisted) {
                    if (previousContents != null) {
                        Files.write(stateFile, previousContents);
                    }
                } else {
                    Files.deleteIfExists(stateFile); // remove any partial output
                }
            } catch (IOException restoreFailure) {
                log.error("Could not restore previously persisted state file after failed fallback copy: {}",
                        restoreFailure.getMessage());
            }
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignore) {
            }
            throw new IOException("Failed to replace state file (atomic unsupported; fallback copy failed): "
                    + copyFailure.getMessage(), copyFailure);
        }
    }

    /**
     * Builds a serializable state snapshot from current in-memory collections.
     * Products are the shared references from productList (one copy each).
     * Restock requests are copied from the FIFO queue in order.
     * Settings are copied from current settings.
     */
    private InventoryState buildStateSnapshot() {
        List<Product> productsSnapshot = new ArrayList<>(inventoryService.getProductList());
        List<RestockRequest> restockSnapshot = inventoryService.getPendingRestockRequests();
        InventorySettings settingsSnapshot = inventoryService.getInventorySettings();

        return new InventoryState(productsSnapshot, restockSnapshot, settingsSnapshot);
    }

    /**
     * Reconstructs all in-memory data structures from loaded state.
     * PHASE 1 validates every record + builds validated copies; NOTHING is
     * changed in memory if any record is invalid. PHASE 2 clears + rebuilds
     * productMap + productList + expiryQueue + restockQueue + settings.
     * Products inserted once; PriorityQueue repeated-offer rebuilding uses
     * InventoryService.EXPIRY_ORDER; restocks re-offered in saved FIFO
     * order. Called with service lock held (from loadState).
     */
    private void reconstructFromState(InventoryState state) {
        if (state == null) {
            throw new IllegalStateException("Loaded state must not be null");
        }

        // ---------------- Phase 1: validate everything + copy ----------------
        List<Product> rawProducts = state.getProducts();
        if (rawProducts == null) {
            throw new IllegalStateException("Loaded state products list must not be null");
        }
        List<Product> validatedProducts = new ArrayList<>();
        java.util.Set<String> seenProductIds = new java.util.HashSet<>();
        for (Product product : rawProducts) {
            validateLoadedProduct(product); // field checks; reject invalid
            if (!seenProductIds.add(product.getProductId())) {
                throw new IllegalStateException("Loaded state contains duplicate productId: " + product.getProductId());
            }
            validatedProducts.add(new Product(product)); // validated defensive copy
        }

        List<RestockRequest> rawRestocks = state.getRestockRequests();
        if (rawRestocks == null) {
            throw new IllegalStateException("Loaded state restockRequests list must not be null");
        }
        List<RestockRequest> validatedRestocks = new ArrayList<>();
        java.util.Set<String> seenRequestIds = new java.util.HashSet<>();
        for (RestockRequest request : rawRestocks) {
            validateLoadedRestockRequest(request); // field checks; reject invalid
            if (!seenProductIds.contains(request.getProductId())) {
                throw new IllegalStateException("Loaded restock request references missing productId: "
                        + request.getProductId() + "; requestId=" + request.getRequestId());
            }
            if (!seenRequestIds.add(request.getRequestId())) {
                throw new IllegalStateException("Loaded state contains duplicate restock requestId: "
                        + request.getRequestId());
            }
            validatedRestocks.add(new RestockRequest(request));
        }

        InventorySettings settingsSource = state.getSettings();
        if (settingsSource == null) {
            throw new IllegalStateException("Loaded state settings must not be null");
        }
        InventorySettings validatedSettings;
        try {
            validatedSettings = new InventorySettings(settingsSource); // validates non-negative
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Loaded inventory settings are invalid: " + e.getMessage(), e);
        }

        // ---------------- Phase 2: all validated; replace atomically ----------------
        inventoryService.clearForReconstruction();
        inventoryService.setInventorySettingsInternal(validatedSettings);

        for (Product product : validatedProducts) {
            // Same shared reference into productMap + productList + expiryQueue
            inventoryService.addProductInternal(product);
        }
        // Rebuilding n shared references through repeated offer is O(n log n);
        // addProductInternal already offered each; rebuild explicitly for clarity:
        inventoryService.rebuildExpiryQueue();

        for (RestockRequest request : validatedRestocks) {
            inventoryService.enqueueRestockRequestInternal(request); // FIFO order preserved
        }

        inventoryService.ensureConsistency(); // verify map/list/PQ/FIFO + shared refs + settings validity
    }

    /**
     * Validates a loaded product before accepting it into inventory.
     * Rejects duplicates (checked by caller) and invalid records.
     */
    private void validateLoadedProduct(Product product) {
        if (product == null) {
            throw new IllegalStateException("Loaded state contains null product");
        }
        if (product.getProductId() == null || product.getProductId().isBlank()) {
            throw new IllegalStateException("Loaded product has blank productId");
        }
        // Reuse existing field validation logic
        try {
            inventoryService.validateProduct(product);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Loaded product invalid (productId=" + product.getProductId()
                    + "): " + e.getMessage(), e);
        }
    }

    /**
     * Validates a loaded restock request before accepting it.
     * Product existence + uniqueness checked by caller.
     */
    private void validateLoadedRestockRequest(RestockRequest request) {
        if (request == null) {
            throw new IllegalStateException("Loaded state contains null restock request");
        }
        if (request.getRequestId() == null || request.getRequestId().isBlank()) {
            throw new IllegalStateException("Loaded restock request has blank requestId");
        }
        if (request.getProductId() == null || request.getProductId().isBlank()) {
            throw new IllegalStateException("Loaded restock request has blank productId");
        }
        if (request.getRequestedQuantity() <= 0) {
            throw new IllegalStateException("Loaded restock request has non-positive quantity; requestId="
                    + request.getRequestId());
        }
        if (request.getRequestDate() == null) {
            throw new IllegalStateException("Loaded restock request has null requestDate; requestId="
                    + request.getRequestId());
        }
    }

    /**
     * Initializes empty inventory with default settings.
     */
    private void initializeDefaults() {
        inventoryService.clearForReconstruction();
        inventoryService.setInventorySettingsInternal(new InventorySettings());
        log.info("Initialized empty inventory with default settings");
    }

    /**
     * Loads a development-only sample dataset into a fresh inventory.
     * This never overwrites existing data - only works on empty inventory.
     * Sample data includes various stock quantities and expiry dates for testing.
     *
     * @throws IOException if persistence fails
     */
    public synchronized void loadSampleData() throws IOException {
        synchronized (inventoryService) { // one boundary; development-only convenience
            loadSampleDataLocked();
        }
    }

    /** Body of loadSampleData; caller holds inventoryService lock. */
    private void loadSampleDataLocked() throws IOException {
        if (inventoryService.getProductList().size() > 0
                || inventoryService.getPendingRestockRequestCount() > 0) {
            throw new IllegalStateException("Sample data can only be loaded into empty inventory");
        }

        InventorySettings originalSettings = inventoryService.getInventorySettings(); // verified-unused snapshot
        LocalDate today = LocalDate.now();

        // Create sample products with varied quantities and expiry dates
        Product p1 = new Product("P-1001", "Fresh Milk 1L", "Dairy", 5,
                new BigDecimal("3.50"), "Local Dairy Farm", today.minusDays(2)); // EXPIRED
        Product p2 = new Product("P-1002", "Yogurt 500g", "Dairy", 0,
                new BigDecimal("2.80"), "Local Dairy Farm", today); // OUT_OF_STOCK, EXPIRES_TODAY
        Product p3 = new Product("P-1003", "Cheddar Cheese 200g", "Dairy", 3,
                new BigDecimal("5.90"), "Local Dairy Farm", today.plusDays(5)); // LOW_STOCK, NEAR_EXPIRY
        Product p4 = new Product("P-1004", "Whole Wheat Bread", "Bakery", 15,
                new BigDecimal("2.20"), "City Bakery", today.plusDays(3)); // IN_STOCK, NEAR_EXPIRY
        Product p5 = new Product("P-1005", "Basmati Rice 5kg", "Grains", 20,
                new BigDecimal("18.50"), "Grain Traders", today.plusDays(180)); // IN_STOCK, SAFE
        Product p6 = new Product("P-1006", "Olive Oil 1L", "Condiments", 8,
                new BigDecimal("12.00"), "Mediterranean Imports", today.plusDays(10)); // LOW_STOCK, NEAR_EXPIRY
        Product p7 = new Product("P-1007", "Apple Juice 1L", "Beverages", 25,
                new BigDecimal("3.20"), "Fruit Co", today.plusDays(30)); // IN_STOCK, SAFE
        Product p8 = new Product("P-1008", "Frozen Peas 1kg", "Frozen", 0,
                new BigDecimal("4.50"), "Frozen Foods Ltd", today.minusDays(10)); // OUT_OF_STOCK, EXPIRED

        try {
            inventoryService.addProductInternal(p1);
            inventoryService.addProductInternal(p2);
            inventoryService.addProductInternal(p3);
            inventoryService.addProductInternal(p4);
            inventoryService.addProductInternal(p5);
            inventoryService.addProductInternal(p6);
            inventoryService.addProductInternal(p7);
            inventoryService.addProductInternal(p8);

            // Add sample restock requests (FIFO order preserved)
            inventoryService.enqueueRestockRequestInternal(new RestockRequest("REQ-001", "P-1002", 10, LocalDateTime.now()));
            inventoryService.enqueueRestockRequestInternal(new RestockRequest("REQ-002", "P-1008", 5, LocalDateTime.now()));
            inventoryService.enqueueRestockRequestInternal(new RestockRequest("REQ-003", "P-1003", 15, LocalDateTime.now()));

            inventoryService.rebuildExpiryQueue();  // rebuild PQ
            inventoryService.ensureConsistency();   // verify shared references + FIFO + fields

            // Save the sample data
            saveState();
            log.info("Loaded development sample data: 8 products, 3 restock requests");
        } catch (Exception e) {
            // Inventory was verified empty before starting; restore empty valid state.
            inventoryService.clearForReconstruction();
            inventoryService.setInventorySettingsInternal(originalSettings);
            inventoryService.rebuildExpiryQueue();
            inventoryService.ensureConsistency();
            if (e instanceof IOException) {
                throw (IOException) e;
            }
            if (e instanceof RuntimeException) {
                throw (RuntimeException) e;
            }
            throw new IOException("Failed to load sample data: " + e.getMessage(), e);
        }
    }
}