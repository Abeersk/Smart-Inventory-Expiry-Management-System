# Project Implementation Plan

## Project identity

- **Project:** Smart Inventory & Expiry Management System
- **Institution:** Hyderabad Institute for Technology and Management Sciences (HITMS)
- **Subject:** Data Structures
- **Academic level:** Third-semester BS Computer Science
- **Project type:** Complex Computing Problem
- **Current phase:** responsive Bootstrap 5 frontend + REST API integration

## Requirements source

- `AGENTS.md` contains permanent project instructions.
- Functional requirements for this phase were supplied in the current request.
- The **updated university project report**, which `AGENTS.md` identifies as the primary source of functional requirements, was not found in the workspace. No additional requirements are invented. If it becomes available, reconcile this plan with it before starting the next phase.

## Approved scope

### Required functionality

- [x] Dashboard backend statistics derived from real inventory + restock data; `GET /api/dashboard`.
- [x] Product management in `InventoryService`: creation, retrieval, searching, updating, and deletion.
- [x] Inventory table traversal/display data; `GET /api/products`; safe `ProductResponse`; `ArrayList`.
- [x] Input validation before application state changes for product management and existing inventory operations.
- [x] Expiry monitoring.
- [x] Low-stock monitoring.
- [x] Restock request management with FIFO processing.
- [x] Local JSON file persistence.
- [x] Consistency across inventory data structures and associated pending restock cleanup on deletion.
- [x] Frontend and backend synchronization through the real REST API.
- [x] REST APIs and JSON.

### Mandatory data structures

These must genuinely be used for their intended operations, not replaced by database queries or unrelated implementations.

- [x] `HashMap<String, Product>` for fast product lookup by unique ID.
- [x] `ArrayList<Product>` for inventory storage, display, and traversal.
- [x] `PriorityQueue<Product>` for earliest-expiry prioritization.
- [x] `Queue<RestockRequest>` implemented using `ArrayDeque` for FIFO restock processing.
- [x] `Product` model used by the inventory data structures.
- [x] `RestockRequest` model used by the restock queue.
- [x] Required data-structure complexity explained separately from complete application operation costs.

## Technology and version decisions

### Selected stable versions

- **Java source/target:** Java 17 (`java.version=17`, `maven.compiler.release=17`).
- **Spring Boot:** `3.5.0`, stable; `spring-boot-starter-parent`.
- **Spring Boot web dependency:** `spring-boot-starter-web`, version `3.5.0`, managed by Spring Boot.
- **Spring Boot Maven plugin:** `spring-boot-maven-plugin`, version `3.5.0`, inherited from Spring Boot parent.
- **Build tool:** Apache Maven `3.9.16`, installed.
- **Project version:** `0.1.0`.
- **Project package:** `edu.hitms.inventory`.
- **Frontend:** HTML5, CSS3, Bootstrap 5, vanilla JavaScript; no Bootstrap asset added in initialization.
- **Persistence:** local JSON file persistence; `inventory.data-directory=data`; single `inventory-state.json` inside; no database.

### Spring Boot compatibility verification

- Selected Spring Boot `3.5.0`, not a snapshot, milestone, release candidate, or blindly selected latest version.
- Checked official Spring Boot `3.5.0` source and official published `3.5.0` system-requirements documentation: Java 17 minimum.
- Checked official Maven Central `spring-boot-starter-parent` `3.5.0` POM: `java.version=17`; `maven.compiler.release=${java.version}`.
- Official requirements list Maven `3.6.3` or later; installed Maven is `3.9.16`.
- No dependency version is specified independently where Spring Boot dependency management supplies it.

## Environment findings and conflicts

1. **Installed Java differs from project language level.** Installed runtime/JDK is Eclipse Temurin OpenJDK `21.0.11`, not Java 17. No Java 17 installation was found. Maven can compile Java 17 bytecode with JDK 21 using `maven.compiler.release=17`; verification on JDK 17 itself remains pending. The project language level remains Java 17 as required.
2. **Updated university report absent.** No report file or additional functional specification was present in the workspace. Requirements currently come from `AGENTS.md`, this plan, and the supplied phase instructions.
3. **Empty starting workspace.** Pre-existing `src/main`, `src/test`, `edu.hitms.inventory`, `controller`, `exception`, `model`, `repository`, `service`, `static/css`, `static/js`, and generated `target` directories contained no source files. `AGENTS.md`, created in the previous phase, was preserved.
4. **No existing functionality.** No code or working feature was overwritten; there is nothing prior to preserve except project instructions.

## Initialization phase checklist

### Completed

- [x] Inspect existing workspace, `AGENTS.md`, `PROJECT_PLAN.md` availability, `src/`, `target/`, installed Java, and installed Maven.
- [x] Create this project implementation plan and pending requirement checklist.
- [x] Select and verify a stable Spring Boot release compatible with Java 17.
- [x] Initialize a simple Maven Spring Boot project.
- [x] Configure Maven compilation for Java 17.
- [x] Create `pom.xml` with only the required Spring Boot web dependency and Spring Boot Maven plugin.
- [x] Create `SmartInventoryApplication` entry point.
- [x] Create appropriate `model`, `controller`, `service`, `repository`, `exception`, `static/css`, `static/js`, and test folder structure; no placeholder implementations or files.
- [x] Create `src/main/resources/application.properties`.
- [x] Create initial `README.md` with exact selected versions and honest scope.
- [x] Preserve permanent instructions in `AGENTS.md`.
- [x] Verify `mvn test`: `BUILD SUCCESS`; main source compiled with `javac release 17`; emitted class-file major version `61`; no test sources present.

### Pending in later approved phases

- [x] Verify Java 17 runtime compatibility on an installed JDK 17.
- [ ] Reconcile this plan with the updated university project report when it becomes available.

## Phase log

### `/uno` — Initialization

**Completed work**
- Added `pom.xml`, `README.md`, `PROJECT_PLAN.md`, `src/main/resources/application.properties`, and `SmartInventoryApplication.java`.
- Selected Java `17`, Spring Boot `3.5.0`, Maven `3.9.16`, project version `0.1.0`, package `edu.hitms.inventory`.
- Confirmed no snapshot/milestone/release-candidate dependencies; no database, ORM, frontend framework, microservice, or unrelated dependency added.
- Confirmed only `AGENTS.md` from the previous phase existed; no source code needed preservation.
- Added no application feature or placeholder implementation.

**Modified files**
- `AGENTS.md` (created in previous phase; read and preserved)
- `pom.xml` (new)
- `README.md` (new)
- `PROJECT_PLAN.md` (new)
- `src/main/java/edu/hitms/inventory/SmartInventoryApplication.java` (new)
- `src/main/resources/application.properties` (new)
- Empty folder structure (no placeholder files)

**Test results**
- `mvn test`: **PASS** — `BUILD SUCCESS` on Apache Maven `3.9.16` with Eclipse Temurin OpenJDK `21.0.11`.
- Compilation: `SmartInventoryApplication.java` compiled with `javac ... release 17`; `javap` confirmed class-file major version `61`, which is Java 17 bytecode.
- Tests: no test source files are present; no tests were executed. No application-feature or data-structure testing is claimed.

**Remaining issues**
- Java `21.0.11`, not Java `17`, is installed; Java 17 runtime verification remains unavailable.
- Updated university project report was not found.
- No application features are implemented.
- Bootstrap version is not pinned because no Bootstrap assets are added in this phase.

**Stop:** wait for the next approved development phase.

### Model classes and core data structures

**Completed work**

- Added `Product` with immutable `productId`; `productName`, `category`, `quantity`, `BigDecimal unitPrice`, optional `supplierName`, and `LocalDate expiryDate`.
- Added immutable `RestockRequest` with `requestId`, `productId`, `requestedQuantity`, and `LocalDateTime requestDate`.
- Added `InventorySettings` with `lowStockThreshold=10`, `expiryWarningDays=30`, constructor/property configuration, and rejection of negative values. Defaults constants are `DEFAULT_LOW_STOCK_THRESHOLD` and `DEFAULT_EXPIRY_WARNING_DAYS`.
- Added `InventoryService` containing genuinely used `HashMap<String, Product> productMap`, `ArrayList<Product> productList`, `PriorityQueue<Product> expiryQueue`, and `Queue<RestockRequest> restockQueue`; restock queue is constructed with `ArrayDeque`.
- `productMap`, `productList`, and `expiryQueue` hold the identical shared `Product` references. No duplicate Product copies are created for cross-collection insertion.
- `PriorityQueue` comparator `EXPIRY_ORDER` orders earliest `expiryDate` first and immutable `productId` as deterministic tie-breaker.
- Added synchronized `addProduct`, `getProduct`, `getProductList`, `getProductsByExpiry`, `updateProduct`, `updateExpiryDate`, `deleteProduct`, `rebuildExpiryQueue`, `ensureConsistency`, `calculateExpiryStatus`, `calculateStockStatus`, `validateProduct`, restock enqueue/peek/remove/snapshot operations, and settings accessors.
- Product validation checks non-blank `productId`, `productName`, `category`; non-negative `quantity`; non-null/non-negative `unitPrice`; non-null `expiryDate`; duplicate IDs on insertion; immutable-ID matching on update. `supplierName` is optional. Required fields are validated before any inventory change.
- Product updates edit the existing shared Product rather than replacing its cross-collection reference. `productId` cannot change. An actual `expiryDate` change rebuilds `expiryQueue` from current `productList`; deletion rebuilds it; addition rebuilds it; other field updates do not need it.
- `rebuildExpiryQueue()` calls `clear()`, then repeatedly calls `offer(product)` for each current list product. Rebuilding n products is O(n log n); no Java PriorityQueue automatic reheapification occurs when an object's `expiryDate` changes.
- `ensureConsistency()` checks matching sizes, no duplicates/nulls, map key/Product ID match, identical list/map/queue references, no stale/extra queue references, and valid unique FIFO restock entries. It does not pretend PriorityQueue iterator order is sorted order.
- Shared reads return defensive `Product`/`RestockRequest` copies or independent snapshot lists; no mutable internal collection or shared mutable Product reference is exposed. Constructor inputs and service updates are validated/copied as appropriate. `RestockRequest` has no mutators.
- `RestockRequest` validation checks non-blank `requestId`/`productId`, `requestedQuantity > 0`, and non-null `requestDate`. Requests are appended at tail and removed/inspected at head FIFO; requestDate does not control queue order. Duplicate `requestId` values are rejected while still queued. No restock quantity processing is performed in this phase.
- All shared-collection operations use `synchronized` on the service to serialize concurrent HTTP requests. Validation and state change occur under the same lock; validation completes before mutation. This is a simple whole-service strategy, not a claim of lock-free concurrency.

**Expiry and stock interpretation (not specified in an available report)**

- `ExpiryStatus`: `EXPIRED`, `EXPIRING_SOON`, `VALID`.
- Expiry before `currentDate` is `EXPIRED`. Otherwise expiry on/before `currentDate.plusDays(expiryWarningDays)` is `EXPIRING_SOON`; later dates are `VALID`. Expiry today is not `EXPIRED`; warning boundary is inclusive. Convenience uses `LocalDate.now()`; explicit-current-date overload supports testing.
- `StockStatus`: `OUT_OF_STOCK`, `LOW_STOCK`, `IN_STOCK`. Quantity `0` is `OUT_OF_STOCK`; otherwise quantity less than or equal to `lowStockThreshold` is `LOW_STOCK`; larger quantities are `IN_STOCK`. Negative quantity is invalid.
- No hardcoded dashboard statistics or feature placeholders were added.

**Theoretical structure costs versus complete application operation costs**

- `HashMap`: average O(1) key lookup; average O(1) insertion; removal often average O(1), but this service also scans/rebuilds required collections. `get` returns a Product copy.
- `ArrayList`: amortized O(1) append; O(1) indexed access; traversal/snapshot O(n); scan/removal by product ID O(n); rebuilding downstream structures can add O(n log n).
- `PriorityQueue`: `peek` O(1); `offer`/`poll` O(log n); root retrieval O(1); ordered snapshot O(n log n). `rebuildExpiryQueue` using repeated `offer` is O(n log n), not claimed O(n).
- FIFO `ArrayDeque` queue operations `offer`/`poll`/`peek` are O(1); snapshot O(n). `removeNextRestockRequest` itself does not scan, but service consistency checks added by this implementation can scan other structures.
- **Complete service operation cost includes validation, finding/scanning IDs, list removal, PriorityQueue rebuilding, returning independent snapshots, `ensureConsistency`, synchronization waiting, and any future JSON disk I/O—not merely one data structure's asymptotic cost.** Current `addProduct` is O(n log n); `updateProduct` is O(n) plus O(n log n) when expiry changes; `updateExpiryDate` rebuilds in O(n log n); `deleteProduct` rebuilds in O(n log n); non-expiry update checks consistency in O(n); sorted expiry snapshot is O(n log n).
- These are in-memory theoretical bounds for currently implemented operations, not measurements. No persistence or frontend latency exists yet. Bounds for an individual structure must not be reported as total application request costs.

**Modified files**

- `pom.xml` — added test-scope `org.junit.jupiter:junit-jupiter`; version remains managed by Spring Boot `3.5.0`. No runtime/database/frontend dependency added.
- `src/main/java/edu/hitms/inventory/model/Product.java` (new)
- `src/main/java/edu/hitms/inventory/model/RestockRequest.java` (new)
- `src/main/java/edu/hitms/inventory/model/InventorySettings.java` (new)
- `src/main/java/edu/hitms/inventory/service/InventoryService.java` (new)
- `src/test/java/edu/hitms/inventory/service/InventoryServiceTest.java` (new; 21 real JUnit tests)
- `PROJECT_PLAN.md` — updated phase status, checklist, history, interpretations, and complexity notes.
- `README.md` — updated scope and implemented core data-structure status.
- `AGENTS.md`, `SmartInventoryApplication.java`, `application.properties`, `pom.xml` existing initialization content, and all previously working functionality preserved; no unrelated files changed.
- `pom.xml` is listed under modified files because test scope was added; no version upgrade or rewrite occurred.

**Test results**

- `mvn test`: **PASS** on Apache Maven `3.9.16`, Eclipse Temurin OpenJDK `21.0.11`, compilation release `17`.
- Maven compiled **5 production source files** and **1 test source file** with `javac release 17`.
- JUnit result: **Tests run: 21, Failures: 0, Errors: 0, Skipped: 0**; `BUILD SUCCESS`.
- Actual tests executed include shared reference identity; `HashMap`/`ArrayList`/`PriorityQueue` consistency; `ArrayDeque` FIFO construction/order; expiry/product-ID ordering; rebuild after expiry change/delete/add; full/non-expiry updates; validation atomicity; immutable IDs; defensive copies; settings; expired/today/warning-boundary/valid expiry; out-of-stock/low-stock/threshold/in-stock; invalid restock requests; concurrency.
- Relevant tests were executed, not inferred. No test result from the earlier initialization phase was rewritten; this phase's result is separate.
- No Spring Boot REST/frontend/persistence test is claimed because none was implemented.

**Remaining issues**

- Installed JDK is Eclipse Temurin `21.0.11`, not Java `17`; bytecode targets Java 17 but JDK 17 runtime verification remains unavailable.
- Updated university project report was not found; status-label and validation details not settled by supplied instructions are documented implementation choices.
- No REST API/controller, frontend, JSON persistence, dashboard, complete restock processing, screenshots, external repository, or other application feature was added in this phase.
- Overall application requirements remain pending in the checklist; in particular persistence/frontend/restock processing and end-to-end tests are not complete.

**Stop:** wait for the next approved development phase.

### Complete product management in `InventoryService`

**Completed work**

- **Add product:** `addProduct(Product)` validates productId (non-null/non-blank + uniqueness in `productMap`), required productName, required category, non-negative integer quantity, non-null/non-negative BigDecimal unitPrice, non-null valid expiryDate, and optional supplierName. It defensively copies caller input. The **same newly created shared `Product` reference** is inserted into `productMap`, `productList`, and `expiryQueue`. No caller alias or separate per-collection Product copies are retained. Expired expiryDate values are accepted and identified as `ExpiryStatus.EXPIRED` / `isExpired`, not rejected.
- **Search/find by ID:** `findProductById(productId)` checks required productId then reads `productMap` directly; it does not scan `productList`. Average HashMap lookup is O(1). Returns an independent defensive `Product` copy or `null`. `getProduct` remains a backwards-compatible alias. No internal Product or collection reference escapes.
- **Search by name:** `searchProductsByName(query)` traverses `ArrayList`, matching case-insensitive substrings in `productName` using `Locale.ROOT`, returning matching independent copies in insertion order. Null query is rejected; empty query matches all; no query trimming is invented. `searchProductByName` convenience alias added.
- **Display all products:** `getProductList()` traverses `ArrayList`, returning an independent `ArrayList` of independent Product copies. No unmodifiable shared wrapper is returned because callers simply cannot reach internals; mutation of returned snapshots cannot affect inventory.
- **Update product:** `updateProduct(productId, updatedProduct)` finds existingProduct through `productMap`, first copies and validates **every** updated field, checks immutable productId matching, and checks that productId exists. Only then are fields changed. Existing `Product` object identity/reference is retained across HashMap/ArrayList/PriorityQueue; no replacement object is inserted. productId cannot change. `updateProduct(Product)` convenience overload uses `updatedProduct.productId`. Invalid update attempts leave every field and collection unchanged.
  - Rebuild `PriorityQueue` immediately inside the `synchronized` lock **only if expiryDate actually changes**, from current `productList`, using `clear()` + repeated `offer()`.
  - Changes limited to productName, category, supplierName, unitPrice, quantity, or no field other than expiryDate do **not** rebuild. `supplierName` means optional supplierName.
  - `updateExpiryDate(productId, newExpiryDate)` remains available; it validates non-null valid expiryDate + existing product + candidate before mutation and rebuilds only when value changes.
- **Delete product:** `deleteProduct(productId)` validates productId, finds through HashMap, removes identical shared reference from `productMap`, removes it from `productList`, rebuilds `expiryQueue` from remaining `productList` with repeated `offer()`, removes/cancels **every pending `restockQueue` request whose `productId` equals deleted productId**, and verifies consistency. Remaining restock requests retain original FIFO encounter order; requests for other products are untouched. No product reference remains in HashMap/ArrayList/PriorityQueue. Absent product returns false without changes. Associated pending restock requests are canceled when product deletion occurs. No restock quantity processing was added.
- `rebuildExpiryQueue()` retains shared references, not Product copies. `ensureConsistency()` checks matching sizes, no duplicate IDs, no nulls, HashMap key/productId match, identical shared references in all three product collections, no stale/extra PriorityQueue references, valid FIFO restock entries, unique restock requestIds currently queued, and `restockQueue.productId` membership in `productMap`. Deleted products cannot remain in any product collection. **Current restock rules require productId to exist in inventory at creation/enqueue; matching pending requests are removed on product deletion.** The earlier provisional statement allowing restock requests for not-yet-added products is superseded by the current phase.
- All public reads/changes touching shared state are `synchronized`. Lock held across validation, mutation, PriorityQueue rebuild, restock filtering, consistency checks, and returned snapshot construction; no shared mutation occurs before complete validation. Concurrent HTTP requests cannot observe partial collection changes. Safe snapshots are constructed while lock held.
- `InventoryService` validation for products includes no invalid negative values, blank required names/IDs, null required references, or invalid product IDs; Java `LocalDate` rejects impossible calendar dates at construction, service rejects null expiryDate. Unit price cannot be negative; zero price/quantity and expired dates are valid. Java `int` quantity prevents fractional quantities at the Java boundary; `BigDecimal unitPrice` holds a numeric price but can hold negative values until service validation rejects them. Future numeric conversion by web/JSON controllers must reject non-integer/non-numeric input with meaningful errors. Future controller layer must map `IllegalArgumentException` / invalid conversion to meaningful error responses; no REST layer added.
- Meaningful `IllegalArgumentException` messages identify blank fields, negative values, invalid price/date, duplicate productId, missing product, immutable productId mismatch, invalid restock request, or duplicate restock requestId. Invalid update validation precedes any `Product` setter calls.

**Time and space complexity documented in Java comments**

Let n = number of products, r = number of pending restock requests, m = number of name matches. The comments distinguish raw data-structure costs from complete synchronized service costs; values are asymptotic, not measurements.

| Operation | Complete service time | Auxiliary/result space |
| --- | --- | --- |
| `addProduct` | amortized O(n log n + r); PriorityQueue rebuild O(n log n); HashMap insertion average O(1); ArrayList append amortized O(1); checks O(n+r) | O(1) retained increase per product; temporary O(n+r); no output |
| `findProductById` | average O(1); theoretical collision bound O(n); not O(n) list scan | O(1) result copy; retained O(1); no change |
| `searchProductsByName` | O(n + total name characters + m copying); conventional O(n); case conversion + output copying included | O(m) result + output list; retained unchanged |
| `getProductList` | O(n) | O(n) result list + O(n) result copies; retained unchanged |
| `updateProduct`, no expiry change | O(n + r); raw HashMap find average O(1); no PriorityQueue rebuild | O(1) candidate + temporary O(n+r); no output |
| `updateProduct`, expiry changed | O(n log n + r); raw find average O(1); rebuild O(n log n); checks O(n+r); no list scan for key | O(1) candidate + temporary O(n+r); no output |
| `updateExpiryDate`, unchanged | O(1); raw find + validation | O(1); no output |
| `updateExpiryDate`, changed | O(n log n + r); rebuild O(n log n); checks O(n+r); raw find average O(1) | O(1) + temporary O(n+r); no output |
| `deleteProduct` | O(n log n + r); list removal O(n); PriorityQueue rebuild O(n log n); restock filter O(r); checks O(n+r); raw find average O(1) | temporary O(n+r); retained storage decreases; output boolean |
| `rebuildExpiryQueue` | O(n log n) | O(1) auxiliary; existing heap O(n); output none |
| `ensureConsistency` | O(n + r) | O(n + r); output none |
| `getProductsByExpiry` (existing) | O(n log n) | O(n); output sorted independent copies |
| restock `offer` / `poll` / `peek` (queue-only) | O(1) | O(1); separate service checks may scan O(n+r) |

Full service add/update/delete costs are not reduced to the raw HashMap/ArrayList/PriorityQueue bound: validation, list rebuilding, FIFO filtering, consistency checks, defensive copying, synchronization waiting, and future persistence must be counted. No persistence, network, JSON disk, rendering, or frontend costs are included in currently implemented in-memory operation costs.

**Modified files**

- `src/main/java/edu/hitms/inventory/service/InventoryService.java`
  - Added `findProductById`, `getProduct` alias, `searchProductsByName`, `searchProductByName`, `updateProduct(Product)`, `isExpired`.
  - Expanded existing `addProduct`, `updateProduct`, `updateExpiryDate`, `getProduct`, `getProductList`, `rebuildExpiryQueue`, `ensureConsistency`, `deleteProduct`, and complexity Javadoc.
  - `deleteProduct` removes matching pending restock requests and preserves remaining FIFO order.
- `src/test/java/edu/hitms/inventory/service/ProductManagementTest.java` (new; 12 real JUnit tests for insertion, searching, updating, deletion, validation, safe copies, shared references, PriorityQueue `peek`, no unnecessary rebuild, restock cancellation/FIFO, expired products, consistency).
- `PROJECT_PLAN.md` — current phase, checklist, implementation details, complexity table, test results, modified files, remaining issues.
- `README.md` inspected and existing working content preserved in this phase.
- All previously implemented `InventoryService`, `Product`, `RestockRequest`, `InventorySettings`, Spring Boot initialization, `AGENTS.md`, configuration, and tests preserved; no unrelated changes or new runtime dependencies.

**Test results**

- Full `mvn test` run executed: **Tests run: 33, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**.
- `InventoryServiceTest`: **21 passed**. `ProductManagementTest`: **12 passed**. Total **33 passed**.
- New production code adds no new test dependency; existing test-scope JUnit Jupiter is used.
- An initial `mvn test` after adding tests had **2 test-compilation errors** in my test helper reflection checked exceptions (`throws Exception` missing); production sources compiled. Both test declarations were fixed and full `mvn test` re-run; final run passes.
- A separate malformed shell verification invocation passed unsupported `-D...` argument syntax in PowerShell and failed before project testing; corrected to `mvn test`. This was not a project test failure.
- Actual new tests executed include insertion; duplicate ID rejection; every required validation check; atomic invalid update; optional supplier; expired accepted + identified; case-insensitive partial searching; insertion order; safe copies; full update fields; immutable productId; shared reference identity; earlier `expiryDate` changing actual `PriorityQueue.peek()`; correct new earliest; no rebuild for name/category/supplier/price/quantity; deletion from HashMap/ArrayList/PriorityQueue; pending restock cancellation; preserving FIFO order for remaining requests; collection consistency.
- No test result is inferred; previous 21 tests remain and are re-run. No REST/frontend/persistence test claimed.

**Remaining issues**

- Installed JDK is Eclipse Temurin `21.0.11`, not Java `17`; source/bytecode target Java 17 but JDK 17 runtime verification remains unavailable.
- Updated university project report remains absent; requirements implemented are from current explicit instructions + `AGENTS.md`, not invented report details.
- Product management inside `InventoryService` is complete for this phase; REST controllers, exception mapping, frontend inventory table, JSON persistence, dashboard, search UI, restock processing, and end-to-end tests remain pending.
- No placeholder buttons, hardcoded data, fake functionality, screenshots, external URLs, database, JPA/Hibernate, MongoDB, SQL, React/Angular/Vue/TypeScript, microservices, or unrelated dependencies added.

**Stop:** wait for the next approved development phase.

### Expiry monitoring and low-stock detection in `InventoryService`

**Completed work**

#### Expiry

- Current date uses `LocalDate.now()`. `getRemainingDays(Product)` uses exactly `ChronoUnit.DAYS.between(LocalDate.now(), product.getExpiryDate())`; `getRemainingDays(Product, LocalDate currentDate)` is a testable current-date overload. `calculateExpiryStatus(Product)` uses today; `calculateExpiryStatus(Product, LocalDate currentDate)` is shared internal/public classification. No expired product is rejected; expired products can remain in inventory and are clearly identified.
- `remainingDays = ChronoUnit.DAYS.between(currentDate, product.getExpiryDate())`; production currentDate is `LocalDate.now()`. Return type `long` matches `ChronoUnit.DAYS`; classification compares it to integer `expiryWarningDays`.
- `InventoryService.ExpiryStatus` contains **exactly** `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`. Every product receives exactly one:
  - `EXPIRED`: `remainingDays < 0`.
  - `EXPIRES_TODAY`: `remainingDays == 0`.
  - `NEAR_EXPIRY`: `remainingDays >= 1 && remainingDays <= expiryWarningDays`.
  - `SAFE`: `remainingDays > expiryWarningDays`.
- Products expiring today are `EXPIRES_TODAY`, not `EXPIRED` or `NEAR_EXPIRY`. Expired today/earlier semantics follow exact remaining-day tests.
- `expiryWarningDays` remains configurable non-negative integer; `InventorySettings` + `InventoryService.setExpiryWarningDays` reject negative values; invalid change leaves existing value unchanged. `setInventorySettings`, constructor, default `30`, and valid configuration retained. `expiryWarningDays == 0` produces empty `NEAR_EXPIRY`, with `EXPIRES_TODAY` separate.
- `getEarliestExpiringProduct()` uses `expiryQueue.peek()`; no removal. Equal expiry uses immutable `productId` tie-breaker. Returns safe copy/null. PriorityQueue ordering/rebuilding insertion/update/delete behavior preserved.
- `getProductsOrderedByExpiry()` / backwards-compatible `getProductsByExpiry()` create shallow `PriorityQueue<Product> expiryQueueCopy = new PriorityQueue<>(expiryQueue)`, repeatedly `poll()` **only temporary copy**, return independent Product copies ordered earliest expiry + productId. Original PriorityQueue is never drained/modified; PriorityQueue iterator is not treated as sorted. Corrected provisional `getProductsByExpiry` implementation to satisfy exact copy+poll requirement. Empty inventory returns empty list.
- `getExpiredProducts()`, `getNearExpiryProducts()`, `getProductsWithExpiryStatus(ExpiryStatus)`. Both named monitoring lists + arbitrary filters use `calculateExpiryStatus`; outputs are insertion-order safe copies. `getNearExpiryProducts` excludes expired/today/safe and includes inclusive warning boundary. 
- `getExpiryStatusCounts()` (+ `getExpiryDashboardCounts` alias) returns independent `EnumMap<ExpiryStatus,Integer>`; **separate keys `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`**; every key initialized zero; actual inventory scanned; counts sum to n; no hardcoded dashboard stats. One `currentDate` keeps complete scan consistent.
- `isExpired`, inventory `getProductList`, expiry `getProductsWithExpiryStatus`, `getProductsOrderedByExpiry`, monitoring lists, counts, and dashboard filters share backend classifier `classifyExpiry`; no separate frontend rules. Future frontend must render status supplied/calculated by backend, not reimplement date rules. No frontend was added in this phase.
- Current-phase conflict resolution: prior provisional `ExpiryStatus.EXPIRING_SOON` / `VALID` values + old warning-boundary logic are **superseded** by explicitly required `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`, exact `remainingDays` rules. No production callers relied on old values. Existing product-management and collection-consistency work remains working; old tests were migrated; no silent architecture change. Historical phase notes above are not current API contracts.

#### Low stock

- `InventoryService.StockStatus` contains exactly `OUT_OF_STOCK`, `LOW_STOCK`, `IN_STOCK`. Scan uses `ArrayList`, not HashMap/PriorityQueue, traversing actual shared Products.
  - `OUT_OF_STOCK`: `quantity == 0`.
  - `LOW_STOCK`: `quantity > 0 && quantity <= lowStockThreshold`.
  - `IN_STOCK`: `quantity > lowStockThreshold`.
- `quantity` cannot be negative in inserted/updated inventory; `calculateStockStatus`, `classifyStock`, add/update validation reject negative values. Java `int` prevents fractional quantity; lowStockThreshold is non-negative integer. Invalid update does not modify app state.
- `lowStockThreshold` remains configurable; `InventorySettings`, constructor, `setLowStockThreshold`, `setInventorySettings`; default `10`; invalid negative attempts leave current setting unchanged. `lowStockThreshold == 0` produces empty `LOW_STOCK`; `OUT_OF_STOCK` (quantity 0) remains separate.
- `calculateStockStatus`, `getProductsWithStockStatus`, `getLowStockProducts`, `getOutOfStockProducts`, `getStockStatusCounts`, inventory/filter/dashboard consumers share backend classifier `classifyStock`; no frontend duplicate logic.
- `getStockStatusCounts()` (+ `getStockDashboardCounts` alias) returns independent `EnumMap<StockStatus,Integer>`; **separate keys `OUT_OF_STOCK`, `LOW_STOCK`, `IN_STOCK`**; all keys zero initially; real counts sum to n; empty inventory returns zeros. `OUT_OF_STOCK` is not in `LOW_STOCK`.
- `getLowStockProducts()` returns only `LOW_STOCK`. `getOutOfStockProducts()` returns only `OUT_OF_STOCK`. Optional `getLowStockAndOutOfStockProducts()` combined Low Stock page display returns both, preserving insertion order; combined display does not merge counts/statuses. No placeholder.
- `getProductsWithStockStatus`. Safe independent Product copies; internals not exposed.

#### Shared synchronization + complexity

All monitoring reads are `synchronized`; scans + classification + returned snapshot construction run while holding service lock. Consistent `currentDate` per scan. Validation requirements checked before changes; no collection mutation in read-only monitoring. Previously implemented `synchronized` product operations, shared references, safe copies, validation, rebuilding, consistency, FIFO restock preservation, and restock cleanup on product deletion remain intact.

Let n = product count, m = matching product count. Java comments document time + space per operation. Key complete synchronized-service bounds (not merely raw structure costs):

- `calculateExpiryStatus`, `calculateStockStatus`, `getRemainingDays`, `getEarliestExpiringProduct`, `isExpired`: O(1) time/space; earliest returns O(1) copy; no mutation.
- `getProductList`: O(n) time/result space. `getExpiredProducts`, `getNearExpiryProducts`, `getProductsWithExpiryStatus`, `getProductsWithStockStatus`, `getLowStockProducts`, `getOutOfStockProducts`: O(n + m) / conventionally O(n); result O(m); output copying included; no hidden sorting.
- `getProductsOrderedByExpiry`: O(n log n) time; O(n) temporary shallow copy + output + result; original O(n) inventory unchanged; `getProductsByExpiry` alias. Temporary construction heapification O(n); n polls O(n log n); defensive output copy O(n).
- `getExpiryStatusCounts`, `getStockStatusCounts`: O(n); O(1) number of enum keys (4 expiry + 3 stock keys); output counts + synchronization + scan overhead; no per-product extra map. 
- `rebuildExpiryQueue`: O(n log n); O(1) auxiliary + existing O(n); repeated `offer`. `PriorityQueue.peek`: O(1); `offer/poll`: O(log n); raw iteration would not be sorted. Full service costs still include validation, scanning/copying, rebuild, checks, synchronization, any future persistence; these in-memory bounds are not rendering/frontend/disk/network or measured latency.
- Raw `HashMap` average O(1), `ArrayList` O(n), `PriorityQueue` earliest O(1), FIFO O(1) bounds are not confused with complete product/monitoring request costs.

**Modified files**

- `src/main/java/edu/hitms/inventory/service/InventoryService.java`
  - Replaced provisional expiry enum/logic with required `ExpiryStatus`, `ChronoUnit`, `LocalDate.now`, `remainingDays`, shared `classifyExpiry`.
  - Added `getRemainingDays`, `getEarliestExpiringProduct`, `getExpiredProducts`, `getNearExpiryProducts`, `getProductsOrderedByExpiry`, `getProductsByExpiry`, `getProductsWithExpiryStatus`, `getExpiryStatusCounts`, `getExpiryDashboardCounts`.
  - Corrected ordered retrieval to shallow-copy + repeated `poll`, original untouched.
  - Added shared `classifyStock`; retained correct `calculateStockStatus`; added stock filters `getProductsWithStockStatus`, `getLowStockProducts`, `getOutOfStockProducts`, `getLowStockAndOutOfStockProducts`; added `getStockStatusCounts`, `getStockDashboardCounts`.
  - Added per-operation time/space Javadoc + boundary/category comments; synchronization + defensive snapshots retained.
- `src/test/java/edu/hitms/inventory/service/ExpiryAndStockMonitoringTest.java` (new; **16 real JUnit tests**).
- `src/test/java/edu/hitms/inventory/service/InventoryServiceTest.java`
  - Migrated old provisional expiry test names/values to `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`; existing 21 tests retained.
- `PROJECT_PLAN.md` — current phase, checklist, requirements, complexity, test results, modified files, conflict resolution.
- No model/schema changes; no new dependencies; no REST/frontend/persistence/restock processing added. `AGENTS.md`, `README.md`, existing product-management tests, working functionality, and all previous phases preserved unless explicitly correcting provisional expiry classification required by this phase.

**Test results**

- Full `mvn test` run executed: **Tests run: 49, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**.
- Final clean rebuild executed: `mvn clean test`; fresh production/test compilation; **Tests run: 49, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. Emitted class-file major version `61` (Java 17).
- `ExpiryAndStockMonitoringTest`: **16 passed**. `InventoryServiceTest`: **21 passed**. `ProductManagementTest`: **12 passed**. Total **49 passed**.
- Earlier `mvn test` after adding production changes: **33 passed** before this phase's 16 new tests; not used as final evidence; final **49** result comes from actual complete run.
- Boundary tests executed for expiry `remainingDays` **-1, 0, 1, expiryWarningDays, expiryWarningDays + 1**; also `expiryWarningDays=0`, `expiryWarningDays=1`, exact today/tomorrow boundaries.
- Boundary tests executed for stock `quantity` **0, 1, lowStockThreshold, lowStockThreshold + 1**; also `lowStockThreshold=0`, `lowStockThreshold=1`; quantity cannot be negative; invalid negative threshold/quantity tests executed.
- Additional tests executed: every exact category; separate counts + all keys + totals + returned-map independence; `OUT_OF_STOCK` separate from `LOW_STOCK`; Low Stock combined display; `expiryWarningDays=0` `NEAR_EXPIRY` empty; `lowStockThreshold=0` `LOW_STOCK` empty; empty inventory; `LocalDate.now`; `ChronoUnit`; expired accepted; earliest `peek`; sorted temporary `poll`; original not mutated; filters; safe copies; configurable thresholds; invalid configuration; collection consistency; existing full product-management + core tests re-run.
- No test result is inferred; no test data was hardcoded into application statistics; no test claimed for nonexistent frontend rendering/REST/JSON persistence. No failures remain in final `mvn test`.

**Remaining issues**

- Installed JDK is Eclipse Temurin `21.0.11`, not Java `17`; source/bytecode target Java 17; JDK 17 runtime verification unavailable.
- Updated university project report remains absent; current implementations follow explicit phase instructions + `AGENTS.md`.
- No actual frontend currently exists; backend-first classification/counts are implemented. Requirement that frontend display backend status is recorded but frontend rendering verification remains pending. REST controllers, inventory web table rendering, JSON persistence, full dashboard page, restock processing, and end-to-end tests remain pending.
- `getProductList` returns safe Product copies; future controller/frontend must include backend `calculateExpiryStatus`, `calculateStockStatus`, and remainingDays/counts rather than implementing competing client-side classifications.
- No placeholder buttons, hardcoded dashboard statistics, screenshots, repository URLs, fake functionality, extra architecture, or unrelated features added.

**Stop:** wait for the next approved development phase.

### Complete restock request management in `InventoryService`

**Completed work**

- **Required collection:** existing `Queue<RestockRequest> restockQueue`, constructed as `new ArrayDeque<>();`; no replacement or extra restock data store. `RestockRequest` remains immutable + defensively copied. `Product`, `HashMap`, `ArrayList`, PriorityQueue shared references, monitoring, product management, validation, and all previously tested functionality remain intact.
- **Create new restock request:** `createRestockRequest(requestId, productId, requestedQuantity)`.
  - `requestId` non-null/non-blank + unique among currently pending restock requests; checks pending IDs.
  - `productId` non-null/non-blank + currently present in `HashMap productMap`, not merely syntactically valid.
  - `requestedQuantity` strictly positive Java integer; `0`, negative values, `Integer.MIN_VALUE`, invalid product, blank ID, duplicate ID rejected. Fractional/non-numeric values cannot enter Java `int`; any future REST/JSON controller must reject conversion before calling service.
  - `requestDate` recorded automatically using `LocalDateTime.now()`; caller cannot leave it null or backdate through `createRestockRequest`. Lower-level `enqueueRestockRequest(RestockRequest)` remains available for an already constructed immutable request and applies same product/ID/quantity checks + non-null `requestDate`.
  - All validation occurs before `restockQueue` changes; invalid attempts leave pending FIFO order + inventory unchanged.
- **Create uses `offer()`.** `restockQueue.offer(requestCopy);` appends at tail. FIFO received/enqueue order; no sorting by `requestDate`, product ID, quantity, requested ID; no newer request can bypass older head. ArrayDeque insertion at tail is **amortized O(1)**; occasional internal array growth/copying is why amortized, not strictly per-call, O(1). No older elements shift on append. Complete synchronized `createRestockRequest` additionally scans r pending IDs and checks inventory + consistency; raw insertion vs complete service cost separated.
- **View next pending request:** `peekRestockRequest()` calls `restockQueue.peek()`, returns independent immutable `RestockRequest` copy or `null`; no removal; does not reveal mutable internals. `peekNextRestockRequest` alias. Empty safe. O(1) raw + copy; synchronized.
- **Process oldest request:** `processNextRestockRequest()` (+ `processOldestRestockRequest` alias). Empty returns `null`, no inventory/dashboard changes. `removeNextRestockRequest()` is separate explicit cancellation/removal using `poll()`, **not** restock processing; it does not add quantity. Only `processNextRestockRequest` implements required restock processing.
- **Processing uses `poll()`.** `restockQueue.poll()` removes head only **after** checks; raw `poll` amortized O(1); processing uses `peek()` first + `poll()` after. Head cannot be skipped; no `poll()` on invalid attempt; no newer processing if oldest blocked. Tested `noNewerRequestCanBypassBlockedOldestRequest`.
- **Processing sequence per requirement:**
  1. Identify oldest using `peek()`; head not removed yet.
  2. Revalidate request fields + find/check `productMap.containsKey(productId)` / `productMap.get(productId)`; verify product still exists. Unknown product `IllegalStateException`; no partial mutation.
  3. Re-validate positive requestedQuantity; currentQuantity non-negative; check **integer overflow** before arithmetic. Condition `currentQuantity > Integer.MAX_VALUE - requestedQuantity`; requestedQuantity positive + currentQuantity non-negative make subtraction safe. `currentQuantity + requestedQuantity > Integer.MAX_VALUE` rejected. We test `Integer.MAX_VALUE`, `Integer.MAX_VALUE - 1`, exact fit, overflow. Check occurs before product mutation + removal; invalid/overflow attempts leave oldest request in place, order intact, product quantity unchanged; no newer request processed. Error messages name requestId/productId/current/requested/max where applicable.
  4. Validate full resulting Product candidate, then `product.setQuantity(currentQuantity + requestedQuantity);` on **same existing shared Product object** in `productMap`, `productList`, PriorityQueue; no replacement/copy inserted. `Integer.MAX_VALUE` inclusive boundary okay; +1 overflow rejected.
  5. `restockQueue.poll()` removes processed oldest; remaining requests preserve original FIFO order.
  6. `refreshInventoryAndDashboardData()`. No cached stats; inventory snapshots, `calculateStockStatus`, `getStockStatusCounts`, `getExpiryStatusCounts`, `getLowStockProducts`, `getOutOfStockProducts`, `getProductList`, earliest/ordered expiry views recalculated from current shared inventory on read; consistency checked. Product quantity increase cannot change `expiryDate`, so **no PriorityQueue rebuild** is needed + no unnecessary rebuild performed.
- **Display pending requests FIFO:** `getRestockRequests()`, `getPendingRestockRequests()`, actual ArrayDeque encounter order matching receipt order; independent snapshots; empty returns empty. Pending requests not sorted by requestDate.
- **Pending count:** `getPendingRestockRequestCount()` + `getRestockRequestCount`, `restockQueue.size()`, `0` empty; no hardcoded dashboard value; synchronized O(1); no scan.
- **Returned data safe.** No raw queue returned; snapshots cannot clear/modify queue; request has no setters; product returned/edited separately cannot mutate internal product. 
- **Validation** `validateRestockRequest`, `validateProduct`, product update/add checks run before application mutation. `requestedQuantity` cannot overflow at creation but can be invalidated only by test reflection; processing rechecks. No invalid request can enter through public API. 
- **Synchronization.** Every shared read/change + restock + validation + monitoring operation is `synchronized` on one InventoryService; concurrent HTTP requests serialized. Checks + validation + mutation + `poll` + refresh under same lock; no external exposure; atomic relative to other service operations. Empty/failed operations do not accidentally remove older/newer requests. (No claim of lock-free concurrency.)

**Time and space complexity (Java comments + phase summary; theoretical, not measured)**

Let n = products, r = currently pending restock requests; raw `offer`, `poll`, `peek` queue operations vs complete synchronized service operations are distinguished. Rebuilding/product scans/frontend/disk/persistence are separate.

- `createRestockRequest` / `enqueueRestockRequest`: raw `offer` **amortized O(1)** insertion; complete creation **O(n + r)** time from validation + scanning pending IDs + `ensureConsistency`, not just O(1); **O(1)** retained request; temporary O(n+r); output O(1). `requestDate` O(1).
- `peekRestockRequest` / `peekNextRestockRequest`: **O(1)**; safe output copy O(1); no state change.
- `removeNextRestockRequest` cancellation: raw `poll` amortized O(1); returned copy O(1); original FIFO remaining order retained. Product quantity untouched. No explicit O(n+r) `ensureConsistency` in current method, though other operations call it; raw vs complete stated.
- `processNextRestockRequest`: **O(1 + n + r checks)** / conventionally O(n + r); raw `peek` + `poll` amortized O(1); product lookup average O(1); **not** an O(1) complete service claim; O(1) arithmetic + overflow; O(1) candidate + temporary O(n+r); no PriorityQueue rebuild. `ensureConsistency` O(n+r). Subsequent dashboard O(n), low-stock O(n + m output), ordered expiry O(n log n), sorted output O(n log n); counts O(1 output keys). Complete user-facing operation cost must include those requested reads + synchronization waiting + any future persistence; raw queue insertion complexity does not imply complete O(1).
- `getRestockRequests` / `getPendingRestockRequests`: **O(r)** time + independent output O(r); empty O(1); FIFO order retained.
- `getPendingRestockRequestCount` / `getRestockRequestCount`: **O(1)** time + O(1) space; no scan; no mutation.
- `refreshInventoryAndDashboardData`: O(n+r); O(n+r); output none; no cache to invalidate + no rebuild.
- `getProductList`, expiry/stock dashboard counts/filters, earliest expiry, ordered expiry retain earlier documented complexities. Product add/update/delete costs include their required PriorityQueue rebuild/checks + restock FIFO cleanup where applicable. 
- Space/time claims are structure-operation bounds + complete currently implemented service checks separately; no rendering/frontend/network/database/JSON disk claims.

**Tests added**

`src/test/java/edu/hitms/inventory/service/RestockRequestManagementTest.java` — **12 real JUnit tests**. No new dependency; existing test-scope JUnit Jupiter. 

Tests include:
- Required FIFO test `threeRequestsAreProcessedInExactOrderTheyWereReceived`: three real requests R1/R2/R3 received first/second/third, processed first/second/third; interim pending order; `peek` no removal; final empty; independently checks returned received/processed IDs equal `[R1,R2,R3]`. RequestDate/FIFO independence test.
- Create `offer`, immutable safe snapshot, `requestDate` recorded automatically between `LocalDateTime.now()` bounds; lower-level `enqueueRestockRequest` retains explicitly recorded requestDate but still validates it.
- Validation: null/blank requestId; null/blank productId; product not in `productMap`; non-positive + `Integer.MIN_VALUE` quantity; unique pending requestId; no queue changes. Positive valid request accepted. Non-integer/non-numeric rejection deferred to future controller because Java `int`.
- No newer bypass blocked oldest; FIFO pending; product still exists at processing (test-only removal); quantity + order + pending unchanged on invalid operation.
- Invalid quantity defensive recheck; overflow validation; exact `Integer.MAX_VALUE - 1 + 1` fit; overflow at `Integer.MAX_VALUE + 1` rejected; product quantity + request unchanged + removal not performed. Existing inventory quantity can legally reach `Integer.MAX_VALUE`; further restock rejected.
- Processing checks `requestId`, `productId`, requestedQuantity, requestDate, currentQuantity; increases existing product quantity; removes processed head; FIFO rest kept; request/product safe. 
- Dashboard + inventory refresh after processing; `OUT_OF_STOCK` -> `IN_STOCK`, separate counts corrected, low-stock filters updated, product list + PriorityQueue + map/list shared references still consistent; no expiry rebuild claimed.
- Process adds to existing quantity across multiple FIFO requests; final quantity correct.
- Empty `peek`, `process`, `remove`, `poll`/process alias, snapshots, counts; no inventory/dashboard changes.
- Safe returned copies/lists; no internal exposure.
- Empty inventory + validation tests in existing suites + concurrency test still re-run.

**Modified files**

- `src/main/java/edu/hitms/inventory/service/InventoryService.java`
  - `java.time.LocalDateTime`.
  - Replaced provisional restock section with complete `createRestockRequest`, `enqueueRestockRequest`, `peek`, `processNextRestockRequest`, `removeNextRestockRequest`, snapshots, counts, `refreshInventoryAndDashboardData`; `getPendingRestockRequests`, `peekNextRestockRequest`, `processOldestRestockRequest`, `getRestockRequestCount`, `create`; processing helpers; validation.
  - `validateRestockRequest` checks productMap; `ensureConsistency` checks restock `productId`; added integer overflow check; no rebuild on quantity-only restock; synchronization.
  - Currently `requestId` uniqueness scope is **among pending restock requests**; no separate permanently-processed ID registry is claimed. No schema change.
- `src/test/java/edu/hitms/inventory/service/RestockRequestManagementTest.java` (new; 12).
- `src/test/java/edu/hitms/inventory/service/InventoryServiceTest.java` — two pre-existing restock tests corrected to insert `P1`/`P2` first; no tests removed.
- `PROJECT_PLAN.md` — current phase, checklist, implementation, complexity, conflict resolution, test results, modified files, remaining issues.
- No REST/frontend/persistence/unrelated changes; `README`, `AGENTS`, `Product`, `RestockRequest`, `InventorySettings`, app/config/pom unchanged in this phase. (`RestockRequest` already has required fields + immutable `LocalDateTime`.) 
- **Conflicts resolved:** current phase supersedes prior provisional comments saying restocks can name unadded products + no restock processing in earlier phases; currently product ID must exist + pending restock `productId` must remain in `productMap`. Required expiry classifications from immediately prior phase unaffected. We identify rather than silently change architecture; no new structure introduced.

**Test results**

- Full `mvn test` run executed: **Tests run: 61, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**.
- Previously `ExpiryAndStockMonitoringTest` 16 + `InventoryServiceTest` 21 + `ProductManagementTest` 12 + `RestockRequestManagementTest` 12 = **61**.
- Verification on restarted workspace recovered existing `RestockRequestManagementTest`; corrected one test checked-exception declaration + test scaffolding; corrected two existing restock tests for required product existence; no production test failures remain.
- Full test run output actual; no screenshots/results invented. 
- Final clean rebuild executed: `mvn clean test`; **Tests run: 61, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. Fresh compilation: **5 production + 4 test source files**, `javac release 17`. `javap` confirmed emitted class-file **major version 61** (Java 17).
- Final `mvn test` after documentation update recorded in verification output.

**Stop:** wait for the next approved development phase.

### REST API layer + JSON + static frontend serving

**Completed work**

- Clean Spring Boot `@RestController`s, no business logic moved into controller arithmetic/scans; controller responsibility limited to HTTP routing, DTO conversion/type checks required by Java, calling synchronized `InventoryService`, response mapping; business validation/classification/state changes remain in `InventoryService`. Constructor injection. Same origin `/api`.
- **Product endpoints:**
  - `GET /api/products` — full `ArrayList` inventory safe `ProductResponse`; `GET /api/products/{id}`; `GET /api/products/search?name=`; `POST /api/products`; `PUT /api/products/{id}`; `DELETE /api/products/{id}`.
  - `ProductRequest`: `productId`, `productName`, `category`, `Integer quantity`, `BigDecimal unitPrice`, optional `supplierName`, `LocalDate expiryDate`. POST `productId`; PUT path id immutable + optional matching body id check + full validation + update; POST/PUT cannot change existing `productId`. 
  - `ProductResponse`: product fields + backend `expiryStatus`, `stockStatus`, `remainingDays`, `expired`. Safe copies; `supplierName=null`; `unitPrice` JSON number; expiry dates ISO `LocalDate`.
  - Validation `productId` non-null/non-blank/unique; `productName` required; `category` required; `quantity` required non-negative Java integer; `unitPrice` required non-negative `BigDecimal`; `expiryDate` required valid; expired products allowed; supplier optional. Invalid update validated before any field change. 
- **Expiry endpoints:** `GET /api/expiry`, `/api/expiry/earliest`, `/api/expiry/expired`, `/api/expiry/near-expiry`.
  - `/api/expiry` all products in earliest expiry + productId tie order + backend fields. `/earliest` PriorityQueue `peek`, no removal; empty JSON `null` + HTTP 200 + JSON content type. `/expired`, `/near-expiry` shared classifiers + safe snapshots; empty list. `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE` only backend statuses. Clients must render returned backend status, no separate frontend rules.
- **Stock endpoints:** `GET /api/stock/low`, `/api/stock/out-of-stock`. `LOW_STOCK` + `OUT_OF_STOCK` separate; `OUT_OF_STOCK` excluded from `LOW_STOCK`. `IN_STOCK`. `lowStockThreshold`. Empty lists. 
- **Restock endpoints:** `GET /api/restock`, `GET /api/restock/next`, `POST /api/restock`, `POST /api/restock/process`.
  - `RestockRequestCreate`: `requestId`, `productId`, `Integer requestedQuantity`. `requestedQuantity` positive integer; `requestId` unique among pending; `productId` currently in `productMap`. `requestDate` recorded automatically `LocalDateTime.now()`, not accepted from caller. FIFO ordered snapshots; empty `GET /next` JSON `null` + HTTP 200. 
  - `RestockRequestResponse`: `requestId`, `productId`, `requestedQuantity`, `requestDate`. `POST /api/restock` calls `createRestockRequest` / `offer`, appends at tail; HTTP 201. `POST /api/restock/process` calls `processNextRestockRequest`; returns `RestockProcessResponse(processed,restockRequest,message)`; empty returns `processed=false`, `restockRequest=null`, message + HTTP 200. FIFO order, no newer bypass; invalid/overflow oldest leaves queue + quantity; verifies product still exists; applies restock to shared Product; removes oldest with `poll`; no unnecessary PriorityQueue rebuild; inventory + dashboard recalculated. 
  - `GET /api/restock` snapshot + `GET /next` `peek`, not `poll`. No raw queue exposed. No separate restock processing endpoint conflicts.
- **Dashboard endpoint:** `GET /api/dashboard`, `DashboardResponse`; actual current `totalProducts`, `expired`, `expiresToday`, `nearExpiry`, `safe`, `outOfStock`, `lowStock`, `inStock`, `pendingRestockRequests`. Separate keys; counts derived from `getExpiryStatusCounts`, `getStockStatusCounts`, `restockQueue.size`, `productList.size`; empty returns zeros; no hardcoded data/cache; expiry counts sum n, stock counts sum n; `LOW_STOCK` + `OUT_OF_STOCK` not merged. 
- **Settings endpoints:** `GET /api/settings`, `PUT /api/settings`. `InventorySettingsRequest(lowStockThreshold,expiryWarningDays)`, `InventorySettingsResponse`. Both required full replacement; non-negative Java integers; defaults 10 + 30; invalid attempts leave existing both thresholds unchanged; `InventorySettings` + service used; shared classification immediately reflects saved settings. 
- **DTOs** added `ProductRequest`, `ProductResponse`, `RestockRequestCreate`, `RestockRequestResponse`, `RestockProcessResponse`, `DashboardResponse`, `InventorySettingsRequest`, `InventorySettingsResponse`, `MessageResponse`, `ErrorResponse`. No raw model mutation/aliases; immutable `RestockRequest`. `BigDecimal`, `LocalDate`, `LocalDateTime`. No unnecessary DTO framework.
- **Global exception handler** `@RestControllerAdvice` `GlobalExceptionHandler`, JSON `ErrorResponse(status,error,message)`, no stack traces/fake success. `ProductNotFoundException`, `DuplicateProductException`.
  - `IllegalArgumentException` → **400 Bad Request** + meaningful message; `ProductNotFoundException` → **404 Not Found**; `DuplicateProductException` → **409 Conflict**; malformed JSON, invalid `LocalDate`, invalid `BigDecimal`, wrong type, **fractional/non-numeric integer**, missing field/value → 400; `MissingServletRequestParameter`, `MethodArgumentTypeMismatch`, `HttpMessageNotReadableException`; `IllegalStateException`, restock overflow/blocked conflicts → 409 Conflict; unexpected `Exception` → 500. Duplicate product ID conflict mapping precedes `IllegalArgumentException`. Restock request ID duplicate currently 400 (not duplicate **product** ID 409); no other requirement conflict. 
  - Product not found `GET/PUT/DELETE`, restock product not found, restock process product disappeared → 404 where `ProductNotFoundException`. Missing `GET /api/products/{id}` + `PUT` + `DELETE`. Invalid `id`, blank/unknown etc. 400/404 as appropriate. Missing `GET /api/products/search` `name` → 400. 
- **HTTP success statuses:** `GET` 200; `POST /api/products` 201; `PUT` 200; `DELETE` 200 JSON `MessageResponse`, not 204, because JSON success response requested; `POST /api/restock` 201; `POST /api/restock/process` 200; `PUT /api/settings` 200. Empty successful reads return `[]`, JSON `null`, `processed=false`, or zero counts, not errors. 
- **JSON + integer strictness** `application.properties`: `spring.jackson.deserialization.accept-float-as-int=false`. `JsonIntegerConfiguration` `@Configuration`, `Jackson2ObjectMapperBuilderCustomizer`; `objectMapper.coercionConfigFor(Integer.class).setCoercion(CoercionInputShape.String, CoercionAction.Fail)`. **Issue reproduced + fixed:** Jackson was truncating `1.5` to `1`; another focused check found numeric string `"1"`. Both now rejected. `1.5`, `1`, `"many"`, `"1"`, `null`, missing `requestedQuantity`, `Integer.MIN_VALUE`, `0`, negative, malformed JSON, invalid dates all covered; valid integer `1` still accepted. Similar `Integer` DTOs protected. No custom fractional validation in controller; configured at JSON boundary + service validation.
- **Static frontend serving** Spring Boot standard `src/main/resources/static`. Created real `src/main/resources/static/index.html` minimal HTML5 document titled + `<h1>Smart Inventory &amp; Expiry Management System</h1>`. Spring `WelcomePageHandlerMapping` registers `static/index.html`; `GET /` forwards `index.html`; `/index.html` serves `Content-Type: text/html`. Same origin backend `/api`. No Bootstrap asset added; no React/Angular/Vue/TypeScript; no CSS/JS placeholder; actual frontend features remain pending. Test verifies `/` forwarded URL + dispatches `/index.html`, checks title content + HTML content type. 
- **Dependency:** replaced test-scope `org.junit.jupiter:junit-jupiter` with test-scope `org.springframework.boot:spring-boot-starter-test`, version managed Spring Boot 3.5.0. Existing unit tests run; no new runtime database/frontend dependency. No microservice/enterprise pattern. 
- **Synchronization** `synchronized` inventory + restock + monitoring + validation + settings + `refreshInventoryAndDashboardData`; concurrent HTTP requests serialized. 

**Tests added**

`RestApiIntegrationTest` full Spring Boot `@SpringBootTest` + `@AutoConfigureMockMvc` + real `ObjectMapper` JSON, resetting actual inventory/restock/settings per test. Integration tests **all major required endpoints**, not mocks/fakes; no test results invented.

Coverage includes:
- product POST/GET list/GET id/search partial case-insensitive/PUT full fields/DELETE; status; safe output; supplier null; unknown + duplicate + blank + invalid + invalid update atomicity; malformed JSON; invalid date; integer; fractional; numeric/non-numeric; missing required; duplicate ID; product id matching; delete matching restock cleanup already in service tests.
- expiry list/earliest/expired/near + empty + exact backend statuses + ordering + no PriorityQueue removal; stock low/out + separate + empty + threshold + classification; `EXPIRES_TODAY` tested in backend expiry tests; `SAFE`, `NEAR_EXPIRY`, `EXPIRED`, `IN_STOCK`, `LOW_STOCK`, `OUT_OF_STOCK`. 
- restock create/list/next/process + FIFO + pending + `requestDate` + processing quantity + dashboard + invalid + duplicate + unknown + empty + overflow + no newer bypass + no order/product changes + JSON `null` + process empty; restock FIFO exactly three tests in service + API FIFO. 
- dashboard actual separate counts + empty; settings read/replace/validate + shared effect; static `index.html` same origin. 
- Existing 61 tests retained + re-run. 

**Modified files**

- `pom.xml` test dependency update.
- `src/main/resources/application.properties` strict integer + comment.
- `src/main/java/edu/hitms/inventory/config/JsonIntegerConfiguration.java`
- `src/main/java/edu/hitms/inventory/exception/ProductNotFoundException.java`
- `src/main/java/edu/hitms/inventory/exception/DuplicateProductException.java`
- `src/main/java/edu/hitms/inventory/exception/GlobalExceptionHandler.java`
- `ProductNotFoundException`, `DuplicateProductException`. 
- DTOs listed above in `src/main/java/edu/hitms/inventory/dto/`.
- `ProductController`, `ExpiryController`, `StockController`, `RestockController`, `DashboardController`, `SettingsController` in `src/main/java/edu/hitms/inventory/controller/`.
- `InventoryService.java` — `ProductResponse`, `DashboardResponse`, shared response/filter methods, backend mapping, product/restock `ProductNotFound`, `DuplicateProduct`, safe outputs; no change to mandatory collection types. 
- `InventoryServiceTest`, `ProductManagementTest`, `RestockRequestManagementTest`, `ExpiryAndStockMonitoringTest` existing restock/product tests adjusted only where newly required `ProductNotFoundException`, `DuplicateProductException`, product existence applies; no prior valid functionality removed. 
- `src/test/java/edu/hitms/inventory/RestApiIntegrationTest.java`. 
- `src/main/resources/static/index.html`. 
- `PROJECT_PLAN.md`; `AGENTS.md` untouched. 
- No JSON persistence or other unapproved feature; no SQL/MongoDB/JPA/Hibernate; no React/Angular/Vue/TypeScript. 

**Test results**

- Full `mvn test` run executed: **Tests run: 76, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. 
- Strict numeric-string reproducer + corrected focused test executed; focused test **1 passed**. One intentionally failing check reproduced numeric-string coercion before production config; production then fixed. Another focused reproducer reproduced `1.5` truncation before `accept-float-as-int=false`. Test compile corrections corrected no production test issue. 
- **Final clean rebuild executed:** `mvn clean test`; fresh compilation; **Tests run: 76, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. **25 production + 4 test source files**, `javac release 17`. Breakdown `RestApiIntegrationTest` 15 + `ExpiryAndStockMonitoringTest` 16 + `InventoryServiceTest` 21 + `ProductManagementTest` 12 + `RestockRequestManagementTest` 12 = **76**. `javap` confirmed class-file **major version 61** (Java 17). 
- Restock `RestockRequestManagementTest` + existing service tests remain included; original totals not substituted for actual output. 
- No claim for unimplemented frontend rendering beyond static page + test; no claim for JSON persistence; no screenshots; no external URLs; no fake test results. 
- Non-blocking JDK test warnings may include Mockito self-attach/dynamic agent and Spring Boot invalid-request logs; no test failures. No Mockito agent configuration added. 

**Remaining issues**

- Actual frontend page has no Bootstrap or feature UI in this REST phase; frontend synchronization phase pending. Frontend must consume backend status + counts rather than implementing classification. 
- JSON persistence pending. 
- Local JSON persistence pending. 
- JDK 17 runtime unavailable; verification on installed JDK 21 targets release 17. 
- Updated university report absent. 
- Request ID uniqueness scope remains among pending restocks; no permanently processed ID registry claimed. 
- No claim `GET /api/restock/next` returns empty body; it returns valid JSON `null`. 
- No `204`; successful DELETE returns HTTP 200 JSON confirmation. 
- `IllegalStateException` maps to HTTP 409; `IllegalArgumentException` invalid input maps 400; no fake error responses. 

**Stop:** wait for the next approved development phase.

### Responsive Bootstrap 5 frontend + REST API integration

**Completed work**

- Replaced the placeholder static page with a hash-routed single-page application under `src/main/resources/static/`. Eight sections are reachable without a server rewrite: Dashboard, Product Management, Inventory, Expiry Monitor, Low Stock, Restock Requests, Settings, About Project. The existing `<title>` and heading text required by the static-serving test were retained.
- **Technology:** HTML5, CSS3, Bootstrap 5.3.3, Bootstrap Icons 1.11.3, vanilla ES modules. Bootstrap CSS/JS and icon fonts are vendored locally under `static/vendor/` (no CDN at runtime). No React/Angular/Vue/TypeScript, no chart library, no extra runtime dependency.
- **Dashboard:** seven stat cards read from `GET /api/dashboard` (products, inventory value, expired, near expiry, low stock, out of stock, pending restocks); inventory value is calculated from real product `quantity × unitPrice` values, never hardcoded. Upcoming-expiry table comes from `GET /api/expiry`; low-stock overview combines `GET /api/stock/out-of-stock` and `GET /api/stock/low`; category chart aggregates real `GET /api/products` counts and values as CSS bars.
- **Product Management:** `GET /api/products`, backend search `GET /api/products/search?name=`, create, edit, and delete; client-side HTML validation plus backend error messages; destructive delete uses the shared confirmation modal; rows show backend `expiryStatus`/`stockStatus`; loading, empty, and error states.
- **Inventory:** complete `ArrayList` traversal via `GET /api/products`; summary products/units/value cards; client-side text/category/stock-status filters, reset, and refresh. Backend classifications are displayed unchanged.
- **Expiry Monitor:** counts from `GET /api/expiry`, earliest item from `GET /api/expiry/earliest` (handles empty JSON `null`), status filter buttons, and an earliest-first table. Statuses are never recalculated in JavaScript.
- **Low Stock:** separate out-of-stock and low-stock tables; threshold displayed from `GET /api/settings`; each row can open the shared restock modal with the product preselected.
- **Restock Requests:** pending count, total pending units, next request from `GET /api/restock/next`, FIFO table, new-request modal, and confirmation-driven `POST /api/restock/process`. Processing refreshes the queue and the product data shown elsewhere on the next visit.
- **Settings:** loads and saves `lowStockThreshold` and `expiryWarningDays` through `GET/PUT /api/settings`, validates non-negative integers, offers reset-to-defaults, and explains how thresholds classify records.
- **About Project:** truthful academic/project information, technology stack, mandatory data structures with theoretical complexity, REST endpoint summary, and an explicit note that JSON persistence is still pending.
- **Shared frontend modules:** `api.js` (all REST calls + `ApiError`), `ui.js` (HTML escaping, number/currency/date formatting, status badges, loading/empty rows, toasts, confirmation modal, form helpers), `app.js` (hash router, sidebar, page metadata), plus one module per page and a shared `restock-modal.js`.
- **Reusable UI:** dark-navy sidebar, sticky header with breadcrumb/page title/date, white content panel, blue accent, rounded cards with subtle shadows, consistent status colours (green safe/in stock, amber near expiry/low stock, red expired/out of stock, blue informational), accessible labels, focus-visible styles, skip link, ARIA live regions for toasts, and `prefers-reduced-motion` support. No fake statistics, placeholder rows, or invented data.
- **Responsive behaviour:** sidebar becomes an off-canvas drawer with backdrop below `992px`; stat grids and toolbars reflow; below `576px` the dense Products and Inventory tables become labelled stacked cards, while Dashboard/Expiry/Low Stock/Restock tables use a compact layout that fits the viewport. Every dynamic value is inserted with `escapeHtml` to avoid HTML injection from product data.

**Files added / modified**

- `src/main/resources/static/index.html` — full application shell, eight page sections, shared modals, toast container.
- `src/main/resources/static/css/styles.css` — design system, components, responsive breakpoints, stacked/compact table rules.
- `src/main/resources/static/js/` — `api.js`, `ui.js`, `app.js`, `dashboard.js`, `products.js`, `inventory.js`, `expiry.js`, `low-stock.js`, `restock-modal.js`, `restock.js`, `settings.js`, `about.js`.
- `src/main/resources/static/vendor/` — Bootstrap 5.3.3 CSS/JS, Bootstrap Icons 1.11.3 CSS and fonts.
- `src/test/java/edu/hitms/inventory/RestApiIntegrationTest.java` — static-serving test now also requests `/css/styles.css` and `/js/app.js` and checks expected content.
- `README.md` — frontend stack, local vendor assets, hash routes, and remaining persistence note.
- `PROJECT_PLAN.md` — this phase record.
- No backend service, DTO, controller, model, or persistence code was rewritten; prior REST behaviour and the 76-test baseline were preserved.

**Verification performed**

- `node --input-type=module --check` executed for all 12 JavaScript modules: all parsed successfully.
- `mvn clean test`: **Tests run: 76, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS** (15 REST + 16 expiry/stock + 21 inventory service + 12 product management + 12 restock management). Fresh production/test compilation with `javac release 17`.
- End-to-end browser verification executed with headless Chrome through Playwright against the running Spring Boot application. Real records were created through the REST API first (10 products, 3 restock requests); no fabricated page data was injected.
  - Dashboard statistic cards matched `GET /api/dashboard` exactly; category chart rendered six real categories; upcoming-expiry table contained the expected six rows.
  - Product search returned the expected single backend result; create, edit, and delete flows each updated the table and the backend state; delete used the confirmation modal.
  - Inventory filters reduced the table to the expected rows and reset correctly.
  - Expiry counters/filters matched backend statuses; earliest-expiry panel showed the correct product.
  - Restock request created from Low Stock was accepted with HTTP 201; FIFO processing through the UI updated the shared product quantity, verified again through `GET /api/products/{id}`.
  - Settings change persisted through `PUT /api/settings` and was restored afterwards.
  - Mobile verification at `390×844`: sidebar opens/closes correctly, no document-level horizontal overflow, stacked Products/Inventory cards and compact tables reported zero inner horizontal overflow, and no browser console errors or uncaught exceptions occurred.
  - Screenshots were captured locally for visual review only; none are committed or claimed as repository artifacts.
- The browser script lives in a temporary verification directory, not in the repository; frontend verification is therefore reproducible evidence of this run, not an automated suite shipped with the project.

**Design decisions and conflicts**

- Hash routing (`#/dashboard`, `#/products`, ...) was chosen so no server-side fallback controller or rewrite rule is required; Spring Boot continues to serve one `index.html`.
- Bootstrap and Bootstrap Icons were vendored locally instead of using a CDN, keeping the application runnable offline and avoiding an external runtime dependency.
- The category chart uses CSS bars and real counts rather than adding a charting library.
- Expiry and stock statuses, `remainingDays`, and counts are always rendered from backend responses. The only client-side aggregation is inventory value, category counts/values, and filter totals over real product records; no competing classification rules exist in JavaScript.
- Low Stock and Restock Requests share one restock form so request creation behaves identically from both pages.
- The confirmation modal resolves `true` only when the confirm button is pressed; cancel, close, backdrop, and Escape resolve `false`.

**Remaining issues**

- Local JSON persistence is still not implemented; inventory and restock data remain in memory and reset when the backend restarts. The frontend therefore reflects the current live memory state only.
- The updated university project report is still absent from the workspace.
- Verification ran on JDK `21.0.11` with `release 17`; an installed JDK 17 runtime is still unavailable.
- Frontend verification is a manually executed browser script, not a committed test suite; the repository currently automates backend tests only.
- On wide desktop layouts, transient success toasts can briefly cover part of the header statistics area before auto-dismissing.

**Test results**

- Actual final command: `mvn clean test` — **76 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- Actual browser run: **FRONTEND VERIFICATION PASSED**; all asserted flows listed above completed, with no console errors or page exceptions.
- No test result, screenshot, or feature behaviour is claimed beyond what was executed.

**Stop:** wait for the next approved development phase.

### Frontend requirement refinements: ID search, inventory sorting/pagination, submission safety

**Completed work**

- **Product Management search modes:** the search area now offers a field selector. Name search keeps using `GET /api/products/search?name=`; exact ID search uses the existing `GET /api/products/{id}` endpoint. A `404` is rendered as a friendly "Product ID not found" empty state instead of an error, and the placeholder/aria-label follow the selected mode. No new endpoint was added because the single-product endpoint already performs the `HashMap` lookup.
- **Inventory controls:** added an expiry-status filter (safe, near expiry, expires today, expired), a sort selector for name, quantity, unit price and expiry date in both directions, and pagination with a 5/10/25 rows-per-page selector, Previous/Next buttons, a "Page X of Y" label and a "Showing X–Y of Z products" count. Sorting keeps a deterministic product-ID tie-break, every filter change returns to page 1, resets restore all defaults, and the table distinguishes "no inventory yet" from "no matching products".
- **Expiry Monitor urgency:** rows are highlighted by the backend-supplied `expiryStatus` (expired red, expires today amber, near expiry pale amber) with a coloured leading border, plus the existing status badges. JavaScript still never derives classification.
- **Restock Requests:** the oldest request is highlighted and labelled "Next to process" in the FIFO table; after processing, both the queue and the dashboard page data are reloaded from the REST API so counts and product quantities stay consistent.
- **Submission safety:** product create/edit, restock request creation, settings saving and restock processing each have an in-flight guard, so repeated submits or clicks cannot send duplicate requests. Buttons are disabled and show a loading label while a request is pending.
- **Modal reliability:** `hideModal` now retries once the opening fade finishes, because Bootstrap silently ignores `hide()` during that transition. Browser verification caught a product being saved while the dialog stayed open when the form was submitted immediately after opening.
- **Network failure handling (verified):** aborting `GET /api/products` produced the "Unable to load products" state plus an error toast, and refreshing restored the table. All page loads and mutations surface backend or connection errors through `ApiError` messages.

**Files modified**

- `src/main/resources/static/index.html` — search-mode selector, inventory expiry/sort/page-size controls, pagination footer, "Used for" data-structure text on About Project.
- `src/main/resources/static/css/styles.css` — expiry/next-request row urgency styles, table footer and pagination styling, mobile wrapping rules for compact tables.
- `src/main/resources/static/js/products.js` — ID search, result subtitles, duplicate-submit guard.
- `src/main/resources/static/js/inventory.js` — filters, sorting, pagination, counts, reset, empty/error states.
- `src/main/resources/static/js/expiry.js` — row urgency highlighting from backend status.
- `src/main/resources/static/js/restock.js` — next-request highlighting, processing guard, dashboard refresh.
- `src/main/resources/static/js/restock-modal.js`, `settings.js` — duplicate-submit guards.
- `src/main/resources/static/js/ui.js` — reliable modal closing.
- No Java source, DTO, controller, service or test file was changed in this phase.

**Verification performed**

- `node --input-type=module --check` executed for all 12 JavaScript modules: all parsed successfully.
- `mvn clean test`: **Tests run: 76, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS** (backend baseline unchanged: 15 REST + 16 expiry/stock + 21 inventory service + 12 product management + 12 restock management).
- End-to-end browser verification against the running application with 10 real products and 3 real restock requests created through the API:
  - Name search returned the backend match; exact-ID search returned `P-1004`, and the unknown ID `P-9999` produced the not-found empty state rather than an error.
  - Double-submitting the product form sent exactly one `POST /api/products`; the new product appeared, its `<img onerror>` name was rendered as text, editing changed the quantity, and delete required confirmation.
  - An aborted `GET /api/products` request showed the failure state and toast; refreshing recovered the full table.
  - Inventory pagination with 5 rows per page reported "1–5 of 10" / "Page 1 of 2", sort by name, quantity, price and expiry produced the expected first rows, stock/expiry/category filters reduced the table to the expected counts, and reset restored every default.
  - The Expiry Monitor highlighted exactly 1 expired, 1 expiring-today and 5 near-expiry rows with the earliest product in the summary panel.
  - Low Stock opened the shared modal with the product preselected; Restock Requests showed the new request, highlighted `REQ-2001` as next, and processing it updated the product quantity to 30 (confirmed with `GET /api/products/P-1003`) and refreshed the dashboard counts.
  - Double-submitting the settings form sent exactly one `PUT /api/settings`, and the saved value was confirmed through `GET /api/settings` before being restored.
  - Mobile checks at `390×844` and `320×700`: no document-level or table-level horizontal overflow on any page, including the previously overflowing restock table; no browser console errors or page exceptions.
- Screenshots were reviewed locally only; the browser script lives in a temporary directory outside the repository.

**Remaining issues**

- Local JSON file persistence is still unimplemented, so data resets when the backend restarts.
- The updated university project report is still absent from the workspace.
- Verification ran on JDK `21.0.11` compiling with `release 17`; an installed JDK 17 runtime is still unavailable.
- The browser verification script is not part of the repository; only backend tests are automated.

**Test results**

- Actual final command: `mvn clean test` — **76 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- Actual browser run: **PHASE 2 FRONTEND VERIFICATION PASSED**, followed by a mobile overflow check at 390px and 320px that also passed.

**Stop:** wait for the next approved development phase.

### JSON File Persistence

**Completed work**

- **InventoryState model**: Created `InventoryState` containing `List<Product> products`, `List<RestockRequest> restockRequests`, and `InventorySettings settings`. Each product stored once; HashMap/ArrayList/PriorityQueue/ArrayDeque reconstructed from lists on load.

- **PersistenceService**: Handles all JSON file I/O using Jackson with JavaTimeModule for LocalDate/LocalDateTime support. `WRITE_DATES_AS_TIMESTAMPS` disabled; `LocalDate`/`LocalDateTime` serialized as ISO-8601 strings. Single file `inventory-state.json`; configurable data directory (`inventory.data-directory`, default `data`).
  - **Load**: Reads `inventory-state.json`. Missing file → empty inventory + default settings. Malformed JSON or invalid records → logs clear error, preserves existing file, in-memory unchanged, **no partial records**, saving blocked until repaired/removed + restart. Validates every loaded record before any collection is touched: rejects duplicate product IDs, invalid products, invalid restock requests, duplicate pending requestId, requests for missing products, invalid settings. Reconstructs HashMap, ArrayList, PriorityQueue (using EXPIRY_ORDER comparator), and ArrayDeque (FIFO order).
  - **Save**: Writes complete state snapshot after every successful mutation. Builds temporary file in same directory; replaces existing file atomically where supported; when atomic replacement is not supported, explicit backup + copy + best-effort restore fallback. No silently ignored file-writing failures.

- **InventoryService integration**: Added internal methods for reconstruction (`clearForReconstruction`, `addProductInternal`, `enqueueRestockRequestInternal`, `setInventorySettingsInternal`). `persistOrRollback(InventoryState snapshotBefore)` called after every mutation: `addProduct`, `updateProduct`, `updateExpiryDate`, `deleteProduct`, `enqueueRestockRequest` (including `createRestockRequest`), `removeNextRestockRequest`, `processNextRestockRequest`, `setInventorySettings`, `setLowStockThreshold`, `setExpiryWarningDays`. **Snapshot-and-rollback**: full deep `InventoryState` snapshot captured under the `synchronized` lock before mutation; mutations validate before changing state; on any save failure, `restoreStateSnapshot` restores productMap + productList + expiryQueue + restockQueue + settings to previously valid state, rebuilding shared references + FIFO order; `PersistenceFailedException` rethrown; operation not reported as successful. If saving fails, `PersistenceService` never replaces an existing valid persisted file unless replacement had already started in a non-atomic fallback (best-effort restore); callers receive a meaningful error.

- **Model Jackson support**: Added `@JsonCreator` + `@JsonProperty` constructors to `Product`, `RestockRequest`, `InventorySettings` for deserialization.

- **Configuration**: `PersistenceConfig` wires services and triggers `loadPersistedState()` on startup via `CommandLineRunner`.

- **Development sample data**: `PersistenceService.loadSampleData()` loads 8 products with varied quantities/expiry dates and 3 restock requests into empty inventory only (never overwrites). Endpoint `POST /api/dev/sample-data` for manual testing.

- **DevController**: Added `POST /api/dev/sample-data`, `POST /api/dev/force-save`, `GET /api/dev/state-file` for development use only.

- **Tests**: 26 tests in `PersistenceTest` covering all 11 required scenarios plus snapshot-and-rollback for every mutation:
  1. Adding products and restarting → products restored
  2. Updating products and restarting → updates restored
  3. Deleting products and restarting → deletion persisted
  4. Restoring pending restock requests in FIFO order → order preserved
  5. Processing restock request and restarting → processed removed, quantity updated, remaining kept
  6. Restoring inventory settings → thresholds restored
  7. Missing state file → empty inventory + defaults
  8. Malformed JSON → bad file preserved; no silent overwrite; in-memory unchanged; saving blocked until repaired/removed + restart. Separate test also verifies malformed + later mutation cannot replace original.
  9. Persistence failure (injected `FailingPersistenceService`) → previous in-memory state restored, disk unchanged, operation rejected
  10. Failed restock operation → quantity not increased; same request still pending (in FIFO order); nothing lost; disk unchanged; consistency holds. (Also separate test: integer-overflow rejection leaves quantity + request unchanged.)
  11. Failed save → map/list/PQ/restock + settings consistent
  - Plus rollback tests for update product, delete product (product + cancelled restocks restored in FIFO order), expiry change, create restock, remove restock, settings; duplicate product IDs rejected; invalid records rejected; requests for missing products rejected; temp file cleaned up; LocalDate + LocalDateTime round-trip; priority queue rebuild on load.

**Files added / modified**

- `src/main/java/edu/hitms/inventory/model/InventoryState.java` (new)
- `src/main/java/edu/hitms/inventory/model/Product.java` — added `@JsonCreator`/`@JsonProperty` constructor
- `src/main/java/edu/hitms/inventory/model/RestockRequest.java` — added `@JsonCreator`/`@JsonProperty` constructor
- `src/main/java/edu/hitms/inventory/model/InventorySettings.java` — added `@JsonCreator`/`@JsonProperty` constructor
- `src/main/java/edu/hitms/inventory/service/PersistenceService.java` (new)
- `src/main/java/edu/hitms/inventory/service/InventoryService.java` — internal methods, `captureStateSnapshot()`, `restoreStateSnapshot()`, `persistOrRollback()`, persistence integration
- `src/main/java/edu/hitms/inventory/exception/PersistenceFailedException.java` (new)
- `src/main/java/edu/hitms/inventory/config/PersistenceConfig.java` (new)
- `src/main/java/edu/hitms/inventory/controller/DevController.java` (new)
- `src/main/resources/static/index.html` — updated About Project persistence note
- `src/test/java/edu/hitms/inventory/service/PersistenceTest.java` (new; 26 tests)
- `PROJECT_PLAN.md` — this phase record

**Verification performed**

- `mvn clean test`: **Tests run: 102, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS** (76 baseline + 26 persistence). Fresh compilation with `javac release 17`, class-file major version 61.
- All 11 required test scenarios executed and passed, plus 15 additional rollback/format tests.
- Persistence failure scenarios tested with injected `FailingPersistenceService`.
- Malformed JSON handling verified (bad file preserved, no silent overwrite).
- Atomic save with temp file + explicitly handled atomic-unsupported fallback verified.
- Sample data loading tested (dev-only, empty inventory only).

**Remaining issues**

- The updated university project report is still absent from the workspace.
- Verification ran on JDK `21.0.11` compiling with `release 17`; an installed JDK 17 runtime is still unavailable.
- Frontend verification is a manually executed browser script, not a committed test suite; the repository currently automates backend tests only.
- DevController endpoints are not secured; intended for development use only.

**Test results**

- Actual final command: `mvn clean test` — **102 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- Breakdown: RestApiIntegrationTest 15, ExpiryAndStockMonitoringTest 16, InventoryServiceTest 21, ProductManagementTest 12, RestockRequestManagementTest 12, PersistenceTest 26 = **102**.

**Stop:** wait for the next approved development phase. [Superseded by current phase below.]

### Data Structures Review + Educational Demonstration + `DATA_STRUCTURES.md`

**Review outcome** — Reviewed entire project from university Data Structures instructor perspective; verified against actual implementation (no DB/JPA/Mongo/unrelated replacement; all four mandatory structures genuinely used; no placeholder/fake claims). Required coverage confirmed + gaps fixed honestly. No required data structure has been replaced.

**Required operation verification**

- **Insertion:** `addProduct`, `enqueueRestockRequest`, `createRestockRequest`, rebuild `offer`, restock `offer`. 
- **Deletion:** `deleteProduct`, `removeNextRestockRequest`, `poll`, `removeIf`, `productList.remove`, `productMap.remove`, expiry rebuild clearing stale refs; matching restocks cancelled on product delete.
- **Searching:** `findProductById` (HashMap key); `searchProductsByName` (linear); `productMap.containsKey`; pending `requestId` scan; expiry/stock filters; earliest expiry; Dashboard/live reads.
- **Updating:** `updateProduct`, `updateExpiryDate`, validated field replacement on shared object; `setInventorySettings`, `setLowStockThreshold`, `setExpiryWarningDays`; restock `product.quantity` increase; expiry rebuild iff expiry changed; quantity-only restock no rebuild; classifications read live settings.
- **Traversal:** `getProductList`, `getProductResponseList`, filters, `getProductsOrderedByExpiry`, `rebuildExpiryQueue`, `ensureConsistency`, `getRestockRequests`, persistence snapshot; Dashboard aggregation; FIFO order.
- **Priority-based processing:** `PriorityQueue<Product>` `EXPIRY_ORDER` earliest `expiryDate` + `productId`; `peek`; copied-queue repeated `poll`; `rebuildExpiryQueue` repeated `offer`; correctly NOT O(n); no reheapify reliance; original not drained.
- **FIFO processing:** `ArrayDeque`; `offer` tail; `peek` head; `poll` head; `processNextRestockRequest` strictly oldest; validation + integer overflow; no reordering; no newer bypass; `requestDate` not used; two changes (quantity + remove oldest) persisted together; failed persistence restores both + all shared refs + FIFO + expiry + settings.

**Correctness issues found in review + fixed** (documented accuracy, not extra scope)

- `createRestockRequest` previously called `enqueueRestockRequest` (which saved) then saved again; removed duplicate outer persistence.
- Replaced lenient `trySaveState()` logging-only with **snapshot-and-rollback**: `captureStateSnapshot()` O(n + r); `restoreStateSnapshot()` rebuilds `productMap`, `productList`, `expiryQueue`, `restockQueue`, `settings`; shared references; FIFO order; `rebuildExpiryQueue`; `ensureConsistency`; `PersistenceFailedException`; `GlobalExceptionHandler` maps HTTP 500 meaningful error; **not reported as successful**; called inside `synchronized`.
- Applied `persistOrRollback` to **all mutations**: adding, updating, expiry-change, deleting products, creating restock, processing restock, removing restock, settings replace/low-stock/expiry-warning; also `removeNextRestockRequest` (previously not persisted); validation-before-mutation retained. Failed persistence restores previously valid in-memory; disk replacement protected when possible; complete operation not misrepresented as O(1)/O(log n); `PersistenceService.saveState` failures not swallowed.
- **Atomic JSON reconstruction:** `reconstructFromState` validates everything first; rejects nulls; rejects duplicate `productId`; rejects invalid product fields; rejects non-positive restock quantity; rejects blank IDs; rejects duplicate pending `requestId`; rejects restocks referencing missing products; rejects invalid/missing settings; only then rebuilds; no partial in-memory loading; expiry queue rebuilt; FIFO order preserved.
- **Malformed JSON + blocked saving:** `persistenceBlocked`; malformed syntax, read errors, JSON `null`, invalid records on existing `inventory-state.json` → clear error; original file untouched; in-memory unchanged; no partial state; saving blocked; later mutations cannot replace; no silently starting empty + saving over data. **Only a missing file** starts empty + defaults. `persistenceBlocked` cleared on successful reload or missing-file path. `PersistenceConfig` logs startup failure; app can start in blocked-save mode with clear log; app startup itself is not required to crash. 
- **Property + file name correction:** configurable local data directory `inventory.data-directory` (default `data`); single `inventory-state.json`; replaced reserved `inventory.data-file=data/inventory.json`. 
- **Serialization correctness:** `WRITE_DATES_AS_TIMESTAMPS` disabled; `LocalDate`, `LocalDateTime` ISO-8601; `@JsonCreator` + `@JsonProperty`; `BigDecimal`; JavaTimeModule.
- **Atomic replacement handling refined:** catch `AtomicMoveNotSupportedException` explicitly for fallback; other atomic `IOException`s propagate without attempting destructive fallback; temp cleanup; backup + copy + best-effort restore in non-atomic fallback; no silently ignored write errors. No claim crash-proof/ACID.
- **Sample loader** snapshot/rollback + rebuild + `ensureConsistency` + synchronization; verified only-empty + never-overwrite + varied quantities/expiry + FIFO + persistence-failure safe restore. Dev-only unchanged.

**Educational Data Structures Demonstration** inside **About Project**

- Real, escaped, live rendering (no fabricated data; no placeholder rows; network errors shown; refresh):
  - **HashMap:** `productId` key → shared `Product` value; current entries; average O(1); find-by-ID interactive read-only `GET /api/products/{id}`; collision worst case; full-operation caveat.
  - **ArrayList:** insertion-order numbered rendering; append/insertion; traversal; name linear-search; O(n); O(n) removal + shifting; O(1) index; delete restock scan; shared references; update.
  - **PriorityQueue:** earliest-expiry + `productId`; root; `remainingDays`, status; `peek`; `offer`; `poll`; O(1)/O(log n); rebuilding repeated insertion O(n log n); sorted listing copied-queue O(n log n) + O(n); actual rebuild triggers; no ordering assumptions.
  - **ArrayDeque:** FIFO; head/tail; `requestId`, `productId`, `requestedQuantity`; `offer` amortized O(1); `peek` O(1); `poll` O(1); `create` + `process` actual service extras; FIFO order; no re-sorting.
  - **Overall space** O(n + r); one product per ID; shared references + r immutable restocks; temporary outputs/snapshots; persistence separate; settings O(1).
- **Frontend module** `about.js` renders `GET /api/products`, `GET /api/expiry`, `GET /api/restock`; read-only interactions only; no duplicated backend logic; no chart DB; responsive tables verified 320/390; Bootstrap 5 + vanilla JS retained.

**`DATA_STRUCTURES.md`** (new; project root)

- **Problem modeling**; entities; operations; inputs/outputs/constraints; validation; synchronization; classifications; persistence summary.
- **Selection + justification** per structure + what was deliberately avoided.
- **Operation algorithms + pseudocode** insertion, deletion, searching, updating, traversal, rebuild, ordered listing, FIFO processing, settings, rollback, consistency.
- **Time complexity tables:** core data-structure vs complete `InventoryService` vs full HTTP + dashboard + JSON persistence; honest notes that actual `addProduct` rebuilds PQ; `deleteProduct` adds list scan + **O(r)** restock scan + rebuild + persistence; processing `peek`/`poll` O(1) core vs full O(n + r + persistence); serialization O(n + r) record count + O(S) bytes; snapshot O(n + r); complete mutations are not O(1)/O(log n); rollback O(n log n + r); `getProductsOrderedByExpiry` O(n log n)/O(n); rebuilding repeated insertion O(n log n); `ArrayDeque` amortized vs O(1); HashMap average vs worst; bounded record size assumptions; disk/HTTP/rendering not hidden; not benchmarks; no contradictory claims.
- **Space analysis** retained O(n + r); 3n references not 3n products; restocks; settings; transient outputs; snapshots; JSON; temporary files.
- **Collection consistency** invariants + rollback + rebuild triggers + FIFO + shared identity + persistence + synchronization + malformed/missing.
- Explicit listed complexity requirements incl. HashMap O(1); core insertion O(log n) under average + amortized (actual `addProduct` O(n log n + r + persistence)); PriorityQueue peek O(1); rebuild O(n log n); sorted O(n log n)/O(n); ArrayDeque O(1); serialization O(n + r); snapshot O(n + r); storage O(n + r); delete O(r) scan; processing core O(1) + persistence; dashboard refresh costs.

**Files added / modified**

- `DATA_STRUCTURES.md` (new)
- `.gitignore` (new; runtime `data/`, `target/`)
- `src/main/resources/static/index.html` — About Project educational section + persistence note corrected
- `src/main/resources/static/js/about.js` — live read-only rendering + lookups + interactions
- `src/main/resources/static/css/styles.css` — `.ds-demo-*`
- `InventoryService.java`, `PersistenceService.java`, `PersistenceConfig`, `Product`, `RestockRequest`, `InventorySettings`, `InventoryState` — accuracy + rollback + atomic reconstruction + corrected serialization + persistence integration corrections
- `PersistenceFailedException.java` (new); `GlobalExceptionHandler` — failed persistence error mapping
- `PersistenceTest.java` — expanded (26→27 incl. rollback per mutation, malformed/invalid, atomic, format, sample); total baseline 76 + persistence
- `RestApiIntegrationTest.java` — temporary `@TempDir` + `inventory.data-directory`; tests don't touch real data
- `application.properties`, `README.md`, `PROJECT_PLAN.md`, persistence-phase corrections
- **No** replacement of mandatory structures; no DB; no extra dependencies; no features outside scope; DevController remains development-only

**Verification performed**

- `mvn clean test`: **Tests run: 104, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**. Breakdown RestApiIntegrationTest 15 + ExpiryAndStockMonitoringTest 16 + InventoryServiceTest 21 + PersistenceTest 28 + ProductManagementTest 12 + RestockRequestManagementTest 12 = **104**. Java 17 bytecode (major 61); installed JDK 21 verified with `release 17`; JDK 17 runtime unavailable.
- All **11 persistence scenarios** + rollback tests + DS scenarios re-run; temporary test directories; no test touches real inventory (`RestApiIntegrationTest` temp; `PersistenceTest` temp; full run leaves project `data/` uncreated); malformed + missing + failed-save verified.
- Browser verification (headless Chrome/Playwright against running app, real seeded records, nothing invented):
  - `verify-about-ds.js`: About DS demonstration populated; HashMap key rendering + hit/miss lookup; ArrayList insertion order + search; PriorityQueue earliest + root + peek; ArrayDeque FIFO head/tail; required explanations + O(1)/O(log n)/O(n log n)/O(n + r); mobile 320/390 no overflow; no console errors. → **PASSED**
  - `verify-phase2.js` (full regression) + `check-mobile.js`; **PASSED**
  - Screenshots local only; browser scripts in temp outside repo.
- JS syntax check on all 12 modules; responsive 320/390; existing functionality preserved; no commits made.

**Remaining issues**

- Crash-proof persistence, directory `fsync`, power-loss durability, database transactions, ACID not claimed.
- `persistenceBlocked` recovery requires repairing/removing `inventory-state.json`, restart, or successful `loadState()`; no automatic backup/repair.
- Non-atomic fallback restoration is best-effort, not atomic; atomic move not supported on all FS/platforms.
- DevController development-only, unsecured.
- Malformed/invalid existing state blocks mutations rather than starting destructive empty save.
- Verification JDK 21.0.11 `release 17`; JDK 17 runtime unavailable.
- Updated university project report absent.
- Frontend browser verification manually run, not committed automated suite; repository automates backend tests.
- Frontend toast `hideModal` issue + other earlier noted UI issues remain as documented in earlier phases.

**Test results**

- Actual final command: `mvn clean test` - **104 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- Browser: **DATA STRUCTURES DEMONSTRATION VERIFICATION PASSED**; **PHASE 2 FRONTEND VERIFICATION PASSED**; mobile checks passed; no test result claimed that wasn't executed.

**Stop:** wait for the next approved development phase. [Superseded by QA phase below.]

### Complete Quality Assurance Review + `TEST_REPORT.md` + Bug Fixes

**Scope** — Inspected every backend + frontend file (controllers, services, persistence, DTOs, exceptions, models, `InventoryState`, config, all 12 app JS modules, `index.html`, `styles.css`, `pom.xml`, vendored Bootstrap presence excluded, `README`, `PROJECT_PLAN`, `DATA_STRUCTURES`, `AGENTS`). No required functionality removed; no mandatory structure replaced; no new dependencies. QA output + full case matrix: **`TEST_REPORT.md`.**

**Required scenario checklist verification (executed)**

- **Products:** add valid; duplicate `productId`; missing fields; negative quantity; negative price; search existing; nonexistent; partial name; update details; expiry change + PQ ordering; delete + map/list/PQ/restock consistency; empty inventory; XSS injection safety.
- **Expiry:** `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`; **yesterday**; **today**; **tomorrow**; **exactly at `expiryWarningDays`**; **one day beyond**; `expiryWarningDays=0`; categories **mutually exclusive**; counts; `remainingDays`; boundaries `-1,0,1,warning,warning+1`; `1`,`0`,`+1`,threshold checks; **PQ**: update to become earliest; update earliest to later; delete earliest; update other to become earliest; sorted listing does **not** modify original; rebuilding; equal-expiry `productId`; correct rebuild triggers + no rebuilds.
- **Stock:** `OUT_OF_STOCK`, `LOW_STOCK`, `IN_STOCK`; quantities `0`, `1`, **exactly `lowStockThreshold`**, `threshold+1`; `lowStockThreshold=0`; `LOW_STOCK` + `OUT_OF_STOCK` no overlap; counts.
- **Restock FIFO:** create; invalid + duplicate + unknown + non-positive + fractional + string; process FIFO; no newer bypass; empty queue; pending order after restart; processing quantity + remove together; **failed restock** does not increase quantity while leaving same request pending; **no duplicate stock increase**; no order/product changes; FIFO retained.
- **Settings:** `lowStockThreshold`, `expiryWarningDays`; non-negative ints; full replacement; validation atomic; `0`; invalid `null`, missing, negative, fractional, numeric-string; saved + restored + failed-save restoation; classifications respond; persistence.
- **Dashboard:** real counts; expiry mutually exclusive sum `n`; stock mutually exclusive sum `n`; match actual inventory; `totalProducts`, `pendingRestockRequests`; inventory value `Σ quantity×unitPrice`; low-stock + out-of-stock separate; empty; after mutations.
- **Persistence:** restart; malformed JSON; invalid records; duplicate; missing file; failed save; `persistOrRollback`; disk + in-memory restoration when possible; atomic temp + replace; atomic-unsupported explicitly handled; nothing silently ignored; no overclaim.
- **Malformed API:** malformed JSON syntax; empty body; wrong type; wrong field type; numeric-string; numeric `String`; `BigDecimal`; fractional; non-numeric; `Integer.MIN_VALUE`; `1`,`1.5`,`"1"`,`"many"`,`null`, missing; invalid `LocalDate`; invalid calendar; invalid `LocalDateTime`; id mismatch; unknown `productId`; unknown endpoint; wrong method; wrong content type; correct 400/404/405/409/415/500 + `PersistenceFailedException`; no server crash; no partial change.
- **Frontend:** every section; every button scan; modal cancel/close; product CRUD; validation; search; inventory; expiry; low-stock; restock; settings; About; DS Demo; responsive **320, 375, 390, 768, 1024, 1280, 1440, 1920**; mobile inner no-overflow; XSS; console + page errors + 5xx; no broken buttons; no placeholder; no fake data; no hardcoded stats; no dead code; API synchronization; network errors + recovery; duplicate submission.
- **Frontend verification outputs actually run:** `verify-phase2`, `verify-qa-review`, `check-mobile`, `verify-about-ds`, all on JDK 17 packaged app + JDK 21. Fresh-seeded restarts for order-sensitive tests; chained ordering failures in temp scripts noted not app failures.

**Bugs found + fixed** (no requirement removed)

- `JsonIntegerConfiguration`: `CoercionAction.Fail` for `String`, `Integer`, `BigDecimal` unwanted scalar coercion; reject numeric-string `BigDecimal`; reject numeric scalar `String`. 
- `GlobalExceptionHandler` catch-all shadowing corrected: `NoResourceFoundException`→404; `HttpRequestMethodNotSupportedException`→405; `HttpMediaTypeNotSupportedException`→415. 
- **Dead code removed** `resetFormValidation`, `api.getExpiredProducts`, `api.getNearExpiryProducts`. Backend expired/near-expiry endpoints + service methods intact + tested. 
- Scans verify no unused new placeholders; no app `console`; no `eval`; no `document.write`; no unsafe unescaped rendering; no disabled tests; no `TODO`; no fake.

**QA tests added** (all run; none skipped/failed at final run)

- `QualityAssuranceReviewTest` **33** (scenario + boundary + PQ + DS-consistency + Dashboard checklist; independent verification, not just restating same formula).
- `MalformedApiRequestTest` **16**.
- Browser `verify-qa-review.js` (XSS + buttons + console + 5xx + responsive).
- Final repository total **155** (was 104 baseline; +51 QA incl. +33 +16 +2 strict-persistence checks).

**Compatibility + toolchain verification actually executed**

- **Java 17:** provisioned **Eclipse Temurin JDK `17.0.21.1+2`** in temp; per-command `JAVA_HOME` + `PATH`; `mvn -version` Java `17.0.21.1`. `mvn clean test` **155/0**; `mvn package` **BUILD SUCCESS**; `javap` **major version 61**; packaged jar run on JDK 17; prints `using Java 17.0.21.1`; API + persistence restart + browser + responsive checks passed on JDK 17. **Not system-installed; not committed.** 
- **JDK 21.0.11 `release 17`:** `mvn clean test`, `mvn package`, all browser checks passed. 
- **Spring Boot `3.5.0`** stable; requires/supports Java 17+; cached `spring-boot-starter-parent` `java.version=17`, `maven.compiler.release=${java.version}`; project `java.version=17`, `maven.compiler.release=17`. 
- **Package:** `mvn clean test`, `mvn package`; `target/smart-inventory-expiry-management-system-0.1.0.jar`; `.jar.original`. 
- **Runtime:** packaged jar `GET /`, `/api`, persistence dir `-Dinventory.data-directory`; verified restart + restore. 

**Files added / modified**

- `TEST_REPORT.md` (new; per-case ID, description, expected, actual, status; NOT EXECUTED items; no invented results; no screenshots)
- `QualityAssuranceReviewTest.java`, `MalformedApiRequestTest.java`
- `JsonIntegerConfiguration.java`, `GlobalExceptionHandler.java`
- `api.js`, `ui.js`
- `PROJECT_PLAN.md`
- browser verification scripts in temp only
- No required source removed; no backend structures rewritten; no database; no extra dependencies

**Remaining issues**

- No **human** manual browser testing; no physical device; no real screen reader; no screenshot inspection by model; only automated headless Chrome + viewport; separately listed unexecuted tests in `TEST_REPORT.md`. 
- No power-loss / crash-mid-write; no `fsync`; no concurrent external file editing; no load testing; no production security on `DevController`. 
- Persistence remains **single-writer synchronized + atomic-replace-where-supported**, **not** ACID / crash-proof / DB-transaction. 
- Malformed existing `inventory-state.json` blocks saving + preserves original; repair/remove + restart or successful `loadState()`; no automatic recovery backup. 
- No testing on non-Windows FS `AtomicMoveNotSupportedException` in real integration; code path + fallback implemented + unit-tested via injection where feasible; `AtomicMoveNotSupportedException` branch not forced on this FS. 
- **No claim `mvn package` checks JDK17 in CI**; verified locally on temp JDK17. 
- Updated university project report absent. 
- No commits made.

**Test results**

- `mvn clean test` on JDK 17.0.21.1 + JDK 21.0.11 `release 17`: **155 passed, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. 
- `mvn package`: **BUILD SUCCESS**. 
- Browser: **QA BROWSER REVIEW PASSED**; **PHASE 2 PASSED**; **DATA STRUCTURES PASSED**; **MOBILE PASSED**. 
- `mvn clean test` + `mvn package` on JDK 17 final: **155/0**. 
- Full detailed evidence + scenario matrix + unexecuted tests: **`TEST_REPORT.md`.**

**Stop:** wait for the next approved development phase.

---

## Phase 12 — Final audit, verification, documentation and submission preparation (2026-12-12)

**Scope:** combined final phase. No feature was added; no previously working behaviour was rewritten. The phase audited the finished project against `AGENTS.md`, re-ran the automated verification, completed the missing deliverables (`API_DOCUMENTATION.md`, real screenshots, `.gitignore` hardening) and prepared the material required for submission.

### 1. Audit performed

- Re-read `AGENTS.md`, `PROJECT_PLAN.md`, `README.md`, `TEST_REPORT.md`, `DATA_STRUCTURES.md`, `pom.xml`, `application.properties`, controllers, `InventoryService`, `PersistenceService` and the static frontend.
- Confirmed the mandatory stack: Java 17 (`java.version=17`, `maven.compiler.release=17`), Spring Boot `3.5.0`, Maven `3.9.16`, HTML5/CSS3/Bootstrap `5.3.3`/vanilla JS (vendored, no CDN), REST + JSON, single-file local JSON persistence. Only two project dependencies (`spring-boot-starter-web`, `spring-boot-starter-test`).
- Confirmed the mandatory data structures are still genuinely used with their intended operations: `HashMap<String, Product> productMap`, `ArrayList<Product> productList`, `PriorityQueue<Product> expiryQueue` (`EXPIRY_ORDER`, rebuilt on real expiry changes), `Queue<RestockRequest> restockQueue` backed by `ArrayDeque` (FIFO, immutable copies).
- Re-checked the expiry rules (`EXPIRED` / `EXPIRES_TODAY` / `NEAR_EXPIRY` / `SAFE`, inclusive warning window, `remainingDays` from `ChronoUnit.DAYS.between`), the stock rules (`OUT_OF_STOCK` / `LOW_STOCK` / `IN_STOCK`, `quantity == 0` separated) and the dashboard sums (`n` expiry buckets, `n` stock buckets) — all computed in the backend and consistent with the UI.
- Re-checked every endpoint mapping in the controllers against `API_DOCUMENTATION.md` (`/api/dashboard`, `/api/products` + `/{id}` + `/search` + POST/PUT/DELETE, `/api/expiry` + `/earliest` + `/expired` + `/near-expiry`, `/api/stock/low` + `/out-of-stock`, `/api/restock` + `/next` + `/process`, `/api/settings`, development-only `/api/dev/*`).
- No false or placeholder functionality found; no SQL/JPA/Hibernate/ORM, no React/Angular/Vue/TypeScript, no microservices.

### 2. Deliverables completed in this phase

| File | Action |
| --- | --- |
| `README.md` | Rewritten: project information (HITMS, BS CS, 3rd semester, section CS-B, Data Structures, instructor, both members + roll numbers), problem statement, objectives, features, exact versions, architecture, data structures + justification, three-layer complexity, space, persistence, install/run/test commands, local URL, API reference, folder structure, screenshots, limitations, future work. |
| `API_DOCUMENTATION.md` | **New.** Every implemented endpoint with method/path, request and response bodies, validation rules, HTTP status codes, error shape, expiry/stock rule tables, FIFO + persistence contract, development-only endpoints, real request examples. |
| `screenshots/01-dashboard.png` … `05-restock-fifo.png` | **New genuine captures** taken from the running app in headless Chrome against a temporary demonstration data directory. |
| `screenshots/README.md` | **New.** What each capture proves + the 5-item manual recapture checklist + rules (never fabricate an image). |
| `.gitignore` | Extended: Maven output (`target/`, `build/`, `out/`, `*.class`, `*.jar`), runtime persistence (`data/`, `inventory-state.json` + `.tmp` + `.bak`), IDE config (`.idea/`, `*.iml`, `.vscode/`, Eclipse/STS files), logs and temp files, OS noise, credentials/secrets, test reports and `node_modules`. |
| `TEST_REPORT.md` | Added the "Final acceptance run on the delivered code" section with the actually executed commands and observed outputs. |
| `PROJECT_PLAN.md` | This phase record + rubric self-evaluation. |

### 3. Verification results (actually executed)

- `mvn -B clean test` on Eclipse Temurin **JDK 17.0.21.1+2**: `Tests run: 155, Failures: 0, Errors: 0, Skipped: 0` — **BUILD SUCCESS**.
- `mvn -B clean package` on the same JDK: **BUILD SUCCESS**; tests re-run 155/0; fat jar rebuilt.
- `javap -verbose` on `SmartInventoryApplication`: **major version 61**.
- Packaged jar run on JDK 17 with a temp data directory: `GET /` → `200`; `POST /api/products` → `201` with backend statuses; negative quantity → `400`; unknown product → `404`; unknown route → `404` (not `500`); dashboard counts summed to the product total; `inventory-state.json` written.
- Restart of the same jar on the same data directory: `Loaded state ... 1 products, 0 restock requests`; API returned the same record with unchanged statuses and `remainingDays`; settings restored to `10` / `30`.
- Screenshot capture run: 5 genuine PNGs, all inspected; dashboard sums, expiry ordering and FIFO result match the code.
- Server stopped; no project-level `data/` directory left behind; nothing committed or pushed.

### 4. Rubric self-evaluation (5 criteria × 2 marks)

**This is an internal self-assessment against the criteria typically used for a Complex Computing Problem, not an official grade.** The official university rubric is not present in the workspace, so the criteria below are the ones used throughout this project.

| # | Criterion | Score | Evidence | Deduction reason |
| --- | --- | --- | --- | --- |
| 1 | Problem identification and requirement analysis | **1.6 / 2** | Real-world problem statement, objectives, scope and feature list in `README.md`; requirement-by-requirement execution record in `PROJECT_PLAN.md`; every requirement mapped to code and at least one test. | The updated university project report is still absent, so requirements were verified against `AGENTS.md`/the plan rather than the lecturer's current document; no formal requirement-ID traceability matrix; no stakeholder validation. |
| 2 | Data structure selection and justification | **1.9 / 2** | All four mandatory structures genuinely used with the intended operations; `EXPIRY_ORDER` with immutable `productId` tie-break; rebuild policy documented and tested; FIFO `ArrayDeque` with immutable requests; `DATA_STRUCTURES.md` pseudocode, three-layer complexity and `O(n + r)` space. | No empirical benchmarks backing the asymptotic claims; hash-collision worst case is analysed but not instrumented. |
| 3 | Implementation correctness and functionality | **1.8 / 2** | Full CRUD, expiry/stock monitoring, FIFO restock processing, settings, dashboard, backend-owned classification, defensive copies, `synchronized` consistency, snapshot-and-rollback persistence, blocked-on-corrupt-state protection, 200/201/400/404/405/409/415/500 mapping verified. | `DevController` is unsecured and development-only; single-process locking only; persistence is atomic-replace-where-supported, not crash-proof; no authentication (out of scope but a real functional limit). |
| 4 | Testing and verification | **1.7 / 2** | 155 automated tests across 8 classes (incl. 33 scenario + 16 malformed-request tests), real JDK 17 build/run verification, headless browser checks at 320–1920 px, XSS payloads, persistence restart, honest executed/not-executed reporting in `TEST_REPORT.md`. | No human manual testing, no physical-device or screen-reader test, no CI pipeline, no load/performance testing, no non-Windows atomic-move fallback integration test, no concurrent external-writer test. |
| 5 | Documentation, presentation and submission readiness | **1.8 / 2** | `README.md`, `API_DOCUMENTATION.md`, `DATA_STRUCTURES.md`, `TEST_REPORT.md`, `PROJECT_PLAN.md`, `.gitignore`, 5 inspected screenshots + checklist, consistent and professional UI. | University report still to be written from these sources; no demo video; repository has no commit history/remote yet, so the submission package depends on the group's own GitHub step. |

**Self-assessed total: 8.8 / 10 (not an official grade).**

### 5. Remaining issues

- Updated university project report absent → final report must be written from `README.md`, `DATA_STRUCTURES.md`, `TEST_REPORT.md`, `API_DOCUMENTATION.md` and the screenshots.
- No human manual test pass, no physical-device/screen-reader check, no demo video.
- Persistence is not crash-proof/`fsync`-durable, holds no ACID guarantees, and is single-process only.
- A malformed existing `inventory-state.json` blocks saving until repaired/removed and the app restarted.
- `DevController` remains unsecured and development-only.
- No commits and no remote push were made; repository creation and publishing must be authorised by the group.

### 6. Next step

Submission: create the repository, commit the project (build output and `data/` excluded by `.gitignore`), attach the report and screenshots, and prepare the live demo (`mvn spring-boot:run` → `http://localhost:8080`).
