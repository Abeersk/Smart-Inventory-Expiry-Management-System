# Smart Inventory & Expiry Management System

A responsive web-based inventory and expiry management system built in Java + Spring Boot to demonstrate practical data-structure use. **All shown statistics, statuses, ordering and counts are computed from real records served by the REST API; nothing is hardcoded or faked.**

---

## Project information

- **Project title:** Smart Inventory & Expiry Management System
- **Institution:** Hyderabad Institute for Technology and Management Sciences (HITMS)
- **Program:** BS Computer Science
- **Semester:** 3rd
- **Section:** CS-B
- **Subject:** Data Structures
- **Instructor:** Miss Rashida Sohail
- **Group member 1:** Muhammad Abeer — `25bscs109`
- **Group member 2:** Ahmed Haneen — `25bscs154`
- **Project type:** Complex Computing Problem

---

## Real-world problem statement

Retail, pharmacy, hospitality and cafeteria inventory teams must know which stock is running low or out, which products expire first, which items have already expired, and which restock requests are waiting. Manual tracking causes waste (expired stock sold), stockouts, duplicate restock orders, and no visibility. This system tracks quantities, expiry dates, suppliers, prices, stock + expiry status, earliest expiry, low-stock + out-of-stock, FIFO restock requests, configurable thresholds, a live dashboard, and durable local JSON persistence — demonstrating `HashMap`, `ArrayList`, `PriorityQueue`, and `ArrayDeque`-backed FIFO rather than a database.

## Project objectives

- Add / update / search / delete products with full validation.
- Keep `productMap`, `productList`, `expiryQueue`, `restockQueue`, `settings`, and persisted JSON mutually consistent.
- Classify expiry (`EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`) and stock (`OUT_OF_STOCK`, `LOW_STOCK`, `IN_STOCK`) exactly, mutually exclusively.
- Show earliest-expiry first; correctly rebuild / not rebuild the `PriorityQueue`.
- FIFO restock requests; processing checks + applies + removes + persists together; failed save restores previously valid state.
- Responsive HTML5 + CSS3 + Bootstrap 5 + vanilla JS frontend; no framework.
- REST + JSON; single-file local JSON persistence with snapshot-and-rollback; atomic replacement where supported.
- Save complete application state after every successful mutation; restore on restart.
- Teach data-structure complexity honestly (core vs complete app vs persistence).

## Main features

- **Dashboard:** `totalProducts`, `expired`, `expiresToday`, `nearExpiry`, `safe`, `outOfStock`, `lowStock`, `inStock`, `pendingRestockRequests`; inventory value `Σ quantity×unitPrice`; upcoming expiry; category chart; low-stock overview. Sums: expiry `n`; stock `n`.
- **Product Management:** create; read; update; delete; search by name (case-insensitive partial) + exact ID; duplicate-ID rejection; validation; supplier optional; expiry + stock badges; confirm-delete; XSS-safe rendering; success/error; responsive; duplicate-submit guard; refresh after mutation.
- **Inventory:** traversal; summary; search; category + stock + expiry filters; sort name/quantity/price/expiry; pagination; product count; empty; reset; refresh.
- **Expiry Monitor:** `remainingDays`; earliest expiring; ordered expiry; filters; `EXPIRES_TODAY`, expired, near, safe; expired / today / near / safe; urgent highlighting. `remainingDays = ChronoUnit.DAYS.between(today, expiryDate)`. `expiryWarningDays` (default 30; non-negative int; `0` supported).
- **Low Stock:** out-of-stock + low-stock; current quantity; threshold (`lowStockThreshold`, default 10; `0` supported); create restock.
- **Restock Requests:** `requestId`, `productId`, `requestedQuantity`, `requestDate`; unique pending `requestId`; `productId` exists; positive integer quantity; FIFO; next; `offer`; `peek`; `poll`; process oldest with integer-overflow checks; quantity + remove + persist + rollback; refresh; empty.
- **Settings:** `lowStockThreshold`, `expiryWarningDays`; full replacement; validation; save; reset; persisted; classifications respond.
- **About Project** + **Educational Data Structures Demonstration**: live HashMap key→value + lookup; ArrayList order + search + complexities; PriorityQueue ordering + `peek` + rebuild + sorted listing + ordering; ArrayDeque FIFO; `O(n + r)`; practical uses; `DATA_STRUCTURES.md`.
- **Persistence:** `inventory-state.json`; `InventoryState` `products` + `restockRequests` + `settings`; one copy per product; ordered FIFO; LocalDate + LocalDateTime ISO-8601; missing / malformed / invalid / duplicate; `persistenceBlocked`; temp + atomic `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)`; explicit `AtomicMoveNotSupportedException` fallback + best-effort restore; nothing silently ignored; `PersistenceFailedException`. Optional development sample data (empty only; never overwrites; dev-only).
- **Professional responsive** Bootstrap 5 + icons (vendored); off-canvas sidebar; stacked tables; accessible; `escapeHtml`; no injection.

---

## Technology stack (exact selected versions)

| Component | Selected version | Notes |
| --- | --- | --- |
| Language | **Java 17** | `java.version=17`, `maven.compiler.release=17`; class-file major 61; no newer APIs. |
| Framework | **Spring Boot 3.5.0** | Stable; requires/supports Java 17+; parent + plugin inherited. |
| Web | `spring-boot-starter-web` | REST + embedded Tomcat; Jackson JSON; `JavaTimeModule`. |
| Build | **Maven 3.9.16** | Spring Boot requires Maven 3.6.3+. (Maven Wrapper not present.) |
| Frontend | **HTML5, CSS3, Bootstrap 5.3.3, Bootstrap Icons 1.11.3, vanilla JavaScript (ES modules)** | Vendored local; no CDN; no React/Angular/Vue/TS; no chart dependency. |
| Persistence | **Single-file local JSON** `inventory-state.json` | Jackson; `inventory.data-directory=data`. |
| Tests | **JUnit 5 + Spring Boot Test (`spring-boot-starter-test`)** | No separate test framework. Browser checks run externally; not committed. |
| Project version | `0.1.0` | Artifact `smart-inventory-expiry-management-system`. |

**Only two project dependencies:** `spring-boot-starter-web`, `spring-boot-starter-test`. No database (SQL/MongoDB/JPA/Hibernate), ORM, MQ, microservice, enterprise pattern, extra runtime/frontend dependency.

**Verification environment:** Eclipse Temurin JDK **17.0.21.1+2** (JDK 17 verified `mvn clean test`, `mvn package`, run, persistence + browser + responsive) *and* JDK **21.0.11** `release 17`. Both provisioned locally; system JDK 17 not required after `JAVA_HOME` is set. Latest results: **155 passed / 0 failed / 0 errors; BUILD SUCCESS; `mvn package`.**

---

## System architecture

```
Browser (hash-routed SPA; Bootstrap + vanilla JS; escaped rendering; Fetch API client)
   │  HTTP + JSON  →  http://localhost:8080/api
   ▼
Spring Boot REST controllers   (thin; no business logic; DTO conversion; error mapping)
   │
   ▼
InventoryService (synchronized; validation; mutation; rebuild; consistency; persistOrRollback; snapshot/rollback)
   ├─ HashMap<String, Product>      productMap        productId → shared Product; average O(1)
   ├─ ArrayList<Product>            productList       insertion order; traversal; name search
   ├─ PriorityQueue<Product>        expiryQueue       EXPIRY_ORDER earliest expiry + productId; shared refs
   ├─ Queue<RestockRequest>         restockQueue      ArrayDeque FIFO; immutable copies; ordered snapshot
   └─ InventorySettings             settings          lowStockThreshold + expiryWarningDays
   │
   ▼
PersistenceService
   └─ inventory-state.json  (complete snapshot; temp + atomic replace; rollback; blocked-corrupt protection)
```
One `synchronized` lock serializes reads/changes in-process; mutation + persistence + rollback happen under the same boundary. All reads return defensive copies. Simple modular layering suitable for third-semester students; no microservices / CQRS / DB.

---

## Mandatory data structures + justification

- **`HashMap<String, Product> productMap`.** O(1) average key lookup; insert/remove; duplicate `productId` checks; restock `productId` checks; key immutable `productId`; value shared `Product`. Worst-case collision O(n); no claim O(1) total.
- **`ArrayList<Product> productList`.** Ordered insertion; display; traversal; filters; linear `searchProductsByName`; rebuild; snapshot. Append amortized O(1); indexed O(1); scan/search O(n); remove O(n); no external mutable exposure.
- **`PriorityQueue<Product> expiryQueue`.** `EXPIRY_ORDER` = `expiryDate`, then `productId`; `peek` O(1); `offer` O(log n); `poll` O(log n); **rebuild `rebuildExpiryQueue`: clear + repeated `offer`, O(n log n); not O(n)**; rebuild when add; expiry changes; delete; not for name/category/supplier/price/quantity/restock; **copy + repeated `poll` sorted listing O(n log n), O(n) extra; original untouched.** Rebuild after expiry mutation because Java does not reheapify in-place key changes. Shared `Product` references.
- **`Queue<RestockRequest> restockQueue` `ArrayDeque`.** FIFO; `offer` tail amortized O(1); `peek` O(1); `poll` head O(1); FIFO order; `requestDate` not sorting; `productId` checks; `requestId` uniqueness pending; `removeIf` on product delete O(r) preserving rest order; `removeNextRestockRequest`; processed oldest. Immutable requests. No other restock store.

---

## Time complexity

Notation **n** products; **r** pending restocks; **m** matches; **S** serialized size; **D** disk I/O; **P** persistence. All are asymptotic, **not benchmarks.** Core structure costs ≠ complete `InventoryService` ≠ full HTTP + Dashboard + JSON. Full mutation cannot be O(1)/O(log n) when full-state `O(n + r)` snapshot + serialization + file output + atomic replace + possible `O(n log n + r)` rollback are required. Details + pseudocode: **`DATA_STRUCTURES.md`.**

| Operation | Core | Complete actual operation incl. `persistOrRollback`, snapshot, JSON, file, checks, validation, output |
| --- | --- | --- |
| HashMap find by `productId` | average O(1) | + output; no P read; not full app cost |
| `searchProductsByName` | O(n + total name chars + m); output O(m) | + output; no P read |
| `getProductList` | O(n); output O(n) | + output; no P read |
| ArrayList append | amortized O(1) | actual `addProduct` rebuilds PQ O(n log n + r); + P; + snapshot O(n + r); + serialization O(n + r + S); + D; rollback O(n log n + r); complete O(n log n + r + persistence) |
| `updateProduct`, no expiry change | O(n + r) | + P; snapshot + serialization O(n + r + S); D; rollback; total in-memory O(n + r) |
| `updateProduct`, expiry changed | O(n log n + r) rebuild + checks | + P; snapshot + serialization + D; rollback; complete not O(log n) |
| `deleteProduct` | list scan + remove O(n); rebuild O(n log n); **O(r) restock removal scan**; checks O(n + r); raw map remove O(1); complete in-memory O(n log n + r); also **O(r)**, not only O(n log n); **O(r)** scan called out | + P; snapshot + serialization + D; rollback; complete O(n log n + r + persistence); **O(r)** included |
| `createRestockRequest` / `enqueueRestockRequest` | raw `offer` amortized O(1); pending `requestId` scan O(r); checks O(n + r); complete in-memory O(n + r); raw insertion ≠ total O(1) | + P; snapshot + serialization + D; rollback; complete O(n + r + persistence); amortized raw `offer` + full P |
| `peekRestockRequest` / `getRestockRequests` | O(1) peek + copy; ordered snapshot O(r); output O(r) | read + output + HTTP; `getRestockRequests` O(r); no P |
| `removeNextRestockRequest`, present | raw `poll` O(1); checks O(n + r) in actual implementation | + P; snapshot + serialization + D; rollback |
| `processNextRestockRequest`, present | `peek` + `poll` O(1); product find average O(1); rechecks; arithmetic + overflow O(1); checks O(n + r); no rebuild; complete in-memory O(n + r); **not** raw O(1); **both** changes | + P; snapshot + serialization + D; rollback; complete O(n + r + persistence); optional **dashboard refresh** adds separate reads; not claim complete O(1)/O(log n); average core constant + full P; failed checks unchanged; failed P restores both + all |
| `processNextRestockRequest`, empty | O(1); no P | no changes |
| `setInventorySettings` / `setLowStockThreshold` / `setExpiryWarningDays` | validation O(1); assign O(1); **actual snapshot O(n + r); checks only persistence-phase**; complete in-memory in this implementation O(n + r); not O(1) | + P; snapshot + serialization + D; rollback; not complete O(1); classifications read fresh |
| `getProductsOrderedByExpiry` | **O(n log n)**; O(n) temp + output; original untouched | + output; no P read; + Dashboard/HTTP render if measured |
| `getEarliestExpiringProduct` | O(1); output O(1) | read + output + HTTP; no P; no removal |
| `getDashboard` | O(n); O(1) | + output; no P; **Dashboard refresh** = `GET /api/dashboard` O(n) + products O(n) + expiry O(n log n) + low O(n) + out O(n); JSON O(S); render O(n); concurrent; not backend-hidden in `processNextRestockRequest` |
| `rebuildExpiryQueue` | O(n log n); O(1) extra; heap O(n) | + persistence only if caller mutation; + checks |
| `ensureConsistency` | O(n + r); O(n + r); verifies; no mutation | called after mutation + checks + rollback + load + tested |
| `captureStateSnapshot` / `buildStateSnapshot` | O(n + r); O(n + r) snapshot | snapshot-based rollback prep + full P; released after |
| `restoreStateSnapshot` | O(n log n + r); rebuild + checks; O(n + r) restored | rollback inside synchronized |
| **Serialization + save** | **O(n + r)** record count; **O(S)** bytes; bounded records; temp + atomic + D + backup | every mutation; **not** incremental; complete not O(1)/O(log n); `persistenceBlocked`; atomic/fallback |
| **Load** | read + parse + validate + rebuild O(S + n + r + n log n); retained O(n + r); no partial; malformed + invalid + duplicate rejected; missing → empty + defaults | startup |

---

## Space complexity

**Retained core storage: `O(n + r).`** n shared `Product` objects; `productMap`, `productList`, `expiryQueue` hold n references each = **3n references, not 3n products**; r immutable `RestockRequest`s; `O(1)` `InventorySettings`. Temporary outputs O(n)/O(r)/O(m); copied-queue + sorted output O(n); `ensureConsistency` maps O(n + r); snapshot + rollback O(n + r); JSON output + temp file + backup O(S); PQ heap + list + map + deque O(n + r); serialization doesn't permanently duplicate; persistence file on disk separate. Product fields' bounded-size assumption for `O(n + r)`; byte output `O(S)`. No hidden cached stats.

---

## JSON persistence + data consistency

- Single `inventory-state.json`; `inventory.data-directory`. `InventoryState{products, restockRequests, settings}`. Products stored once; FIFO order; settings.
- Save complete state; temp + atomic; rollback; nothing silently ignored; `LocalDate`, `LocalDateTime`; strict Jackson; `BigDecimal`; integers.
- **Validation-before-mutation** + `ensureConsistency()` checks `productMap.size == productList.size == expiryQueue.size`, no nulls/duplicates/blank, key + `productId`, **identical shared references**, no stale/extra, restock non-null, `requestId` unique, `productId` references product, positive qty, `requestDate`, FIFO; FIFO ordering; rebuild triggers; `restockQueue` matching cleanup on delete.
- **Snapshot-and-rollback** on `saveState` failure for every mutation; restores products + restocks + expiry + FIFO + settings + shared refs; disk preserved when possible; `PersistenceFailedException`; HTTP 500; no success; `PersistenceService.saveState` rethrows; no silently swallowed.
- **Malformed/invalid existing file** → original preserved; nothing partial; saving blocked; in-memory unchanged; clear error; **repair/remove + restart** or successful `loadState()`; missing file → empty + defaults; not silently overwritten. Only a **missing** file starts empty + defaults.
- **Failure tests** `PersistenceTest` temp dirs; real inventory not touched.
- Limitations: atomic replace *where supported*; explicit `AtomicMoveNotSupportedException` fallback + best-effort restore; not `fsync`; no crash-proof; no ACID; single-process `synchronized`; no external file locking; no automatic backup; no ACID / crash-proof persistence; no claim DB transactions.
- **Consistency with persistence on `processNextRestockRequest`**: quantity increase + oldest `poll` + FIFO + expiry + shared refs + settings persisted together in one complete JSON replace; failed save restores quantity + pending request + everything; failed restock does not increase quantity while leaving same request pending; no duplicate stock increase.

---

## Installation

**Requirements**
- **JDK 17** (Eclipse Temurin 17.0.21.1+2 verified; JDK 21.0.11 `release 17` verified in this workspace). 
- **Maven 3.6.3+** (verified 3.9.16). Maven Wrapper not included.
- Google Chrome / another browser.
- No database server.

**Get + run** (no remote URL invented; clone your local copy or unzip; `CD` project root `CCP_Project`)
```powershell
# Windows PowerShell; on macOS/Linux use bash + `mvn`
cd CCP_Project
mvn -version          # expect Java version 17.x
mvn clean test
mvn package           # or run directly with spring-boot:run
```
**Run development server**
```powershell
mvn spring-boot:run
```
or **run packaged jar**
```powershell
java -jar target/smart-inventory-expiry-management-system-0.1.0.jar
```
**Local application URL:** **http://localhost:8080** (`GET /` serves frontend; API under `/api`). Hash routes `#/dashboard`, `#/products`, `#/inventory`, `#/expiry`, `#/low-stock`, `#/restock`, `#/settings`, `#/about`.

**Configuration** (`application.properties` or `-Dproperty=value` / environment override)
- `server.port=8080`
- `inventory.data-directory=data` → `data/inventory-state.json`
- `inventory.sample-data` does **not** exist as a property; sample data is only loaded through the development-only `POST /api/dev/sample-data` endpoint and only when the inventory is empty (`PersistenceService.loadSampleData`).
- `spring.application.name`, `spring.jackson.deserialization.accept-float-as-int=false`

---

## API documentation

Full implemented endpoints, request/response shapes, validation, HTTP statuses, `ErrorResponse`, `LocalDate`/`LocalDateTime`, FIFO + expiry + stock + persistence notes: **[API_DOCUMENTATION.md](API_DOCUMENTATION.md).** Frontend uses these same-origin endpoints; no business classification in JS.

---

## Folder structure (actual)

```text
CCP_Project/
├── AGENTS.md
├── PROJECT_PLAN.md
├── README.md
├── DATA_STRUCTURES.md
├── TEST_REPORT.md
├── API_DOCUMENTATION.md
├── pom.xml
├── .gitignore
├── screenshots/                  # genuine captures (01–05) + capture checklist in screenshots/README.md
├── data/                         # runtime inventory-state.json (gitignored; created on first mutation)
├── src/main/java/edu/hitms/inventory/
│   ├── SmartInventoryApplication.java
│   ├── config/                   # PersistenceConfig, JsonIntegerConfiguration
│   ├── controller/               # Product, Expiry, Stock, Restock, Dashboard, Settings, Dev
│   ├── dto/                      # request/response JSON shapes
│   ├── exception/                # ProductNotFound, DuplicateProduct, PersistenceFailed, GlobalExceptionHandler
│   ├── model/                    # Product, RestockRequest, InventorySettings, InventoryState
│   └── service/                  # InventoryService, PersistenceService
├── src/main/resources/
│   ├── application.properties
│   └── static/
│       ├── index.html            # SPA shell + About + Educational DS Demo
│       ├── css/styles.css
│       ├── js/                   # api, ui, app, dashboard, products, inventory, expiry, low-stock, restock, restock-modal, settings, about
│       └── vendor/               # Bootstrap 5.3.3 + Bootstrap Icons + fonts (local)
└── src/test/java/edu/hitms/inventory/
    ├── RestApiIntegrationTest.java
    ├── MalformedApiRequestTest.java
    └── service/
        ├── InventoryServiceTest, ProductManagementTest, ExpiryAndStockMonitoringTest,
        ├── RestockRequestManagementTest, PersistenceTest, QualityAssuranceReviewTest
```
(Folders such as `repository` are intentionally absent; no placeholders.)

---

## Screenshots

Genuine captures of the running application (headless Chrome against a temporary demonstration data directory; no image is mocked or edited). Details and the manual recapture checklist: **[screenshots/README.md](screenshots/README.md)**.

| Dashboard | Product form validation |
| --- | --- |
| ![Dashboard](screenshots/01-dashboard.png) | ![Product form validation](screenshots/02-product-form-validation.png) |

| Inventory search | Expiry monitor |
| --- | --- |
| ![Inventory search](screenshots/03-inventory-search.png) | ![Expiry monitor](screenshots/04-expiry-monitor.png) |

**Restock FIFO processing** — the oldest request was processed and removed, so the next arrival became the head:

![Restock FIFO](screenshots/05-restock-fifo.png)

---

## Testing

```powershell
mvn test            # full JUnit suite
mvn clean test
mvn clean package   # test + verified repackaged Spring Boot jar
```
**Current actual run:** `mvn clean test` **155 passed / 0 failed / 0 errors / 0 skipped; BUILD SUCCESS**; `mvn clean package` **BUILD SUCCESS**; runnable jar. On JDK 17.0.21.1 + JDK 21.0.11 `release 17`. All 12 app JS modules syntax-checked.

Coverage summary + per-case table + what wasn't run: **[TEST_REPORT.md](TEST_REPORT.md).** Includes product/restock/stock/expiry/PQ/persistence/dashboard/settings/malformed/responsive/XSS checks. Temporary test directories. No invented results.

**Browser checks** (headless Chrome/Playwright in temp; not committed; verified at final state): `verify-phase2`, `verify-qa-review`, `check-mobile`, `verify-about-ds`; XSS; console; 5xx; responsive 320–1920; persistence restart. Remaining human checks: screenshots, physical device, real screen reader, instructor walkthrough.

---

## Known limitations

- Single-node; in-process `synchronized`; not multi-user / not clustered; no authentication/authorization requested; no roles; no audit log; no email/SMS; no barcode; no real printer.
- Persistence not crash-proof; no `fsync`; no external file locking; no directory backup; no `ACID`; no claim power-loss safety; atomic replacement varies by FS/platform; non-atomic fallback restoration best-effort; no concurrent external edits.
- Malformed/invalid existing `inventory-state.json` blocks mutations until repaired/removed + restart; no automatic backup/repair.
- `DevController` `/api/dev/*` **development-only; unsecured**; remove/protect for production.
- Screenshots in `screenshots/` were captured from the running app; recapture them if the UI changes, and never commit a mock or edited image. No remote repository URL is invented and nothing has been pushed.
- No verification against university's updated report (absent); no JDK17 check in CI; no clean-clone test; no physical-device / screen-reader test.
- `GET /api/restock/next`, `GET /api/expiry/earliest`, `GET /api/expiry`, `GET /api/stock/*`, `GET /api/dashboard`, `PUT`, `DELETE`, `POST`, `GET /api/products/*`, settings all implemented; no `204`; no `ACID` claims.
- **No SQL database, MongoDB, JPA, Hibernate, React, Angular, Vue, TypeScript, microservices, extra enterprise patterns.**

## Future improvements (not implemented; out of scope)

Authentication; multi-user locking; backups + disaster recovery; `fsync`; non-atomic-fallback hardening; streaming serialization; incremental persistence; search index; audit logs; barcode scanner; email alerts; automated screenshots in CI; CI pipeline + clean-clone + JDK17; production `DevController` removal; concurrency stress; larger dataset performance testing. No claim these exist.

---

## Project plan + docs

- **[PROJECT_PLAN.md](PROJECT_PLAN.md)** phases, checklist, verification, conflicts, remaining.
- **[DATA_STRUCTURES.md](DATA_STRUCTURES.md)** modeling; justification; algorithms; pseudocode; complexity; space; consistency; persistence.
- **[TEST_REPORT.md](TEST_REPORT.md)** test IDs + results; not-executed.
- **[API_DOCUMENTATION.md](API_DOCUMENTATION.md)** REST reference.
- **[screenshots/](screenshots/)** checklist + genuine captures; no fake screenshots.
- **[AGENTS.md](AGENTS.md)** permanent project instructions (preserved).
