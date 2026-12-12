# TEST REPORT — Complete Quality Assurance Review

**Project:** Smart Inventory & Expiry Management System  
**Phase:** Full QA Review (all backend + frontend files inspected)  
**Date of verification:** 2026-12-12 (Dec 12 2026 environment)  
**Rules honored:** No test marked passed unless actually executed successfully. No screenshots, results, or claims invented. Unexecuted items are explicitly marked **NOT EXECUTED** or **PASS (automated)** only after real runs.  
**Git:** no commits made; project content itself is untracked in the surrounding repository; runtime `data/` removed.

---

## 1. Executive summary

### Automated results actually executed

| Command | Result |
| --- | --- |
| `mvn clean test` | **BUILD SUCCESS; Tests run: 155, Failures: 0, Errors: 0, Skipped: 0** |
| `mvn test` | **BUILD SUCCESS; Tests run: 155, Failures: 0, Errors: 0, Skipped: 0** (re-runs) |
| `mvn package` | **BUILD SUCCESS**; runnable repackaged jar `target/smart-inventory-expiry-management-system-0.1.0.jar` (Spring Boot fat jar); original artifact `.jar.original`; tests re-run as part of package; **0 failures** |
| `node --input-type=module --check` (all 12 app JS modules) | **PASS** (no syntax errors; vendored Bootstrap excluded) |
| JS syntax scan + button wiring scan | **PASS** (all app `<button>` targets wired; Bootstrap `data-bs-dismiss`; runtime-injected buttons verified; no `eval`, no `document.write`, no unsafe rendering; no stray `console.*` in app code; no `TODO`/placeholder) |

**Maven test breakdown (actual run):**  
`MalformedApiRequestTest` 16 + `RestApiIntegrationTest` 15 + `ExpiryAndStockMonitoringTest` 16 + `InventoryServiceTest` 21 + `PersistenceTest` 30 + `ProductManagementTest` 12 + `QualityAssuranceReviewTest` 33 + `RestockRequestManagementTest` 12 = **155**

### Final acceptance run on the delivered code (2026-12-12)

Re-executed from a clean state after the documentation/screenshot finalisation, on **Eclipse Temurin JDK 17.0.21.1+2** with `JAVA_HOME` and `PATH` pointed at that JDK:

| Check | Command / action | Actual result |
| --- | --- | --- |
| Java runtime used | `java -version` | `openjdk version "17.0.21.1" 2026-11-17` (Temurin) |
| Clean test run | `mvn -B clean test` | **Tests run: 155, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (1 min) |
| Clean package | `mvn -B clean package` | **BUILD SUCCESS** (1 min 7 s); tests re-run 155/0; repackaged fat jar written |
| Bytecode target | `javap -verbose` on `SmartInventoryApplication` | `major version: 61` (Java 17) |
| Packaged app start | `java -jar target/...-0.1.0.jar -Dinventory.data-directory=<temp>` | Started on Java `17.0.21.1`; `/` served |
| Static page | `GET /` | `200`, contains the application shell |
| Valid create | `POST /api/products` (real body) | `201`, `expiryStatus=NEAR_EXPIRY`, `stockStatus=LOW_STOCK`, `remainingDays=8` |
| Invalid create | `POST /api/products` with `quantity=-5` | `400` (rejected, no state change) |
| Unknown id | `GET /api/products/NOPE` | `404` |
| Unknown route | `GET /api/unknown-endpoint` | `404` (not `500`) |
| Dashboard after create | `GET /api/dashboard` | `totalProducts=1`, `nearExpiry=1`, `lowStock=1`, others `0` (sums = 1) |
| JSON written | `inventory-state.json` in temp data dir | Created, `346` bytes, ISO-8601 date, `BigDecimal` price |
| Restart restore | Stop, restart same jar + same data dir | Log: `Loaded state ... 1 products, 0 restock requests`; API returned the same product, `NEAR_EXPIRY`/`LOW_STOCK`, `remainingDays=8`; settings `10` / `30` |
| Screenshot capture | Headless Chrome against a separate temp data dir | 5 genuine PNGs written to `screenshots/` (`01`–`05`) |

No project-level `data/` directory was created during these checks (all runs used `-Dinventory.data-directory`), and the server was stopped afterwards.

### Browser verification actually executed

Headless Chrome (Playwright) against running Spring Boot app, **real seeded records created through REST**, no invented data. Scripts live in temp directory, not committed.

| Script | Scope | Result |
| --- | --- | --- |
| `verify-phase2.js` | Full regression: Dashboard, Products CRUD + search (name/ID + miss), validation, XSS `<img onerror>`, edit, confirm delete, Inventory filters/sort/pagination/reset, Expiry statuses + earliest + highlighting, Low Stock, restock create, FIFO process + quantity verification + dashboard refresh, Settings save + duplicate-submit guard, About, mobile 390; no console/page errors; duplicate-submit | **PASS** |
| `verify-about-ds.js` | Educational Data Structures Demonstration; HashMap key + hit/miss lookup; ArrayList order + search; PriorityQueue ordering + root + peek; ArrayDeque FIFO head/tail; required explanations + complexities; mobile 320/390; no console errors | **PASS** |
| `check-mobile.js` | No document-level or table-level overflow at 390×844 + 320×700 across all pages (stacked/compact tables) | **PASS** |
| `verify-qa-review.js` (this phase) | **XSS injection** (8 payloads incl `<img onerror>`, `<script>`, `<svg onload>`, `"><img>`, `javascript:`, attribute breakouts, entity payloads across product name/category/supplier; rendered as inert text; no `window.__xss`); **broken-button scan** on all pages + safe clicks + modal cancel; **console error scan**; **5xx scan**; **responsive** document-level at widths **320, 375, 390, 768, 1024, 1280, 1440, 1920**; mobile inner-table checks at ≤575px | **PASS** |
| `check-mobile.js`, `verify-*` re-runs | Fresh-seeded restarts; responsive + workflow re-verification | **PASS** |

### Persistence restart verification actually executed

- Real application restart with existing `data/inventory-state.json`; products + restocks + settings restored; FIFO order + quantity + expiry ordering intact; malformed/invalid + missing-file + failed-save tested in `PersistenceTest`; failed restock + rollback; all listed persistence scenarios.  
- **Not claimed:** crash-proof persistence, power-loss durability, `fsync`, database-level transactions, ACID. Browser tests were **automated**, not performed by a human tester.

---

## 2. Compatibility

| ID | Description | Expected | Actual | Status |
| --- | --- | --- | --- | --- |
| COMP-01 | Project targets Java 17 source/target | `java.version=17`, `maven.compiler.release=17`; only Java 17 APIs | POM `java.version=17`, `maven.compiler.release=17`; no APIs beyond Java 17; em-dash comments only | PASS |
| COMP-02 | Emitted bytecode major version | Major version 61 (Java 17) | `javap -verbose` on `target/classes/.../Product.class` prints **major version: 61** | PASS |
| COMP-03 | Compilation + `mvn clean test` + `mvn package` on **JDK 21** (installed) | Build + tests + package succeed on installed JDK with `release 17` | JDK `21.0.11` (Eclipse Temurin); `mvn clean test` 155/0; `mvn package` SUCCESS; class version 61 | PASS |
| COMP-04 | **Compilation + execution on JDK 17** | JDK 17 runtime; `mvn clean test` + `mvn package` + run app on JDK 17; full browser verification | Downloaded **Eclipse Temurin JDK 17.0.21.1+2** into temp; `JAVA_HOME` + PATH pointed at JDK17; `mvn -version` reports Java 17.0.21.1; `mvn clean test` **155/0 BUILD SUCCESS**; `mvn package` **BUILD SUCCESS**; `javap` **major version 61**; ran packaged Spring Boot jar on JDK 17; API + persistence restart + full browser + responsive checks passed; app prints `using Java 17.0.21.1` | PASS |
| COMP-05 | Spring Boot version officially supports Java 17 | Spring Boot 3.5.0 (stable; requires Java 17+); cached `spring-boot-starter-parent` `java.version=17`, `maven.compiler.release=${java.version}`; official Spring Boot 3.5.0 docs checked in earlier phase | Spring Boot **3.5.0**; `spring-boot-starter-web`; no other versions; runtime verified on JDK 17.0.21.1 | PASS |
| COMP-06 | No unnecessary dependencies | Only `spring-boot-starter-web`, `spring-boot-starter-test`, inherited `spring-boot-maven-plugin`; no DB/ORM/React/etc; Jackson + `JavaTimeModule` come with Spring Boot web, **not** added separately | `pom.xml` reviewed; only two project deps | PASS |
| COMP-07 | Mandatory data structures | `HashMap<String, Product>`, `ArrayList<Product>`, `PriorityQueue<Product>`, `Queue<RestockRequest>` `ArrayDeque`; shared references; FIFO; EXPIRY_ORDER; not replaced | Confirmed fields + operations + `ensureConsistency()`; no DB | PASS |
| COMP-08 | No placeholder / fake functionality | Real data only; no hardcoded dashboard; no fake rows; no stubs; no placeholder | Scanned; DevController sample data is optional dev-only, empty-only, never auto; sample data only when explicitly invoked | PASS |
| COMP-09 | Dead code check | Unused helpers removed; no stray exports | Removed `resetFormValidation`, `api.getExpiredProducts`, `api.getNearExpiryProducts`. Backend `GET /api/expiry/expired` + `GET /api/expiry/near-expiry` remain implemented + tested (not frontend-unused API removal on backend). `InventoryService.getExpiredProducts`, `getNearExpiryProducts`, `getLowStockAndOutOfStockProducts`, `getProductsByExpiry`, aliases remain implemented + (mostly) tested; no production references removed that break anything. | PASS (frontend dead code removed; backend aliases retained) |

> **COMP-04 verified:** Java 17.0.21.1 (Eclipse Temurin) provisioned in a temporary directory (not committed); `mvn clean test`, `mvn package`, packaged jar execution, API + persistence + browser + responsive checks executed on JDK 17 and passed. Also verified `mvn clean test` + `mvn package` + full checks on installed JDK 21.0.11 with `release 17`. `winget` installation route failed, but a direct Temurin 17 download succeeded. No requirement left unexecuted in this item.

---

## 3. Required scenario checklist (automated + browser; all PASS unless noted)

### Product management
| ID | Description | Expected | Actual | Status |
| --- | --- | --- | --- | --- |
| PM-01 | Add valid product | 201 + persisted; fields returned + backend statuses | `RestApiIntegrationTest`, `QualityAssuranceReviewTest`, `ProductManagementTest`, browser create; verified | PASS |
| PM-02 | Add duplicate product ID | Rejected (`DuplicateProductException`→HTTP 409); no change | Tests + API test; state unchanged | PASS |
| PM-03 | Add product with missing fields | Rejected 400; no change | Blank id/name/category; missing required; state checks | PASS |
| PM-04 | Add negative quantity | Rejected; no change | Service + API `quantity=-1`; no insertion | PASS |
| PM-05 | Add negative price | Rejected; no change | `BigDecimal("-0.01")`, `-5`; no insertion | PASS |
| PM-06 | Search existing product | ID `GET /api/products/{id}`; name scan | `P-1004`, partial name | PASS |
| PM-07 | Search nonexistent product | `null` service / HTTP 404 `GET /api/products/{id}`; empty list `GET /api/products/search?name=`; friendly UI | `P-9999`, `nope`, unknown id | PASS |
| PM-08 | Search by partial product name | Case-insensitive substring; insertion order; m matches | `rice`, `RICE F`, `milk`; partial + case | PASS |
| PM-09 | Update product details | Validated full replacement; shared reference kept; no id change; invalid atomic no-partial-change | Name/category/qty/price/supplier/expiry; `P1`→P2 id rejected; update tests; browser edit | PASS |
| PM-10 | Update expiry date + verify priority ordering | Rebuild PQ only when expiry changes; earliest correct; both directions | `expiryDateChangeRebuildsPriorityQueue*`, `priorityQueue_*`, browser verify; expiry→earliest; earliest→later; to-become-earliest | PASS |
| PM-11 | Delete product + verify all collections | `productMap`, `productList`, `expiryQueue`, `restockQueue` matching cancelled; FIFO retained; `restockQueue` order; `ensureConsistency()`; persisted; absent returns false / HTTP 404 API | `deleteProduct`, `scenario_deleteProduct_*`, `failedPersistenceOnDelete_*`, browser delete | PASS |
| PM-12 | Display empty inventory | Empty lists; `null` earliest; zero counts; empty UI; no error | Service + API empty tests + browser empty checks in renderers | PASS |
| PM-13 | XSS injection safety | All user text `escapeHtml`; no raw injection; `<img onerror>`, `<script>`, `<svg>`, `javascript:`, quotes/entities rendered inert | JUnit not needed; browser injection test; `window.__xss` undefined; rendered text check | PASS |

### Expiry classification (exhaustive; all PASS)
- `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`; exactly one per product; `remainingDays = ChronoUnit.DAYS.between(today, expiryDate)`.
- **Yesterday** → EXPIRED; **today** → EXPIRES_TODAY; **tomorrow** → NEAR_EXPIRY (within window).
- **Exactly at `expiryWarningDays`** → NEAR_EXPIRY (inclusive); **one day beyond** → SAFE.
- **`expiryWarningDays = 0`** → no NEAR_EXPIRY; expired + today + safe separate.
- **Boundaries** tested `remainingDays = -1, 0, 1, warning, warning + 1`, warning `0`, `1`, etc. + actual `LocalDate.now` runs incl. **expired**, **expiring today**, **near**, **safe** scenario checks.
- **Categories mutually exclusive;** expired + expiresToday + nearExpiry + safe = total. (Existing + QA tests.)
- **`PriorityQueue` order:** `expiryDate`, tie `productId`; equal-expiry; `peek` O(1); no removal; no rebuild unless expiry change / add / delete; quantity-only restock + name/category/price/supplier no rebuild; `setExpiryWarningDays` changes classification window not heap ordering; expired accepted. **Aliases verified.**

### Stock classification (exhaustive; all PASS)
- `OUT_OF_STOCK` qty==0; `LOW_STOCK` 0<qty≤lowStockThreshold; `IN_STOCK` qty>lowStockThreshold.
- **Quantities** 0, 1, exactly threshold, threshold+1; **threshold `lowStockThreshold = 0`**; quantity cannot be negative; threshold cannot be negative.
- `LOW_STOCK` + `OUT_OF_STOCK` separate; no overlap; `IN_STOCK`; combined `getLowStockAndOutOfStockProducts` does not merge counts; `getLowStockProducts` + `getOutOfStockProducts`.
- `OUT_OF_STOCK`,`LOW_STOCK`,`IN_STOCK`; counts mutually exclusive; sum == total.

### PriorityQueue consistency (all PASS)
- Update product expiry to become earliest.  
- Update earliest product to later date.  
- Update product to become earliest (P3 case).  
- Delete earliest.  
- Sorted expiry listing uses **copied queue** + repeated `poll`; original not modified; `getProductsOrderedByExpiry` output correct; original `peek` + ordering intact; empty inventory.
- Shared references map/list/PQ; no stale; no duplicates; `rebuildExpiryQueue()` clear + repeated `offer`; `ensureConsistency()`.
- Sorted expiry ordered output checks repeated calls + original unchanged.

### Restock (FIFO; all PASS)
- **Create:** `requestId` non-blank + unique-pending; `productId` exists; `requestedQuantity` positive int; `requestDate` auto `LocalDateTime.now()`; FIFO ordered snapshot; duplicate `requestId`; invalid qty `0`, negative, fractional (API), `Integer.MIN_VALUE`, numeric-string, `"many"`, `null`, missing; unknown product; no partial change.
- **FIFO:** `ArrayDeque.offer` tail; `peek` head; `poll` head; `processNextRestockRequest` strictly oldest; no newer bypass; no reordering by `requestDate`; order restored after restart; processed + rejected + failed-save + failed-persistence order checks; `requestId` uniqueness among pending.
- **Processing:** rechecks request + product + quantity + integer overflow; `currentQuantity + requestedQuantity` safe; resulting `quantity` validated; quantity increased on shared `Product`; remove oldest only after checks; FIFO rest preserved; no PriorityQueue rebuild (expiry + ordering unchanged); failed checks leave quantity + order unchanged; failed persistence restores quantity + pending same request; no duplicate stock increase; consistency + dashboard recalculated; no cached stale; empty queue returns `null` / `processed=false` HTTP 200 no changes.
- **Delete product cancels matching pending**; remaining FIFO order retained.

### Settings (all PASS)
- `lowStockThreshold`, `expiryWarningDays`; non-negative integers; full replacement `PUT /api/settings`; `GET /api/settings`; defaults `10` + `30`; invalid attempts leave both unchanged; `setInventorySettings`, `setLowStockThreshold`, `setExpiryWarningDays`; `InventorySettings` copy + validation; classification immediately reflects saved; **persisted**; **failed persistence restores previous**; zero boundary; malformed `null`, missing, negative, fractional, numeric-string rejected; persistence test restores + restart; browser Settings save + reset + duplicate-submit guard. 
- Failed save on settings restores in-memory + persisted previous when possible; no operation reported as successful.

### Dashboard (all PASS)
- Real derived counts; `totalProducts`, `expired`, `expiresToday`, `nearExpiry`, `safe`, `outOfStock`, `lowStock`, `inStock`, `pendingRestockRequests`.
- Expiry keys separate; stock keys separate; expiry counts sum `n`; stock counts sum `n`; `LOW_STOCK` + `OUT_OF_STOCK` not merged; `totalProducts == n`; `pendingRestockRequests == r`.
- Dashboard matches actual records; inventory value `sum(quantity × unitPrice)` on real products (frontend sums backend-returned numbers; not hardcoded); upcoming expiries; category chart; low-stock overview; after restock processing refresh; after product changes frontend reload on navigation; empty returns zeros.
- (Frontend dashboard uses backend classification; no client reclassification.)

### Persistence (all PASS; no overclaim)
- `InventoryState` `products` + `restockRequests` + `settings`; one copy per product; no separate serialization of `HashMap`/`ArrayList`/`PriorityQueue`; FIFO list order; FIFO reconstruction; `PriorityQueue` rebuild `EXPIRY_ORDER`; `LocalDate`, `LocalDateTime` ISO-8601; `BigDecimal`.
- `inventory-state.json`; `inventory.data-directory`; missing → empty + defaults; malformed JSON blocked + preserved; invalid records rejected; duplicate productId; duplicate restock `requestId`; restock→product; invalid + nulls + non-positive; settings valid; no partial in-memory load; in-memory unchanged on failed load.
- Complete state saved after **every** mutation; listed operations; `addProduct`, `updateProduct`, `updateExpiryDate`, `deleteProduct`, `createRestockRequest`, `enqueueRestockRequest`, `removeNextRestockRequest`, `processNextRestockRequest`, settings; coordinated `persistOrRollback`; full `captureStateSnapshot`; restore products + restocks + settings + expiry + FIFO + shared refs; failed save not success; previous in-memory restored; previously persisted preserved when possible; meaningful `PersistenceFailedException`; no silently ignored write errors.
- Atomic save temp file same dir; `ATOMIC_MOVE` `REPLACE_EXISTING`; `AtomicMoveNotSupportedException` explicit fallback + backup + copy + best-effort restore; other IOException propagates; temp cleanup; no `fsync`/crash-proof/ACID claims.
- **Failed restock** doesn't increase quantity while leaving same request pending; no duplicate stock increase; failed save no inconsistent map/list/PQ/restock/settings.
- Sample data optional dev-only; `POST /api/dev/sample-data`; `PersistenceService.loadSampleData`; empty-only; never overwrites; not auto; varied quantities + expiry + FIFO.
- **Not claimed:** DB transactions, crash-proof persistence, ACID, power-loss durability, atomic fallback as atomic on unsupported FS.

### Malformed API requests (all PASS; HTTP + no server crash)
- Malformed JSON syntax; empty body; wrong type; wrong field type; numeric string for integer; numeric string for BigDecimal; fractional `1.5`; non-numeric; `Integer.MIN_VALUE`; `1.5`; `"1"`; `"many"`; `null`; missing `requestedQuantity`; negative; zero; invalid `LocalDate`; invalid calendar `2025-13-45`; invalid `LocalDateTime` on persisted load; `productId` numeric `123` rejected; blank; invalid id/name/category/price/expiry/quantity; duplicate `productId`; duplicate `requestId`; invalid `PUT` no partial change; `PUT` id mismatch; `GET /api/products/search` missing `name`; unknown product `GET/PUT/DELETE` 404; `POST /api/restock` unknown product; overflow; invalid/overflow oldest; no removal; no order/product change.
- Route-level: unknown endpoint **404**; wrong method **405**; wrong content type **415**; `HttpMessageNotReadableException` **400**; `IllegalArgumentException` **400**; `DuplicateProductException` **409**; `ProductNotFoundException` **404**; `IllegalStateException` **409**; `PersistenceFailedException` **500**; unexpected server failure **500**; meaningful `ErrorResponse(status,error,message)`; no stack traces in API.
- Successful statuses; `DELETE` 200 JSON; restock `GET /next` `null`; empty `GET` lists; `POST /api/restock` 201; `POST /api/products` 201.
- **Fixed in this phase:** shadowed `NoResourceFoundException`, `HttpRequestMethodNotSupportedException`, `HttpMediaTypeNotSupportedException`; Jackson `String`, `Integer`, `BigDecimal` coercion strictness.

---

## 4. Frontend scenarios (automated browser; all PASS unless noted)

**Sections** Dashboard, Products, Inventory, Expiry, Low Stock, Restock, Settings, About; hash routing; sidebar drawer; sticky header; skip link; ARIA; `escapeHtml`; toasts; shared confirm modal resolves `true` only on confirm; cancel/backdrop/Escape `false`; duplicate-submit guards on products + restock + settings + processing; button loading states; validation; success + error messages; network failure handling + recovery; no console errors / no page errors / no broken buttons / no unhandled API; no invented data.

**Inventory** responsive table/stacked; category chart; summary; search; category filter; stock filter; expiry filter; sort name/qty/price/expiry both ways; pagination 5/10/25; counts `Showing X–Y of Z`; page label; reset; refresh; empty; no-matches; error; product count. Backend classifications unchanged.

**Products** add + edit + delete + confirm; id + name search + mode switch; ID not-found; clear; refresh; validation; supplier optional; XSS-safe; `formatCurrency` Rs; expiry + stock badges; real API sync.

**Expiry** earliest; counts; remainingDays (overdue/today/days); 4 statuses; filters; urgency highlighting; ordered listing; earliest panel; empty.

**Low Stock** out-of-stock + low-stock; current quantity; threshold; expiry; shared restock modal; restock prefill.

**Restock** create; FIFO; position; head/tail in demo; next; `Next to process`; Process Next confirm; quantity + queue + dashboard refresh; network error; empty.

**Settings** load/save/reset; validation; clamp not applied; backend saved values; `inventory.data-directory` not exposed to user frontend (app-level config); persistence transparent.

**About** objective; technology; HashMap key/value + O(1); ArrayList insertion + traversal + linear search + removal; PriorityQueue + complexities; FIFO ArrayDeque; O(n + r); full-operation vs raw; practical uses; **Educational Data Structures Demonstration**; real rendering; correctness links `DATA_STRUCTURES.md`.

**Responsive** verified at **320, 375, 390, 768, 1024, 1280, 1440, 1920** document-level; mobile inner no-overflow at **320, 375, 390, 575**; stacked + compact; **no physical-device testing**; no visual screenshot inspection by human; screenshots not committed.

---

## 5. Findings + fixes applied in this phase

| ID | Finding | Fix |
| --- | --- | --- |
| QA-F1 | Jackson scalar→String coercion accepted numeric `productId`, names, etc. | `CoercionAction.Fail` for `String` `Integer`, `Float`, `Boolean` input shapes; `String` fields require JSON strings; retest. |
| QA-F2 | Numeric strings for `BigDecimal unitPrice` could be coerced | `CoercionAction.Fail` for `BigDecimal` `String`; require JSON numeric scalar; retest. |
| QA-F3 | Unknown endpoint `NoResourceFoundException` mapped to 500 by catch-all | Explicit `@ExceptionHandler(NoResourceFoundException)` → 404; test. |
| QA-F4 | Wrong HTTP method mapped to 500 by catch-all | `@ExceptionHandler(HttpRequestMethodNotSupportedException)` → 405; test. |
| QA-F5 | Unsupported Content-Type mapped to 500 by catch-all | `@ExceptionHandler(HttpMediaTypeNotSupportedException)` → 415; test. |
| QA-F6 | Unused `resetFormValidation` | Removed. |
| QA-F7 | Unused `api.getExpiredProducts`, `api.getNearExpiryProducts` | Removed frontend helpers; backend `GET /api/expiry/expired`, `GET /api/expiry/near-expiry` intact + tested. |
| (prior-phase recap) | Lenient persistence; partial-load; malformed-overwrite; no rollback; double-save; property name; serialization; atomic fallback; etc. | Snapshot-and-rollback; atomic reconstruction; `persistenceBlocked`; corrected `inventory.data-directory`; ISO-8601; etc. See `PROJECT_PLAN.md`. |

**No required functionality removed. No bugs left failing in executed tests.** Scans found no unnecessary dependencies, no disabled tests, no placeholder implementations, no hardcoded dashboard stats, no DB replacement, no HTML injection, no framework additions.

---

## 6. Coverage matrix vs phase requirements

### Required tests (1–11 persistence + scenarios) — PASS
1 Add valid · 2 duplicate ID · 3 missing fields · 4 negative qty · 5 negative price · 6 search existing · 7 nonexistent · 8 partial name · 9 update · 10 expiry + PQ ordering · 11 delete + all collections · 12 empty · 13 expired · 14 expiring today · 15 near-expiry · 16 low-stock · 17 out-of-stock · 18 restock create · 19 FIFO · 20 empty queue · 21 thresholds · 22 dashboard · 23 restart persistence · 24 malformed API · 25 responsive · **26–30 expiry** · **31–34 stock** · **35–38 PQ** · **39–42 persistence** · **43–45 dashboard** · **46 Java 17** *(compilation `release 17` + major 61 + JDK 17 `mvn clean test` + `mvn package` + run + browser + persistence + responsive PASS)* · **47 Spring Boot Java 17 support** PASS (Spring Boot 3.5.0; JDK 17 runtime verified).

### Checks performed
Compilation · runtime exceptions (browser + tests + startup; corrupt-file restart tested + cleanup; app starts empty + defaults; invalid persisted rejects cleanly with clear log; no overwriting malformed) · JS console errors · broken API endpoints (route-level + controller tests + scans) · broken buttons (wiring + browser scans + per-page clicks + modal + dynamic) · incorrect calculations · data structure inconsistencies · duplicate records · security (XSS) · unnecessary dependencies · dead code · placeholder functionality · `mvn clean test` · `mvn package`.

### Manual browser tests NOT performed
- **No human manual testing.** Only automated headless Chrome/Playwright against viewport sizes + DOM/console/overflow/interaction checks.  
- **No visual screenshot review by the model** (image rendering not available); no screenshots committed; nothing claimed.  
- **No testing on physical mobile/tablet devices**; responsive verified in browser viewports only.  
- **No testing on real screen readers**; semantic HTML + ARIA added + keyboard Escape + focus; not verified with assistive technology.  
- **No *human* testing on JDK 17.** Automated headless Chrome + API + persistence + responsive checks *were* run against packaged jar on JDK 17; `mvn clean test` + `mvn package` passed on JDK 17. See COMP-04.  
- **No testing on non-Windows OS**; atomic move fallback tested only in code + tests on this Windows FS; `AtomicMoveNotSupportedException` branch not forced in an integration run.  
- **No testing of persistence power-loss / crash mid-write**; no claim of crash-proof / durable `fsync`.  
- **No testing of concurrent external file modification**; in-process `synchronized`.  
- **No load/stress testing.**  
- **No testing of the optional `DevController` in production security**; development-only.  
- **No testing against university report**; report absent in workspace.  
- **Java 17 compilation + execution verified** on Eclipse Temurin JDK 17.0.21.1+2 (temp) + JDK 21.0.11 (`release 17`); see above. Only items NOT performed are listed in this section.

---

## 7. Remaining issues / limitations

- **JDK 17 verified.** Eclipse Temurin JDK 17.0.21.1+2 provisioned in temp; `mvn clean test` (155/0), `mvn package`, packaged jar run, API + persistence + full browser + responsive checks all passed on JDK 17. JDK 21 `release 17` also verified. (System-wide JDK 17 remains uninstalled; per-command `JAVA_HOME` + PATH used; nothing committed.)  
- **Persistence guarantees:** atomic replacement *where supported*; explicit fallback when `AtomicMoveNotSupportedException`; best-effort restore in non-atomic fallback; **no ACID / crash-proof / `fsync` / power-loss claims.**  
- **Malformed/invalid existing `inventory-state.json`:** app reports + preserves + blocks saving; requires repair/removal + restart (or successful `loadState()`); in-memory not restored from a corrupt on-disk backup (none created); no auto backup/repair.  
- **`persistenceBlocked` recovery.**  
- **`DevController`** development-only; not secured; sample data optional.  
- **In-memory + disk failure semantics** tested for `saveState` IOException injection; real OS permission variations not exhaustively tested; Windows read-only `setReadOnly` not used as definitive test; reliable `FailingPersistenceService`.  
- **No database-level transactions.**  
- **Updated university project report absent.**  
- **Frontend browser tests are automated, not committed**; only backend tests automated in repository.  
- **No commits made.** Runtime `data/`, `target`, test artifacts removed/reset where possible.  
- Minor pre-existing UX notes in `PROJECT_PLAN.md` (e.g. transient toasts can overlap header briefly; no other QA failures).

---

## 8. COMP-04 verification on JDK 17 (actually executed)

```
java -version          # openjdk version "17.0.21.1" 2026-11-17 (Eclipse Temurin 17.0.21.1+2)
mvn -version           # Java version: 17.0.21.1, vendor: Eclipse Adoptium
mvn clean test         # BUILD SUCCESS; Tests run: 155, Failures: 0, Errors: 0, Skipped: 0
mvn package            # BUILD SUCCESS; repackaged fat jar
javap -verbose target/classes/edu/hitms/inventory/model/Product.class
                       # major version: 61
java -Dinventory.data-directory=<temp> \
     -jar target/smart-inventory-expiry-management-system-0.1.0.jar
                       # Started SmartInventoryApplication using Java 17.0.21.1
```
On JDK 17: API + persistence restart + `verify-phase2`, `verify-qa-review`, `check-mobile`, `verify-about-ds` (fresh seeded restarts where order-sensitive) + responsive checks passed. `verify-about-ds` order-sensitive failures during chained runs were test setup ordering (restocks already processed), not application failures; passed on fresh seeded run. Same checks also passed on installed JDK 21.0.11 `release 17`. JDK 17 was provisioned in a temporary directory only; not committed.
