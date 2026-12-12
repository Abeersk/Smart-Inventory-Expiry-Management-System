package edu.hitms.inventory.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import edu.hitms.inventory.dto.DashboardResponse;
import edu.hitms.inventory.dto.ProductResponse;
import edu.hitms.inventory.exception.DuplicateProductException;
import edu.hitms.inventory.exception.PersistenceFailedException;
import edu.hitms.inventory.exception.ProductNotFoundException;
import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.model.InventoryState;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.model.RestockRequest;
import edu.hitms.inventory.service.PersistenceService;

/**
 * Core inventory operations and shared in-memory data structures.
 *
 * <p>Every public method that reads or changes shared collections is
 * {@code synchronized}. The lock on one InventoryService serializes concurrent
 * HTTP requests; callers receive snapshots, not mutable internals. Validation
 * is completed before an operation changes application state.</p>
 */
@Service
public class InventoryService {

    /**
     * Exactly one expiry category per product. remainingDays is calculated
     * with ChronoUnit.DAYS between today/currentDate and expiryDate.
     */
    public enum ExpiryStatus {
        EXPIRED,
        EXPIRES_TODAY,
        NEAR_EXPIRY,
        SAFE
    }

    /** Stock status calculated from quantity and lowStockThreshold. */
    public enum StockStatus {
        OUT_OF_STOCK,
        LOW_STOCK,
        IN_STOCK
    }

    /**
     * PriorityQueue comparator: earliest expiry first. Immutable productId is
     * a deterministic tie-breaker when two products expire on the same day.
     */
    public static final Comparator<Product> EXPIRY_ORDER =
            Comparator.comparing(Product::getExpiryDate)
                    .thenComparing(Product::getProductId);

    /**
     * HashMap<String, Product>: average O(1) lookup by unique product ID.
     * Values are the exact same Product references held by productList and
     * expiryQueue, not separate copies.
     */
    private final HashMap<String, Product> productMap = new HashMap<>();

    /**
     * ArrayList<Product>: stores inventory in insertion order for display,
     * traversal and rebuilding. ID lookup is assisted by productMap; scanning
     * or removing by ID can require O(n). Contains exactly the shared Product
     * references also held by productMap and expiryQueue.
     */
    private final ArrayList<Product> productList = new ArrayList<>();

    /**
     * PriorityQueue<Product>: earliest expiry at the root. Peek is O(1);
     * offer/poll are O(log n); rebuilding n shared references with repeated
     * offer is O(n log n). Iterator order is not expiry order; use a sorted
     * copy for ordered snapshots. Java does not repair the heap when an
     * already-stored object's priority field changes, which is why expiry
     * changes and deletion rebuild this queue from productList.
     */
    private final PriorityQueue<Product> expiryQueue = new PriorityQueue<>(EXPIRY_ORDER);

    /**
     * Queue<RestockRequest> backed by ArrayDeque: FIFO restock order. offer
     * adds at the tail; poll/peek examine the head. Queue-only enqueue/
     * remove/peek are O(1); scanning a snapshot is O(n). Complete service
     * checks can additionally scan current collections. No separate restock
     * collection duplicates this queue.
     */
    private final Queue<RestockRequest> restockQueue = new ArrayDeque<>();

    private InventorySettings settings;

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    // Persistence integration (set via setter for circular dependency avoidance)
    private PersistenceService persistenceService;

    public InventoryService() {
        this(new InventorySettings());
    }

    /** Creates a service with independently validated, defensively copied settings. */
    public InventoryService(InventorySettings settings) {
        this.settings = copySettings(settings);
    }

    /**
     * Sets the persistence service for automatic save-after-mutation.
     * Called by PersistenceConfig during Spring initialization.
     */
    public void setPersistenceService(PersistenceService persistenceService) {
        this.persistenceService = persistenceService;
    }

    /**
     * Loads persisted state on startup.
     * Called after Spring context initialization.
     */
    public synchronized void loadPersistedState() throws Exception {
        if (persistenceService != null) {
            persistenceService.loadState();
        }
    }

    // ------------------------------------------------------------------
    // Product creation, retrieval, update, deletion
    // ------------------------------------------------------------------

    /**
     * Validates every Product field, rejects a duplicate productId already in
     * productMap, defensively copies input, and inserts that <b>same new
     * reference</b> into productMap, productList and expiryQueue. The caller's
     * original object is not retained. Rebuilding + consistency checks can
     * inspect restockQueue as well. Unique IDs are checked with HashMap.
     *
     * <p><b>Complete synchronized operation time:</b> amortized
     * O(n log n + r), dominated by PriorityQueue rebuilding; n = products,
     * r = pending restock requests. Raw HashMap insertion average O(1);
     * ArrayList append amortized O(1); rebuilding O(n log n); checks O(n+r).
     * <b>Auxiliary space:</b> O(1) extra reference plus temporary O(n+r)
     * consistency-check maps; output is none. Storage retained grows by O(1)
     * per added product. No exception leaves partial validation failures;
     * validation occurs before insertion. Expired expiryDate is accepted.</p>
     */
    public synchronized void addProduct(Product product) {
        validateProduct(product);

        String productId = product.getProductId();
        if (productMap.containsKey(productId)) {
            throw new DuplicateProductException("productId already exists: " + productId);
        }

        // Snapshot current valid state for snapshot-and-rollback before mutation.
        InventoryState snapshotBefore = captureStateSnapshot();

        // Construct and validate a copy before changing any collection.
        Product storedProduct = new Product(product);
        productList.add(storedProduct);
        productMap.put(productId, storedProduct);
        rebuildExpiryQueue();
        ensureConsistency();
        persistOrRollback(snapshotBefore);
    }

    /**
     * Finds one product by unique ID. This operation reads HashMap directly
     * (not ArrayList); it does not scan inventory. productId cannot be blank.
     * Returns a defensive Product copy, or {@code null} if no product has this
     * ID; callers cannot mutate shared inventory through it. Any mutation must
     * go through InventoryService.
     *
     * <p><b>Time:</b> average O(1); <b>auxiliary/result space:</b> O(1) for
     * one returned copy; <b>worst-case HashMap lookup:</b> O(n) only if hash
     * collisions degenerate, while retained inventory is unchanged.</p>
     */
    public synchronized Product findProductById(String productId) {
        validateProductId(productId); // Reject invalid operation input before reading.
        Product product = productMap.get(productId); // HashMap<String, Product> lookup.
        return product == null ? null : new Product(product); // Safe snapshot.
    }

    /** Backwards-compatible alias for findProductById; also average O(1). */
    public synchronized Product getProduct(String productId) {
        return findProductById(productId);
    }

    /**
     * Case-insensitive partial name search. Traverses every product in
     * ArrayList and checks whether productName contains query after
     * lower-casing both with Locale.ROOT; original names are not changed.
     * Matching products retain ArrayList order. Returned Product objects are
     * independent copies in an independent ArrayList; no internal collection
     * is exposed. Null query is rejected. An empty query contains-matches
     * every product; a blank query is not automatically trimmed.
     *
     * <p><b>Time:</b> O(n + totalNameCharacters); matching is O(n) products
     * in the usual bounded-string sense, plus output copying. <b>Auxiliary
     * result space:</b> O(m) for m matching products; <b>result list space
     * returned to caller:</b> O(m); retained inventory is unchanged.</p>
     */
    public synchronized ArrayList<Product> searchProductsByName(String query) {
        if (query == null) {
            throw new IllegalArgumentException("search query must not be null; use an empty string to match all products");
        }

        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        ArrayList<Product> matches = new ArrayList<>();
        for (Product product : productList) { // ArrayList traversal: O(n).
            String productName = product.getProductName(); // Required, validated on insertion/update.
            if (productName.toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
                matches.add(new Product(product));
            }
        }
        return matches;
    }

    /** Convenience alias for searchProductsByName. */
    public synchronized ArrayList<Product> searchProductByName(String query) {
        return searchProductsByName(query);
    }

    /**
     * Displays all inventory by traversing ArrayList and returning an
     * independent snapshot list containing defensive Product copies. Neither
     * list clearing nor Product mutation by caller changes inventory.
     *
     * <p><b>Time:</b> O(n); <b>result/auxiliary space:</b> O(n); retained
     * inventory is unchanged. Empty inventory returns an empty list.</p>
     */
    public synchronized ArrayList<Product> getProductList() {
        ArrayList<Product> snapshot = new ArrayList<>();
        for (Product product : productList) {
            snapshot.add(new Product(product));
        }
        return snapshot;
    }

    /**
     * Returns all products ordered by earliest expiry, breaking equal-expiry
     * ties by immutable productId. Creates a shallow temporary copy of the
     * existing PriorityQueue (same shared Product references) and repeatedly
     * calls poll() on that copy. Original expiryQueue is never drained,
     * modified, rebuilt, or returned. Returned Products are defensive copies;
     * output list is independent. Empty inventory returns an empty list.
     *
     * <p><b>Time:</b> O(n log n); <b>auxiliary/result space:</b> O(n).
     * Queue construction heapifies n existing references in O(n), while n
     * polls cost O(n log n); defensive output copying adds O(n). Full service
     * operation counts validation/synchronization separately.</p>
     */
    public synchronized ArrayList<Product> getProductsOrderedByExpiry() {
        PriorityQueue<Product> expiryQueueCopy = new PriorityQueue<>(expiryQueue); // shallow copy
        ArrayList<Product> snapshot = new ArrayList<>();
        while (!expiryQueueCopy.isEmpty()) {
            Product nextProduct = expiryQueueCopy.poll(); // remove only from temporary copy
            snapshot.add(new Product(nextProduct)); // caller cannot mutate shared product
        }
        return snapshot;
    }

    /** Backwards-compatible alias for getProductsOrderedByExpiry. */
    public synchronized ArrayList<Product> getProductsByExpiry() {
        return getProductsOrderedByExpiry();
    }

    /**
     * Finds existingProduct through HashMap by unique productId, validates
     * <b>every</b> updated field on a separate candidate copy before changing
     * anything, then edits fields on the <b>existing shared Product object</b>
     * rather than replacing it. HashMap/ArrayList/PriorityQueue therefore keep
     * pointing to the same reference. productId cannot be changed; the productId
     * argument must equal updatedProduct.productId. No field is changed if any
     * field is invalid, productId does not match, productId was not found, or
     * input aliases contain invalid data.
     *
     * <p>Only an actual expiryDate change immediately rebuilds PriorityQueue
     * from current ArrayList inside this synchronized lock. Changes to
     * productName, category, supplierName, unitPrice, quantity, or no other
     * field do not rebuild when expiryDate is unchanged. productName/category/
     * quantity/unitPrice/supplierName do not affect expiryQueue ordering.
     * Other mutable fields were validated before assignment.</p>
     *
     * <p><b>Complete synchronized operation time:</b> no expiry change:
     * O(n + r); expiry changed: O(n log n + r), where n products + r pending
     * restock requests are checked; raw HashMap lookup average O(1); no list
     * scan is used to find productId. PriorityQueue rebuilding for an actual
     * expiry change is O(n log n); no rebuilding otherwise. <b>Auxiliary
     * space:</b> O(1) for candidate + temporary O(n+r) consistency maps;
     * O(n log n) time does not imply O(n log n) space. Output is none.</p>
     */
    public synchronized void updateProduct(String productId, Product updatedProduct) {
        validateProductId(productId);
        if (updatedProduct == null) {
            throw new IllegalArgumentException("updatedProduct must not be null");
        }

        Product requestedCopy = new Product(updatedProduct);
        validateProduct(requestedCopy);

        if (!productId.equals(requestedCopy.getProductId())) {
            throw new IllegalArgumentException(
                    "productId is immutable; updatedProduct.productId must match " + productId);
        }

        Product existingProduct = productMap.get(productId);
        if (existingProduct == null) {
            throw new ProductNotFoundException("product not found: " + productId);
        }

        boolean expiryChanged = !existingProduct.getExpiryDate()
                .equals(requestedCopy.getExpiryDate());

        // Snapshot current valid state before any field is changed.
        InventoryState snapshotBefore = captureStateSnapshot();

        existingProduct.setProductName(requestedCopy.getProductName());
        existingProduct.setCategory(requestedCopy.getCategory());
        existingProduct.setQuantity(requestedCopy.getQuantity());
        existingProduct.setUnitPrice(requestedCopy.getUnitPrice());
        existingProduct.setSupplierName(requestedCopy.getSupplierName());
        existingProduct.setExpiryDate(requestedCopy.getExpiryDate());

        if (expiryChanged) {
            rebuildExpiryQueue();
        }
        ensureConsistency();
        persistOrRollback(snapshotBefore);
    }

    /**
     * Convenience overload; updatedProduct.productId supplies immutable key.
     * Same validation, rebuilding, complexity, and locking as
     * updateProduct(String, Product).
     */
    public synchronized void updateProduct(Product updatedProduct) {
        if (updatedProduct == null) {
            throw new IllegalArgumentException("updatedProduct must not be null");
        }
        String productId = updatedProduct.getProductId();
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId must not be null or blank");
        }
        updateProduct(productId, updatedProduct); // Reentrant; full validation inside.
    }

    /**
     * Changes only expiryDate on the shared Product object after validating
     * all currently stored fields on a candidate copy. Existing product data
     * was validated on insertion; updated expiryDate must be non-null and
     * valid (LocalDate itself cannot represent an invalid calendar date).
     * The current PriorityQueue's heap ordering cannot be trusted after an
     * in-place priority-field edit, so this method clears it and re-offers
     * every current product. Rebuilding is O(n log n); no rebuild is needed
     * when newExpiryDate equals old expiryDate.
     *
     * <p><b>Complete synchronized operation time:</b> unchanged expiry:
     * O(1); changed expiry: O(n log n + r). Validation O(1); rebuilding
     * O(n log n); consistency checks O(n+r); n products + r restock requests.
     * Raw HashMap key lookup average O(1). <b>Auxiliary space:</b> O(1)
     * unchanged; O(n+r) changed; output none.</p>
     */
    public synchronized void updateExpiryDate(String productId, LocalDate newExpiryDate) {
        validateProductId(productId);
        if (newExpiryDate == null) {
            throw new IllegalArgumentException("newExpiryDate must not be null");
        }

        Product existingProduct = productMap.get(productId);
        if (existingProduct == null) {
            throw new ProductNotFoundException("product not found: " + productId);
        }

        Product requestedCopy = new Product(existingProduct);
        requestedCopy.setExpiryDate(newExpiryDate);
        validateProduct(requestedCopy); // Validate before modifying inventory.

        if (existingProduct.getExpiryDate().equals(newExpiryDate)) {
            return;
        }

        // Snapshot current valid state before mutation.
        InventoryState snapshotBefore = captureStateSnapshot();

        existingProduct.setExpiryDate(newExpiryDate);
        rebuildExpiryQueue();
        ensureConsistency();
        persistOrRollback(snapshotBefore);
    }

    /**
     * Finds productId through HashMap, removes its identical shared reference
     * from productList and productMap, then rebuilds expiryQueue from remaining
     * list entries to remove stale references. <b>Also cancels every pending
     * restockQueue request whose productId matches, retaining remaining
     * requests in original FIFO encounter order.</b> Rebuilding expiry takes
     * O(n log n); scanning/removing list entries O(n); restock filtering O(r).
     * Rebuild is performed after list removal; consistency checks follow.
     * Returns false, without changing anything, when productId is absent.
     *
     * <p><b>Complete synchronized operation time:</b> O(n log n + r), where
     * n products + r pending restock requests. <b>Auxiliary space:</b>
     * O(n+r) for rebuild/checks; no snapshot of removed products/restock is
     * returned; output is boolean. Retained storage decreases accordingly.
     * Synchronized until expiry rebuild, restock filtering, checks complete.</p>
     */
    public synchronized boolean deleteProduct(String productId) {
        validateProductId(productId);

        Product existingProduct = productMap.get(productId);
        if (existingProduct == null) {
            return false;
        }

        // Snapshot current valid state before removing anything.
        InventoryState snapshotBefore = captureStateSnapshot();

        productList.remove(existingProduct); // No equals method: identity match.
        productMap.remove(productId);
        rebuildExpiryQueue();

        // Cancel only requests for this product; preserve FIFO order of all rest.
        restockQueue.removeIf(request -> request.getProductId().equals(productId));

        ensureConsistency();
        persistOrRollback(snapshotBefore);
        return true;
    }

    // ------------------------------------------------------------------
    // Restock request management: FIFO ArrayDeque + shared Product updates
    // ------------------------------------------------------------------

    /**
     * Creates and enqueues one new immutable RestockRequest. Fields supplied
     * are requestId (non-blank + unique among pending requests), productId
     * (non-blank + present in HashMap productMap), requestedQuantity (Java int,
     * strictly positive; fractional/non-numeric values cannot enter Java
     * boundary but are rejected before conversion by future controllers), and
     * automatically recorded requestDate. requestDate = LocalDateTime.now();
     * caller cannot accidentally leave it null or backdate it through this
     * helper. Lower-level enqueueRestockRequest accepts an already constructed
     * immutable request, validates requestDate, and uses same checks.
     *
     * <p>FIFO: {@code restockQueue.offer(request)} appends at tail. It never
     * inserts before older requests and never sorts by requestDate. No newer
     * request can be processed by processNextRestockRequest before older head.
     * ArrayDeque insertion at tail is <b>amortized O(1)</b>. No array shifts
     * move older requests; growth may occasionally copy internal array, hence
     * amortized rather than strictly per-call O(1). Complete synchronized
     * service operation also scans r pending requests for uniqueness and checks
     * n products + r restocks; output copies one request. Space O(n+r)
     * temporary checks; retained queue grows by O(1); output O(1).</p>
     *
     * @throws IllegalArgumentException blank/duplicate requestId, blank or
     *         unknown productId, requestedQuantity <= 0, or invalid input
     */
    public synchronized RestockRequest createRestockRequest(
            String requestId,
            String productId,
            int requestedQuantity) {
        // Construct only after basic field validation; enqueue validates again atomically.
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("requestId must not be null or blank");
        }
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId must not be null or blank");
        }
        if (requestedQuantity <= 0) {
            throw new IllegalArgumentException("requestedQuantity must be a positive integer");
        }

        RestockRequest request = new RestockRequest(
                requestId,
                productId,
                requestedQuantity,
                LocalDateTime.now()); // request date/time recorded automatically
        enqueueRestockRequest(request); // synchronized reentrant; offer at tail + persist + rollback inside
        return new RestockRequest(request); // independent safe copy
    }

    /**
     * Validates and enqueues an immutable copy at ArrayDeque tail. requestId
     * non-blank + unique among pending, productId non-blank + present in
     * productMap HashMap, requestedQuantity positive integer, requestDate
     * non-null. requestDate is not used for FIFO ordering. All validation
     * completes before restockQueue changes. Raw offer amortized O(1); full
     * synchronized checks O(n + r); result space O(1); retained +1.
     */
    public synchronized void enqueueRestockRequest(RestockRequest request) {
        validateRestockRequest(request); // includes product existence + field checks

        String requestId = request.getRequestId();
        for (RestockRequest queuedRequest : restockQueue) { // scan pending IDs
            if (queuedRequest.getRequestId().equals(requestId)) {
                throw new IllegalArgumentException("requestId already exists in restock queue: " + requestId);
            }
        }

        // Snapshot current valid state before mutation.
        InventoryState snapshotBefore = captureStateSnapshot();

        RestockRequest requestCopy = new RestockRequest(request); // immutable defensive copy
        restockQueue.offer(requestCopy); // FIFO append tail; amortized O(1); no reordering
        ensureConsistency();
        persistOrRollback(snapshotBefore);
    }

    /**
     * Views, without removing, oldest pending request at head using peek().
     * Returns independent safe copy or null for empty queue. Never exposes
     * restockQueue; no state changes; newer requests remain behind older.
     * Raw peek O(1); copy result O(1); total synchronized O(1); no scan.
     */
    public synchronized RestockRequest peekRestockRequest() {
        RestockRequest request = restockQueue.peek(); // FIFO: inspect head.
        return request == null ? null : new RestockRequest(request);
    }

    /** Convenience alias for peekRestockRequest; no removal; O(1). */
    public synchronized RestockRequest peekNextRestockRequest() {
        return peekRestockRequest();
    }

    /**
     * Removes and returns oldest request using poll() <b>without</b> changing
     * product quantity. This is explicit cancellation/removal, not restock
     * processing; processNextRestockRequest applies restock + checks. Empty
     * queue returns null. FIFO head only; no newer request can bypass older.
     * Raw poll amortized O(1); result copy O(1); original order retained.
     */
    public synchronized RestockRequest removeNextRestockRequest() {
        if (restockQueue.isEmpty()) {
            return null; // empty queues are harmless; nothing changes; nothing saved
        }

        // Snapshot current valid state before removing head.
        InventoryState snapshotBefore = captureStateSnapshot();

        RestockRequest request = restockQueue.poll(); // FIFO: remove head.
        ensureConsistency();
        persistOrRollback(snapshotBefore); // rollback restores removed request at head FIFO position
        return request == null ? null : new RestockRequest(request);
    }

    /**
     * Processes oldest pending request, FIFO; never selects/newer reorders.
     * Empty queue returns null gracefully. Under one synchronized lock:
     * <ol>
     *   <li>Identify oldest using peek(); head not removed until checks.</li>
     *   <li>Verify productId still exists in productMap HashMap.</li>
     *   <li>Re-validate positive requestedQuantity + request fields.</li>
     *   <li>Verify product.quantity + requestedQuantity <= Integer.MAX_VALUE;
     *       no integer overflow. Check uses currentQuantity <= MAX - requested,
     *       requested positive, current quantity validated non-negative.</li>
     *   <li>Validate resulting Product copy, then increase existing shared
     *       Product quantity; no replacement across collections.</li>
     *   <li>Remove processed oldest using poll(); no newer request was polled.</li>
     *   <li>Refresh inventory + dashboard data.</li>
     * </ol>
     * If oldest cannot currently process (unknown product, invalid request,
     * overflow, etc.), throw meaningful IllegalStateException/
     * IllegalArgumentException; leave oldest in place and leave product
     * quantity unchanged. No newer request is processed. Caller may cancel
     * blocking head explicitly or correct problem. No cached inventory/
     * dashboard value exists; inventory snapshots, low-stock filters/counts,
     * expiry counts, earliest-expiry ordering, and shared Product data are
     * recalculated from actual current state when read. PriorityQueue need not
     * rebuild because expiryDate/order is unchanged. Consistency checked.
     *
     * <p><b>Time:</b> O(1 + n + r checks) complete synchronized operation;
     * raw queue peek + poll amortized O(1); product find average O(1); no
     * scanning inventory list to find productId; consistency checks O(n+r).
     * Overflow check O(1); no PriorityQueue rebuild. <b>Space:</b> O(1)
     * request/product candidate + temporary O(n+r) checks; output O(1).
     * Expiry/stock dashboard reads separately cost O(n); stock filters O(n);
     * ordered expiry output O(n log n). Synchronization waiting included in
     * complete app costs, not raw structure bounds.</p>
     */
    public synchronized RestockRequest processNextRestockRequest() {
        RestockRequest request = restockQueue.peek(); // oldest FIFO head; not yet removed
        if (request == null) {
            return null; // empty queues are harmless
        }

        validatePendingRestockRequestBeforeProcessing(request);

        String productId = request.getProductId();
        Product product = productMap.get(productId); // average O(1); recheck at processing time
        if (product == null) {
            throw new ProductNotFoundException(
                    "Restock request product no longer exists in HashMap: " + productId
                            + "; requestId=" + request.getRequestId());
        }

        int currentQuantity = product.getQuantity();
        int requestedQuantity = request.getRequestedQuantity();
        if (currentQuantity < 0) {
            throw new IllegalStateException("Current product quantity is negative; cannot restock productId=" + productId);
        }
        if (requestedQuantity <= 0) {
            throw new IllegalStateException("Oldest restock request has invalid requestedQuantity; requestId="
                    + request.getRequestId());
        }

        // Check BEFORE arithmetic/state mutation. requestedQuantity > 0 makes RHS safe.
        if (currentQuantity > Integer.MAX_VALUE - requestedQuantity) {
            throw new IllegalStateException(
                    "Restock request would overflow integer quantity; requestId=" + request.getRequestId()
                            + ", productId=" + productId
                            + ", currentQuantity=" + currentQuantity
                            + ", requestedQuantity=" + requestedQuantity
                            + ", maximum=" + Integer.MAX_VALUE);
        }

        int updatedQuantity = currentQuantity + requestedQuantity; // verified no overflow
        Product resultingProductCopy = new Product(product); // validate full candidate before mutation
        resultingProductCopy.setQuantity(updatedQuantity);
        validateProduct(resultingProductCopy); // no invalid state slips through

        // Snapshot complete current valid state before changing two parts
        // together (product quantity + removing oldest request); rollback
        // restores both or neither. Under one synchronized lock.
        InventoryState snapshotBefore = captureStateSnapshot();

        product.setQuantity(updatedQuantity); // increase shared Product; other references see update
        RestockRequest processedRequest = restockQueue.poll(); // remove head ONLY after all checks

        if (processedRequest == null) {
            // Unreachable while synchronized + peek non-null; never silently discard quantity.
            product.setQuantity(currentQuantity); // defensive rollback, not expected
            throw new IllegalStateException("Restock queue changed unexpectedly; requestId=" + request.getRequestId());
        }

        refreshInventoryAndDashboardData(); // verify + publish current derived state
        persistOrRollback(snapshotBefore); // persist both changes together; rollback restores both
        return new RestockRequest(processedRequest); // safe copy; FIFO removal already complete
    }

    /** Process oldest request alias; same FIFO, validation, overflow, refresh. */
    public synchronized RestockRequest processOldestRestockRequest() {
        return processNextRestockRequest();
    }

    /** Returns independent snapshot in actual FIFO received order; not sorted. */
    public synchronized ArrayList<RestockRequest> getRestockRequests() {
        ArrayList<RestockRequest> snapshot = new ArrayList<>();
        for (RestockRequest request : restockQueue) { // ArrayDeque FIFO iteration
            snapshot.add(new RestockRequest(request));
        }
        return snapshot;
    }

    /** Returns independent pending FIFO snapshot; empty queue returns empty. */
    public synchronized ArrayList<RestockRequest> getPendingRestockRequests() {
        return getRestockRequests();
    }

    /** Number of currently pending restock requests; empty queue returns 0. */
    public synchronized int getPendingRestockRequestCount() {
        return restockQueue.size(); // no scan; retained requests only; O(1)
    }

    /** Alias for pending request count; O(1); no mutation. */
    public synchronized int getRestockRequestCount() {
        return getPendingRestockRequestCount();
    }

    /**
     * Refreshes/checks current inventory and derived dashboard data. No
     * separate cached dashboard counters can become stale: getProductList,
     * calculateStockStatus, getStockStatusCounts/getExpiryStatusCounts,
     * getLowStockProducts, getOutOfStockProducts, earliest-expiry/ordered
     * views, and future controller/frontend reads all read shared current
     * productList/productMap/productList references. Inventory + expiry
     * PriorityQueue + restockQueue consistency is verified. Quantity changes
     * do not alter expiryDate, so PriorityQueue rebuilding would be wasted.
     * Synchronized; time O(n + r); auxiliary O(n + r); output none.
     */
    public synchronized void refreshInventoryAndDashboardData() {
        ensureConsistency();
    }

    /**
     * Checks pending request fields + currently queued requestId uniqueness
     * separately. Duplicate ID inside queue would be inconsistent; check
     * before processing does not reject the request against itself.
     */
    private void validatePendingRestockRequestBeforeProcessing(RestockRequest request) {
        if (request == null) {
            throw new IllegalStateException("Oldest restock request is null");
        }
        if (request.getRequestId() == null || request.getRequestId().isBlank()) {
            throw new IllegalStateException("Oldest restock request has blank requestId");
        }
        if (request.getProductId() == null || request.getProductId().isBlank()) {
            throw new IllegalStateException("Oldest restock request has blank productId; requestId=" + request.getRequestId());
        }
        if (request.getRequestedQuantity() <= 0) {
            throw new IllegalStateException("Oldest restock request has non-positive requestedQuantity; requestId="
                    + request.getRequestId());
        }
        if (request.getRequestDate() == null) {
            throw new IllegalStateException("Oldest restock request has null requestDate; requestId=" + request.getRequestId());
        }
    }

    // ------------------------------------------------------------------
    // Backend-mapped responses + dashboard
    // ------------------------------------------------------------------

    /**
     * Finds productId through HashMap and returns backend-classified safe
     * ProductResponse, or null. Caller maps null to HTTP 404.
     * Synchronized; O(1) lookup + status calculations + output copy.
     */
    public synchronized ProductResponse getProductResponse(String productId) {
        validateProductId(productId);
        Product product = productMap.get(productId);
        if (product == null) {
            return null;
        }
        return toProductResponse(product, LocalDate.now());
    }

    /**
     * Displays all inventory with backend expiry/stock statuses and remaining
     * days, preserving ArrayList insertion order. Returns independent DTOs;
     * synchronized consistent snapshot; O(n); output O(n); no cached stats.
     */
    public synchronized ArrayList<ProductResponse> getProductResponseList() {
        ArrayList<ProductResponse> responses = new ArrayList<>();
        LocalDate currentDate = LocalDate.now();
        for (Product product : productList) {
            responses.add(toProductResponse(product, currentDate));
        }
        return responses;
    }

    /**
     * Case-insensitive partial name search + backend status mapping in one
     * synchronized snapshot. Reuses searchProductsByName classification path;
     * O(n + totalNameCharacters + m); output O(m); no client recalculation.
     */
    public synchronized ArrayList<ProductResponse> searchProductResponsesByName(String query) {
        ArrayList<ProductResponse> responses = new ArrayList<>();
        LocalDate currentDate = LocalDate.now();
        String normalizedQuery = requireSearchQuery(query);
        for (Product product : productList) {
            if (product.getProductName().toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
                responses.add(toProductResponse(product, currentDate));
            }
        }
        return responses;
    }

    /**
     * All products in earliest-expiry order + backend status mapping. Reuses
     * temporary PriorityQueue copy + poll in getProductsOrderedByExpiry.
     * Synchronized O(n log n); output O(n); original PriorityQueue untouched.
     */
    public synchronized ArrayList<ProductResponse> getExpiryProductResponses() {
        ArrayList<ProductResponse> responses = new ArrayList<>();
        LocalDate currentDate = LocalDate.now();
        for (Product product : getProductsOrderedByExpiry()) {
            responses.add(toProductResponse(product, currentDate));
        }
        return responses;
    }

    /** Earliest-expiring product with backend status, or null when empty. */
    public synchronized ProductResponse getEarliestExpiringProductResponse() {
        Product product = expiryQueue.peek(); // same shared object; no removal
        return product == null ? null : toProductResponse(product, LocalDate.now());
    }

    /** All EXPIRED products + backend status; O(n); output O(m); safe. */
    public synchronized ArrayList<ProductResponse> getExpiredProductResponses() {
        return getProductResponsesWithExpiryStatus(ExpiryStatus.EXPIRED);
    }

    /** All NEAR_EXPIRY products + backend status; O(n); output O(m); safe. */
    public synchronized ArrayList<ProductResponse> getNearExpiryProductResponses() {
        return getProductResponsesWithExpiryStatus(ExpiryStatus.NEAR_EXPIRY);
    }

    /** All LOW_STOCK products + backend status; excludes OUT_OF_STOCK. */
    public synchronized ArrayList<ProductResponse> getLowStockProductResponses() {
        return getProductResponsesWithStockStatus(StockStatus.LOW_STOCK);
    }

    /** All OUT_OF_STOCK products + backend status; separate from LOW_STOCK. */
    public synchronized ArrayList<ProductResponse> getOutOfStockProductResponses() {
        return getProductResponsesWithStockStatus(StockStatus.OUT_OF_STOCK);
    }

    /** Shared expiry filter + mapping; no frontend classification. */
    private ArrayList<ProductResponse> getProductResponsesWithExpiryStatus(ExpiryStatus expiryStatus) {
        ArrayList<ProductResponse> responses = new ArrayList<>();
        LocalDate currentDate = LocalDate.now();
        for (Product product : productList) {
            if (calculateExpiryStatus(product, currentDate) == expiryStatus) {
                responses.add(toProductResponse(product, currentDate));
            }
        }
        return responses;
    }

    /** Shared stock filter + mapping; no frontend classification. */
    private ArrayList<ProductResponse> getProductResponsesWithStockStatus(StockStatus stockStatus) {
        ArrayList<ProductResponse> responses = new ArrayList<>();
        LocalDate currentDate = LocalDate.now();
        for (Product product : productList) {
            if (calculateStockStatus(product) == stockStatus) {
                responses.add(toProductResponse(product, currentDate));
            }
        }
        return responses;
    }

    /**
     * Real dashboard summary: n total + separate expiry keys + separate stock
     * keys + pending FIFO count. All derived under one lock from current
     * shared productList/productMap + restockQueue; no hardcoded stats/cache.
     * Synchronized O(n); auxiliary O(1); output O(1). A product contributes
     * exactly one expiry key + one stock key; expired/today/near/safe sum n;
     * out-of-stock/low/in-stock sum n. Pending restock counted separately.
     */
    public synchronized DashboardResponse getDashboard() {
        EnumMap<ExpiryStatus, Integer> expiryCounts = getExpiryStatusCounts();
        EnumMap<StockStatus, Integer> stockCounts = getStockStatusCounts();

        return new DashboardResponse(
                productList.size(),
                expiryCounts.get(ExpiryStatus.EXPIRED),
                expiryCounts.get(ExpiryStatus.EXPIRES_TODAY),
                expiryCounts.get(ExpiryStatus.NEAR_EXPIRY),
                expiryCounts.get(ExpiryStatus.SAFE),
                stockCounts.get(StockStatus.OUT_OF_STOCK),
                stockCounts.get(StockStatus.LOW_STOCK),
                stockCounts.get(StockStatus.IN_STOCK),
                restockQueue.size());
    }

    /** Creates backend response DTO for one shared Product at currentDate. */
    private ProductResponse toProductResponse(Product product, LocalDate currentDate) {
        ExpiryStatus expiryStatus = calculateExpiryStatus(product, currentDate);
        StockStatus stockStatus = calculateStockStatus(product);
        long remainingDays = ChronoUnit.DAYS.between(currentDate, product.getExpiryDate());
        return new ProductResponse(
                product.getProductId(),
                product.getProductName(),
                product.getCategory(),
                product.getQuantity(),
                product.getUnitPrice(),
                product.getSupplierName(),
                product.getExpiryDate(),
                expiryStatus,
                stockStatus,
                remainingDays,
                expiryStatus == ExpiryStatus.EXPIRED);
    }

    /** Shared query validation for response search; empty query matches all. */
    private static String requireSearchQuery(String query) {
        if (query == null) {
            throw new IllegalArgumentException("search query must not be null; use an empty string to match all products");
        }
        return query.toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------
    // Rebuild, validation, status, consistency
    // ------------------------------------------------------------------

    /**
     * Rebuilds expiryQueue from the current ArrayList using repeated offer().
     * clear() removes old heap entries/stale references before rebuilding.
     * This preserves object identity: no Product copy replaces a shared
     * reference. Rebuilding n products takes O(n log n); clear/offer repeated
     * n times is intentionally not a claim of O(n) heapify. <b>Space:</b>
     * O(1) auxiliary; existing PriorityQueue holds O(n) references; output
     * is none. synchronized protects concurrent HTTP requests.
     */
    public synchronized void rebuildExpiryQueue() {
        expiryQueue.clear();
        for (Product product : productList) {
            expiryQueue.offer(product); // Repeated offer, as required.
        }
    }

    /**
     * Validates required Product data without changing it. Uniqueness is
     * checked separately by addProduct; immutable-ID matching is checked by
     * updateProduct. Blank productId/productName, blank category, negative
     * quantity, null/negative unitPrice, and null expiryDate are rejected.
     * supplierName is optional. Expired expiryDate values are valid inventory
     * data and can receive EXPIRED status.
     */
    public synchronized void validateProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        validateProductId(product.getProductId());
        requireNonBlank(product.getProductName(), "productName");
        requireNonBlank(product.getCategory(), "category");

        if (product.getQuantity() < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        if (product.getUnitPrice() == null) {
            throw new IllegalArgumentException("unitPrice must not be null");
        }
        if (product.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("unitPrice must not be negative");
        }
        if (product.getExpiryDate() == null) {
            throw new IllegalArgumentException("expiryDate must not be null");
        }
    }

    /** Validates RestockRequest data without changing inventory or queue state. */
    public synchronized void validateRestockRequest(RestockRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("restock request must not be null");
        }
        requireNonBlank(request.getRequestId(), "requestId");
        requireNonBlank(request.getProductId(), "productId");
        if (!productMap.containsKey(request.getProductId())) {
            throw new ProductNotFoundException(
                    "productId does not exist in HashMap inventory: " + request.getProductId());
        }
        if (request.getRequestedQuantity() <= 0) {
            throw new IllegalArgumentException("requestedQuantity must be a positive integer");
        }
        if (request.getRequestDate() == null) {
            throw new IllegalArgumentException("requestDate must not be null; createRestockRequest records it automatically");
        }
    }

    /**
     * Clearly identifies an expired product without rejecting it from
     * inventory. Uses LocalDate.now(); expired means remainingDays < 0.
     * Time O(1); auxiliary space O(1); shared collections are unchanged.
     */
    public synchronized boolean isExpired(Product product) {
        return calculateExpiryStatus(product, LocalDate.now()) == ExpiryStatus.EXPIRED;
    }

    /**
     * Convenience expiry check using today's date. Time O(1); space O(1).
     * Returns exactly one of EXPIRED, EXPIRES_TODAY, NEAR_EXPIRY, SAFE.
     * Expired products are accepted in inventory, not rejected.
     */
    public synchronized ExpiryStatus calculateExpiryStatus(Product product) {
        return calculateExpiryStatus(product, LocalDate.now());
    }

    /**
     * Calculates remainingDays and returns exactly one category:
     * <ul>
     *   <li>EXPIRED: remainingDays < 0.</li>
     *   <li>EXPIRES_TODAY: remainingDays == 0.</li>
     *   <li>NEAR_EXPIRY: remainingDays >= 1 and
     *       remainingDays <= expiryWarningDays.</li>
     *   <li>SAFE: remainingDays > expiryWarningDays.</li>
     * </ul>
     * remainingDays = ChronoUnit.DAYS.between(currentDate,
     * product.getExpiryDate()); production calls use currentDate =
     * LocalDate.now(). A product expiring today is separate, not expired or
     * near expiry. expiryWarningDays must be non-negative. When it is zero,
     * NEAR_EXPIRY is empty. Explicit currentDate supports boundary testing;
     * classification itself is shared. Time O(1); auxiliary space O(1).
     */
    public synchronized ExpiryStatus calculateExpiryStatus(Product product, LocalDate currentDate) {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        if (currentDate == null) {
            throw new IllegalArgumentException("currentDate must not be null");
        }
        // getRemainingDays rejects null expiryDate; ChronoUnit receives valid input.
        long remainingDays = getRemainingDays(product, currentDate);
        int expiryWarningDays = settings.getExpiryWarningDays();
        return classifyExpiry(remainingDays, expiryWarningDays);
    }

    /**
     * Calculate whole remaining days until expiry using
     * ChronoUnit.DAYS.between(LocalDate.now(), product.getExpiryDate()).
     * Negative results mean expired; zero means expires today. Returns a long
     * because ChronoUnit.DAYS.between returns long; classification compares
     * it to non-negative integer expiryWarningDays. Null product/expiryDate
     * is rejected. No inventory state is changed. Time/space O(1).
     */
    public synchronized long getRemainingDays(Product product) {
        return getRemainingDays(product, LocalDate.now());
    }

    /**
     * Testable/current-date overload for remainingDays. Formula:
     * ChronoUnit.DAYS.between(currentDate, product.getExpiryDate()).
     * Equivalent one-argument form uses LocalDate.now(). Time/space O(1).
     */
    public synchronized long getRemainingDays(Product product, LocalDate currentDate) {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        if (product.getExpiryDate() == null) {
            throw new IllegalArgumentException("expiryDate must not be null; expired dates are valid but null is not");
        }
        if (currentDate == null) {
            throw new IllegalArgumentException("currentDate must not be null");
        }
        return ChronoUnit.DAYS.between(currentDate, product.getExpiryDate());
    }

    /**
     * Gets currently earliest-expiring product using PriorityQueue.peek(),
     * with equal-expiry ordering by immutable productId from EXPIRY_ORDER.
     * Returns a defensive Product copy or null for empty inventory. Does not
     * poll/remove from original queue. Time O(1); result space O(1).
     */
    public synchronized Product getEarliestExpiringProduct() {
        Product earliestProduct = expiryQueue.peek(); // inspect root only; never poll original
        return earliestProduct == null ? null : new Product(earliestProduct);
    }

    /**
     * Gets all expired products, classified with shared backend logic, in
     * original ArrayList insertion order. Returns independent Product copies;
     * expired inventory remains stored. Empty inventory returns empty list.
     * Time O(n); auxiliary/result space O(m), m expired products. Uses current
     * date shared across all products for consistent classification.
     */
    public synchronized ArrayList<Product> getExpiredProducts() {
        return getProductsWithExpiryStatus(ExpiryStatus.EXPIRED);
    }

    /**
     * Gets all NEAR_EXPIRY products (1..expiryWarningDays days remaining),
     * classified with shared backend logic, in ArrayList insertion order.
     * Products expiring today are separate; expired/safe products excluded.
     * When expiryWarningDays is zero this list is empty. Returns safe copies.
     * Time O(n); result space O(m); original collections unchanged.
     */
    public synchronized ArrayList<Product> getNearExpiryProducts() {
        return getProductsWithExpiryStatus(ExpiryStatus.NEAR_EXPIRY);
    }

    /**
     * Filters all products by exact backend ExpiryStatus classification;
     * dashboard, inventory tables, expiry monitoring, and filters use this
     * same logic. Returns independent Product copies in insertion order.
     * Null status rejected. Empty inventory/no matches return empty list.
     * Time O(n); result space O(m); original ordering/references unchanged.
     */
    public synchronized ArrayList<Product> getProductsWithExpiryStatus(ExpiryStatus expiryStatus) {
        if (expiryStatus == null) {
            throw new IllegalArgumentException("expiryStatus must not be null");
        }

        ArrayList<Product> matchingProducts = new ArrayList<>();
        LocalDate currentDate = LocalDate.now(); // one consistent current date for whole scan
        for (Product product : productList) { // ArrayList traversal
            if (calculateExpiryStatus(product, currentDate) == expiryStatus) {
                matchingProducts.add(new Product(product));
            }
        }
        return matchingProducts;
    }

    /**
     * Separate dashboard counts for EXPIRED, EXPIRES_TODAY, NEAR_EXPIRY,
     * SAFE. Every product contributes to exactly one key; all keys are present
     * with integer count zero when no matching products. Counts are calculated
     * from actual inventory, not hardcoded, using calculateExpiryStatus shared
     * classification. One currentDate is used across the complete scan.
     * Returns independent EnumMap; internal inventory unchanged.
     *
     * <p><b>Time:</b> O(n); <b>auxiliary/result space:</b> O(1) because there
     * are exactly four keys (not O(n)); output map size O(1), n products;
     * empty inventory returns all keys mapped to zero.</p>
     */
    public synchronized EnumMap<ExpiryStatus, Integer> getExpiryStatusCounts() {
        EnumMap<ExpiryStatus, Integer> counts = new EnumMap<>(ExpiryStatus.class);
        for (ExpiryStatus expiryStatus : ExpiryStatus.values()) {
            counts.put(expiryStatus, 0);
        }

        LocalDate currentDate = LocalDate.now();
        for (Product product : productList) {
            ExpiryStatus expiryStatus = calculateExpiryStatus(product, currentDate);
            counts.put(expiryStatus, counts.get(expiryStatus) + 1);
        }
        return counts;
    }

    /** Dashboard-name alias for getExpiryStatusCounts; no separate logic. */
    public synchronized EnumMap<ExpiryStatus, Integer> getExpiryDashboardCounts() {
        return getExpiryStatusCounts();
    }

    // ------------------------------ Stock status ------------------------------

    /**
     * Traverses ArrayList products and classifies exactly one stock category:
     * <ul>
     *   <li>OUT_OF_STOCK: quantity == 0.</li>
     *   <li>LOW_STOCK: quantity > 0 and quantity <= lowStockThreshold.</li>
     *   <li>IN_STOCK: quantity > lowStockThreshold.</li>
     * </ul>
     * quantity can never be negative; invalid products cannot enter inventory
     * and negative calculateStockStatus input is rejected. lowStockThreshold
     * must be non-negative. When lowStockThreshold is zero, LOW_STOCK is
     * empty; OUT_OF_STOCK (quantity 0) is separate from LOW_STOCK. Uses
     * shared classifyStock logic. Time O(1); space O(1).
     */
    public synchronized StockStatus calculateStockStatus(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        if (product.getQuantity() < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }

        int lowStockThreshold = settings.getLowStockThreshold();
        return classifyStock(product.getQuantity(), lowStockThreshold);
    }

    /**
     * Filters actual inventory by exact backend StockStatus. Returns
     * independent copies in ArrayList insertion order. Null status rejected.
     * Empty inventory/no matches return empty list. Original collections,
     * quantity, and references unchanged. Time O(n); result space O(m).
     */
    public synchronized ArrayList<Product> getProductsWithStockStatus(StockStatus stockStatus) {
        if (stockStatus == null) {
            throw new IllegalArgumentException("stockStatus must not be null");
        }

        ArrayList<Product> matchingProducts = new ArrayList<>();
        for (Product product : productList) {
            if (calculateStockStatus(product) == stockStatus) {
                matchingProducts.add(new Product(product));
            }
        }
        return matchingProducts;
    }

    /** Gets only LOW_STOCK products; OUT_OF_STOCK remains separate. */
    public synchronized ArrayList<Product> getLowStockProducts() {
        return getProductsWithStockStatus(StockStatus.LOW_STOCK);
    }

    /** Gets only OUT_OF_STOCK products; LOW_STOCK remains separate. */
    public synchronized ArrayList<Product> getOutOfStockProducts() {
        return getProductsWithStockStatus(StockStatus.OUT_OF_STOCK);
    }

    /**
     * Optional combined display list for a Low Stock page containing both
     * LOW_STOCK and OUT_OF_STOCK. Status/counts remain separate; OUT_OF_STOCK
     * products are not counted in getLowStockProducts or LOW_STOCK count.
     * Results retain ArrayList insertion order and are safe copies. A product
     * appears in only one of those two categories. Time O(n); result O(m).
     */
    public synchronized ArrayList<Product> getLowStockAndOutOfStockProducts() {
        ArrayList<Product> matchingProducts = new ArrayList<>();
        for (Product product : productList) {
            StockStatus stockStatus = calculateStockStatus(product);
            if (stockStatus == StockStatus.LOW_STOCK || stockStatus == StockStatus.OUT_OF_STOCK) {
                matchingProducts.add(new Product(product));
            }
        }
        return matchingProducts;
    }

    /**
     * Separate dashboard counts for OUT_OF_STOCK, LOW_STOCK, IN_STOCK.
     * Every product contributes to exactly one key; all keys are present with
     * integer count zero for no matching products. Counts are computed from
     * actual inventory, not hardcoded, using calculateStockStatus shared
     * classification. OUT_OF_STOCK is not included in LOW_STOCK. Returns
     * independent EnumMap; original inventory unchanged. Empty inventory
     * returns all keys mapped to zero. Time O(n); space O(1) keys + O(n) scan.
     */
    public synchronized EnumMap<StockStatus, Integer> getStockStatusCounts() {
        EnumMap<StockStatus, Integer> counts = new EnumMap<>(StockStatus.class);
        for (StockStatus stockStatus : StockStatus.values()) {
            counts.put(stockStatus, 0);
        }

        for (Product product : productList) { // ArrayList traversal
            StockStatus stockStatus = calculateStockStatus(product);
            counts.put(stockStatus, counts.get(stockStatus) + 1);
        }
        return counts;
    }

    /** Dashboard-name alias for getStockStatusCounts; no separate logic. */
    public synchronized EnumMap<StockStatus, Integer> getStockDashboardCounts() {
        return getStockStatusCounts();
    }

    /**
     * Verifies collection invariants, throwing IllegalStateException on any
     * inconsistency:
     * <ul>
     *   <li>same size in productMap, productList and expiryQueue;</li>
     *   <li>no duplicate product IDs; map keys equal Product.productId;</li>
     *   <li>map value, list value and expiryQueue value are the identical
     *       shared Product reference, with no stale/extra references;</li>
     *   <li>no nulls; FIFO restock entries are valid and requestIds unique.</li>
     * </ul>
     * Checks run while holding the service lock. This checks references and
     * contents, not sorted iterator output; rebuildExpiryQueue constructs
     * valid heap order. <b>Time:</b> O(n + r), n products + r pending
     * restock requests. <b>Auxiliary space:</b> O(n + r); output none.
     */
    public synchronized void ensureConsistency() {
        if (productMap.size() != productList.size()) {
            throw inconsistent("productMap.size != productList.size");
        }
        if (expiryQueue.size() != productList.size()) {
            throw inconsistent("expiryQueue.size != productList.size");
        }

        HashMap<String, Product> productsByIdFromList = new HashMap<>();
        for (Product product : productList) {
            if (product == null) {
                throw inconsistent("productList contains null");
            }
            String productId = product.getProductId();
            if (productId == null || productId.isBlank()) {
                throw inconsistent("product has blank productId");
            }
            if (productsByIdFromList.put(productId, product) != null) {
                throw inconsistent("duplicate productId in productList: " + productId);
            }
            if (productMap.get(productId) != product) {
                throw inconsistent("productMap does not hold identical reference for " + productId);
            }
        }

        for (Map.Entry<String, Product> entry : productMap.entrySet()) {
            Product product = entry.getValue();
            if (product == null || entry.getKey() == null) {
                throw inconsistent("productMap contains null key/value");
            }
            if (!entry.getKey().equals(product.getProductId())) {
                throw inconsistent("productMap key differs from productId for " + entry.getKey());
            }
            if (productsByIdFromList.get(entry.getKey()) != product) {
                throw inconsistent("productMap value has no matching list reference for " + entry.getKey());
            }
        }

        IdentityHashMap<Product, Boolean> queuedReferences = new IdentityHashMap<>();
        for (Product queuedProduct : expiryQueue) {
            if (queuedProduct == null) {
                throw inconsistent("expiryQueue contains null");
            }
            if (queuedReferences.put(queuedProduct, Boolean.TRUE) != null) {
                throw inconsistent("expiryQueue contains duplicate reference");
            }
            String queuedProductId = queuedProduct.getProductId();
            if (queuedProductId == null
                    || productsByIdFromList.get(queuedProductId) != queuedProduct) {
                throw inconsistent("expiryQueue contains stale/extra reference");
            }
        }
        for (Product product : productList) {
            if (!queuedReferences.containsKey(product)) {
                throw inconsistent("productList product missing from expiryQueue");
            }
        }

        HashMap<String, Boolean> restockRequestIds = new HashMap<>();
        for (RestockRequest request : restockQueue) {
            if (request == null) {
                throw inconsistent("restockQueue contains null");
            }
            String requestId = request.getRequestId();
            if (requestId == null || requestId.isBlank()) {
                throw inconsistent("restock request has blank requestId");
            }
            if (request.getProductId() == null || request.getProductId().isBlank()) {
                throw inconsistent("restock request has blank productId");
            }
            if (!productMap.containsKey(request.getProductId())) {
                throw inconsistent("restock request productId no longer exists in HashMap: " + request.getProductId());
            }
            if (request.getRequestedQuantity() <= 0 || request.getRequestDate() == null) {
                throw inconsistent("restock request has invalid quantity/date");
            }
            if (restockRequestIds.put(requestId, Boolean.TRUE) != null) {
                throw inconsistent("duplicate restock requestId: " + requestId);
            }
        }
    }

    // ------------------------------------------------------------------
    // Persistence integration (internal methods for PersistenceService)
    // ------------------------------------------------------------------

    /**
     * Clears all collections for state reconstruction during load.
     * Only for use by PersistenceService during deserialization.
     */
    synchronized void clearForReconstruction() {
        productMap.clear();
        productList.clear();
        expiryQueue.clear();
        restockQueue.clear();
    }

    /**
     * Sets settings without validation (validated by PersistenceService before calling).
     * Only for use by PersistenceService during deserialization.
     */
    synchronized void setInventorySettingsInternal(InventorySettings newSettings) {
        this.settings = newSettings;
    }

    /**
     * Adds a product without duplicate-ID check or persistence save.
     * The product is assumed to be already validated and a defensive copy.
     * Only for use by PersistenceService during deserialization.
     */
    synchronized void addProductInternal(Product product) {
        productList.add(product);
        productMap.put(product.getProductId(), product);
        expiryQueue.offer(product);
    }

    /**
     * Enqueues a restock request without validation or persistence save.
     * The request is assumed to be already validated.
     * Only for use by PersistenceService during deserialization.
     */
    synchronized void enqueueRestockRequestInternal(RestockRequest request) {
        restockQueue.offer(request);
    }

    /**
     * Takes a complete deep snapshot of current valid in-memory state, taken
     * under the service lock immediately before a mutation. Every Product is
     * copied once; restock requests are immutable and copied; settings are
     * copied. Used for snapshot-and-rollback on persistence failure.
     * Time/space: O(n + r); n products, r pending restock requests.
     */
    private InventoryState captureStateSnapshot() {
        ArrayList<Product> productCopies = new ArrayList<>();
        for (Product product : productList) {
            productCopies.add(new Product(product));
        }
        ArrayList<RestockRequest> requestCopies = new ArrayList<>();
        for (RestockRequest request : restockQueue) {
            requestCopies.add(new RestockRequest(request));
        }
        InventoryState snapshot = new InventoryState(productCopies, requestCopies, new InventorySettings(settings));
        return snapshot;
    }

    /**
     * Restores all four in-memory structures + settings from a snapshot taken
     * before a failed mutation. Rebuilds shared references: one Product per
     * product inserted into productMap + productList + expiryQueue; restock
     * requests re-offered in original FIFO order. Does NOT trigger persistence.
     * Snapshot was valid, so consistency should hold; checked.
     * Time: O(n log n + r); space: O(n + r) retained restored state.
     */
    private void restoreStateSnapshot(InventoryState snapshot) {
        productMap.clear();
        productList.clear();
        expiryQueue.clear();
        restockQueue.clear();

        for (Product savedProduct : snapshot.getProducts()) {
            Product restored = new Product(savedProduct); // one shared reference again
            productList.add(restored);
            productMap.put(restored.getProductId(), restored);
            // expiryQueue rebuilt below in one repeated-offer rebuild
        }
        rebuildExpiryQueue(); // O(n log n), same comparator

        for (RestockRequest savedRequest : snapshot.getRestockRequests()) {
            restockQueue.offer(new RestockRequest(savedRequest)); // original FIFO order
        }

        settings = new InventorySettings(snapshot.getSettings());
        ensureConsistency();
    }

    /**
     * Persists complete current state. If saving fails for any reason, restores
     * previous valid in-memory state from snapshot taken before mutation,
     * leaving all data structures mutually consistent; rethrows meaningful
     * error; operation must not be reported as successful. Mutation +
     * persistence + rollback all run inside the caller's synchronized lock.
     * No-op when persistenceService is not wired (e.g. pure in-memory tests).
     */
    private void persistOrRollback(InventoryState snapshotBefore) {
        if (persistenceService == null) {
            return; // pure in-memory mode
        }
        try {
            persistenceService.saveState();
        } catch (Exception e) {
            log.error("Failed to persist state after mutation; restoring previous valid in-memory state: {}",
                    e.getMessage());
            restoreStateSnapshot(snapshotBefore); // rollback in-memory; disk preserved when possible
            throw new PersistenceFailedException(
                    "Could not save inventory state to disk; operation not applied. "
                            + "Previous valid in-memory state restored. Cause: " + e.getMessage(),
                    e);
        }
    }

    // ------------------------------------------------------------------
    // Configurable settings
    // ------------------------------------------------------------------

    /** Returns an independent copy; changing it cannot bypass service rules. */
    public synchronized InventorySettings getInventorySettings() {
        return new InventorySettings(settings);
    }

    /** Validates a complete replacement settings object before assigning it. */
    public synchronized void setInventorySettings(InventorySettings newSettings) {
        InventorySettings validatedCopy = copySettings(newSettings);
        InventoryState snapshotBefore = captureStateSnapshot(); // snapshot before replacing
        settings = validatedCopy;
        persistOrRollback(snapshotBefore);
    }

    /** Configures lowStockThreshold after checking that it is non-negative. */
    public synchronized void setLowStockThreshold(int lowStockThreshold) {
        if (lowStockThreshold < 0) {
            throw new IllegalArgumentException("lowStockThreshold must not be negative");
        }
        InventoryState snapshotBefore = captureStateSnapshot(); // snapshot before replacing
        InventorySettings updatedSettings = copySettings(settings);
        updatedSettings.setLowStockThreshold(lowStockThreshold); // Validate copy.
        settings = updatedSettings; // Assign only after validation succeeds.
        persistOrRollback(snapshotBefore);
    }

    /** Configures expiryWarningDays after checking that it is non-negative. */
    public synchronized void setExpiryWarningDays(int expiryWarningDays) {
        if (expiryWarningDays < 0) {
            throw new IllegalArgumentException("expiryWarningDays must not be negative");
        }
        InventoryState snapshotBefore = captureStateSnapshot(); // snapshot before replacing
        InventorySettings updatedSettings = copySettings(settings);
        updatedSettings.setExpiryWarningDays(expiryWarningDays); // Validate copy.
        settings = updatedSettings; // Assign only after validation succeeds.
        persistOrRollback(snapshotBefore);
    }

    // ------------------------------------------------------------------
    // Private helpers
    // ------------------------------------------------------------------

    /**
     * Single expiry classifier shared by status, filters, monitoring lists,
     * dashboard counts, and PriorityQueue-related consumers. remainingDays
     * uses whole-day ChronoUnit difference. Rejects negative
     * expiryWarningDays; it need not reject negative remainingDays because
     * expired products are valid inventory.
     */
    private static ExpiryStatus classifyExpiry(long remainingDays, int expiryWarningDays) {
        if (expiryWarningDays < 0) {
            throw new IllegalArgumentException("expiryWarningDays must be a non-negative integer");
        }

        if (remainingDays < 0) {
            return ExpiryStatus.EXPIRED;
        }
        if (remainingDays == 0) {
            return ExpiryStatus.EXPIRES_TODAY; // today is separate, not expired or near
        }
        if (remainingDays >= 1 && remainingDays <= expiryWarningDays) {
            return ExpiryStatus.NEAR_EXPIRY; // inclusive warning boundary
        }
        return ExpiryStatus.SAFE;
    }

    /**
     * Single stock classifier shared by status, filters, monitoring lists,
     * dashboard counts, and any inventory-table consumer. Rejects negative
     * quantity and lowStockThreshold. Product insertion/update already blocks
     * negative quantity; this guard also protects direct helper calls.
     */
    private static StockStatus classifyStock(int quantity, int lowStockThreshold) {
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must be a non-negative integer");
        }
        if (lowStockThreshold < 0) {
            throw new IllegalArgumentException("lowStockThreshold must be a non-negative integer");
        }

        if (quantity == 0) {
            return StockStatus.OUT_OF_STOCK;
        }
        if (quantity > 0 && quantity <= lowStockThreshold) {
            return StockStatus.LOW_STOCK; // positive quantity at inclusive threshold
        }
        return StockStatus.IN_STOCK;
    }

    private static void validateProductId(String productId) {
        requireNonBlank(productId, "productId");
    }

    private static void requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be null or blank");
        }
    }

    private static InventorySettings copySettings(InventorySettings source) {
        if (source == null) {
            throw new IllegalArgumentException("inventory settings must not be null");
        }
        return new InventorySettings(source);
    }

    private static IllegalStateException inconsistent(String message) {
        return new IllegalStateException("Inventory collections inconsistent: " + message);
    }
}
