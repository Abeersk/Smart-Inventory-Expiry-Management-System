# DATA STRUCTURES ANALYSIS

## Smart Inventory & Expiry Management System

**Project type:** Complex Computing Problem · **Level:** Third-semester BS Computer Science  
**Core implementation:** `edu.hitms.inventory.service.InventoryService` (Java 17)  
**Mandatory structures:** `HashMap`, `ArrayList`, `PriorityQueue`, `ArrayDeque`  
**Persistence:** one JSON snapshot per mutation; in-memory structures remain the source of truth  

> Every complexity statement below was checked against the actual implemented
> algorithms, not copied from textbook tables. "n" = number of products,
> "r" = number of pending restock requests. Bounded record sizes are assumed
> for O(n + r); byte-for-byte JSON output size is counted separately where
> relevant. No SQL database, MongoDB, JPA, Hibernate, or unrelated
> implementation is used; no required structure has been replaced.

---

## 1. Problem modeling

### Entities

- **Product** (mutable internally; callers receive defensive copies; productId immutable per instance)
  - `productId: String` — required, non-blank, **unique key**; not changeable on update
  - `productName: String` — required, non-blank
  - `category: String` — required, non-blank
  - `quantity: int` — non-negative integer stock on hand
  - `unitPrice: BigDecimal` — non-negative price per unit
  - `supplierName: String` — optional
  - `expiryDate: LocalDate` — required; **expired products are accepted**, not rejected
- **RestockRequest** (immutable)
  - `requestId: String` — required, non-blank, **unique among pending requests**
  - `productId: String` — required; must reference a product currently in `productMap`
  - `requestedQuantity: int` — strictly positive integer
  - `requestDate: LocalDateTime` — recorded automatically; **not used for FIFO order**
- **InventorySettings**
  - `lowStockThreshold: int` — non-negative; default `10`
  - `expiryWarningDays: int` — non-negative; default `30`

### Inventory classifications (computed by backend, never re-implemented in JS)

- `remainingDays = ChronoUnit.DAYS.between(LocalDate.now(), expiryDate)`
- **ExpiryStatus** (exactly one per product)
  - `EXPIRED`: remainingDays < 0
  - `EXPIRES_TODAY`: remainingDays == 0
  - `NEAR_EXPIRY`: 1 ≤ remainingDays ≤ expiryWarningDays
  - `SAFE`: remainingDays > expiryWarningDays
- **StockStatus** (exactly one per product)
  - `OUT_OF_STOCK`: quantity == 0
  - `LOW_STOCK`: quantity > 0 and quantity ≤ lowStockThreshold
  - `IN_STOCK`: quantity > lowStockThreshold

### Operations (all implemented, none fake)

| Operation | Where implemented |
| --- | --- |
| **Insertion** | `addProduct`, `enqueueRestockRequest`, `createRestockRequest`, internal rebuild offers |
| **Deletion** | `deleteProduct`, `removeNextRestockRequest`, `restockQueue.removeIf`, `poll` on restock processing, `productMap.remove`, `productList.remove`, queue rebuilds clearing stale references |
| **Searching** | `findProductById` (HashMap key), `getProduct`, `searchProductsByName` / `searchProductResponsesByName` (linear name scan), `productMap.containsKey`, scanning for pending `requestId`, expiry/stock filters, earliest-expiry retrieval |
| **Updating** | `updateProduct`, `updateExpiryDate`, `updateProduct(Product)`, `setInventorySettings`, `setLowStockThreshold`, `setExpiryWarningDays`, `Product` setters only called by service after full validation, `product.setQuantity` on restock processing |
| **Traversal** | `getProductList`, `getProductResponseList`, `searchProductsByName`, `getProductsOrderedByExpiry`, `getProductsWithExpiryStatus`, `getProductsWithStockStatus`, `getRestockRequests`, expiry/stock/dashboard counts, `rebuildExpiryQueue`, `ensureConsistency`, persistence snapshot `buildStateSnapshot` |
| **Priority-based processing** | `PriorityQueue<Product>` `EXPIRY_ORDER`; `peek` earliest; `getEarliestExpiringProduct(Response)`; `getProductsOrderedByExpiry` copied-queue repeated `poll`; rebuild on insertion/expiry-change/deletion; restock keeps expiry queue untouched on quantity-only change |
| **FIFO processing** | `Queue<RestockRequest>` `ArrayDeque`; `offer` tail; `peek` head; `poll` head only after all checks; `createRestockRequest` appends; `processNextRestockRequest` processes strictly oldest; `removeNextRestockRequest` cancels head; product deletion removes matching requests preserving remaining FIFO order |

### Inputs, outputs, constraints

- **Validation before mutation.** Every required field is checked before any
  collection changes. Invalid input leaves all collections unchanged.
- Product creation rejects duplicate `productId`. Product update checks
  immutable `productId`, existence, and validates a full replacement copy
  before any setter runs. Blank IDs/names, negative quantity/price, null
  price/expiry, blank restock fields, unknown restock product, non-positive
  quantity, duplicate pending `requestId`, integer overflow
  (`currentQuantity + requestedQuantity > Integer.MAX_VALUE`), and negative
  settings are rejected with meaningful messages.
- **Outputs.** Reads return independent snapshots / defensive `Product` /
  `RestockRequest` copies; callers cannot mutate shared inventory; `HashMap`
  and `ArrayList` contents are not exposed. `getDashboard` returns real
  derived counts; empty inventory returns zeros; `getEarliestExpiringProduct`
  and `peekRestockRequest` return `null` when empty; `processNextRestockRequest`
  returns `null` on empty; `deleteProduct` returns `false` when absent.
- **Single synchronization boundary.** Every public read/mutation touching
  shared collections is `synchronized`. Validation, mutation, rebuilding,
  persistence, and rollback for a mutation happen under the same lock;
  concurrent HTTP requests are serialized. No partially updated state is
  observable by other service calls.
- **Persistence.** `InventoryState` = `List<Product> products` +
  `List<RestockRequest> restockRequests` + `InventorySettings settings`.
  Each product appears once. Saved to `inventory-state.json` in configurable
  directory `inventory.data-directory` (default `data`). `LocalDate` /
  `LocalDateTime` are ISO-8601 strings (Jackson `JavaTimeModule`,
  `WRITE_DATES_AS_TIMESTAMPS` disabled). Complete state written after every
  successful mutation; temporary file in same directory; atomic replace
  where supported; explicit backup + copy + best-effort restore fallback when
  atomic replacement is not supported. Writing failures are never silently
  ignored. See the persistence phase in `PROJECT_PLAN.md`.

---

## 2. Data structure selection and justification

### `HashMap<String, Product> productMap`

- **Role:** direct lookup by unique product ID; duplicate-ID detection;
  update/delete target; restock `productId` existence check; shared references
  for restock processing.
- **Why:** average O(1) key lookup instead of scanning. Hashing on an
  immutable String key; `productId` is never mutated; `Product` equality is
  not used — map keys are explicitly the IDs.
- **Cost honesty:** average-case O(1); worst case with pathological hash
  collisions O(n); not a guarantee of O(1) in *every* case. Full
  add/update/delete operations cost more than one map operation (list
  scan/removal, PriorityQueue rebuild, restock scan, consistency checks,
  persistence). No separate `products` database table.

### `ArrayList<Product> productList`

- **Role:** insertion-order inventory; display + traversal; filtering;
  linear search; rebuilding the expiry queue; snapshot serialization.
- **Why:** contiguous indexed array; O(1) indexed access; amortized O(1)
  append; simple full scans O(n); removal by ID costs O(n) to locate + O(n)
  shifting; small-to-medium inventory; preserves received order for tables.
- **Cost honesty:** list append alone is cheap; actual `addProduct` also
  rebuilds + persists. `deleteProduct` uses identity match, not `equals`;
  removing by ID must first find the shared reference.

### `PriorityQueue<Product> expiryQueue`

- **Role:** earliest-expiry retrieval; earliest-first monitoring; ordered
  expiry listing.
- **Why:** O(1) peek at minimum root; O(log n) offer/poll heap maintenance
  under normal heap operation assumptions; no full sort on every insertion.
- **Comparator `EXPIRY_ORDER`:** `expiryDate` ascending; immutable
  `productId` ascending as deterministic tie-breaker for equal expiry. Key
  comparison itself (String tie-break) is assumed bounded for stated bounds.
- **Important actual behaviour:** Java `PriorityQueue` does **not** reheapify
  when a stored object's mutable fields change. Since `expiryDate` is
  mutable inside `Product`, **`rebuildExpiryQueue()` clears and re-offers
  every product** after adding a product, when expiry actually changes, and
  on deletion. Rebuilding n entries through repeated insertion is O(n log n),
  not O(n). (Java can heapify in O(n) only if building a fresh heap with its
  bulk constructor; this project uses repeated `offer`, and says so.)
  Non-expiry changes (name, category, supplier, price, quantity) and
  quantity-only restock do **not** rebuild. Products are shared references;
  no duplicate Product copy is inserted per collection. Original queue is
  never drained; ordered output copies first.
- **Not serialized.** JSON stores products; on load `expiryQueue` is rebuilt
  from `productList` using `EXPIRY_ORDER`; iterator order is not assumed
  sorted; `poll` order on a copy is used for verification output.

### `Queue<RestockRequest> restockQueue` (`ArrayDeque`)

- **Role:** FIFO restock requests; preserve received order; inspect + process
  oldest; append newest at tail.
- **Why:** `ArrayDeque.offer` appends tail; `peek` reads head; `poll` removes
  head; amortized O(1) queue operations; no re-sorting; adequate FIFO with
  no concurrency built in (service provides `synchronized`). Nulls rejected.
- **Cost honesty:** raw queue operations are O(1) / amortized O(1); complete
  `createRestockRequest` scans pending IDs O(r), checks inventory O(1)
  average + O(n + r) `ensureConsistency`, snapshots + saves O(n + r + S).
  `processNextRestockRequest` raw `peek` + `poll` are O(1); product find
  average O(1); validation re-checks; `ensureConsistency` O(n + r);
  persistence snapshot + serialization + file write O(n + r + S); complete
  dashboard reads (if separately requested) add O(n)/O(n log n).
- `requestDate` does not control order. Product deletion removes pending
  requests for that `productId` using `removeIf`, preserving FIFO order of
  all remaining requests; scanning costs O(r).

### What this project deliberately avoids

No SQL, `jdbc`, `JPA`, `Hibernate`, `MongoDB`, external queue, `TreeMap`
replacement, hashing replacement, sorted-list replacement, `Streams`-only
pipeline replacing traversal, database transactions, or `PriorityBlockingQueue`.
Persistence serializes a snapshot; it does not replace in-memory structures.

---

## 3. Operation algorithms

### HashMap lookup / insertion / deletion

```
lookup(id):
    return productMap.get(id)                       // average O(1); null if absent

addProduct(p):
    validateProduct(p)                              // all fields; throw if invalid
    if productMap.containsKey(p.productId): throw   // duplicate key
    snapshot ← captureStateSnapshot()               // O(n + r)
    shared ← copy(p)
    productList.append(shared)                      // amortized O(1) raw
    productMap.put(shared.productId, shared)        // average O(1) raw
    rebuildExpiryQueue()                            // O(n log n)
    ensureConsistency()                             // O(n + r)
    persistOrRollback(snapshot)                     // O(n + r + S); rollback on failure

deleteProduct(id):
    validate id; existing ← productMap.get(id); if existing == null return false
    snapshot ← captureStateSnapshot()
    productList.remove(existing)                    // O(n) find + shift; identity match
    productMap.remove(id)                           // average O(1)
    rebuildExpiryQueue()                            // O(n log n)
    restockQueue.removeIf(r.productId == id)        // O(r); preserve rest order
    ensureConsistency(); persistOrRollback(snapshot); return true
```

### ArrayList insertion / traversal / search / removal / update

```
append(list, p):                    list.add(p)                        // amortized O(1)
traverse(list):                     for p in list: visit(p)            // O(n); result O(m)
searchByName(query):                matches ← [];                      // query non-null
    for p in productList:                                                       // O(n)
        if p.productName.toLowerCase(ROOT).contains(query.toLowerCase(ROOT)):
            matches.append(copy(p))                                     // insertion order
    return matches                                                        // O(m) output
searchById(id):                     return copy(productMap.get(id))    // NOT list scan
removeById(id):                     find shared in list O(n); list.remove O(n); then
                                    rebuild + restock filter + persist
updateProduct(id, newFields):
    validate id match + full replacement + existence                     // nothing changed yet
    snapshot; expiryChanged ← oldExpiry != newExpiry
    copy fields onto SAME shared Product reference                       // identity preserved
    if expiryChanged: rebuildExpiryQueue()                               // O(n log n)
    ensureConsistency(); persistOrRollback(snapshot)
```

### PriorityQueue: peek / offer / poll / rebuild / sorted listing

```
peekEarliest():
    return productMap...? no → expiryQueue.peek()                        // O(1); no removal

offer(p):   expiryQueue.offer(p); siftUp;                                // O(log n)
poll():     root ← min; replace with last; siftDown; return root;         // O(log n)

rebuildExpiryQueue():
    expiryQueue.clear()                                                  // O(n)
    for p in productList: expiryQueue.offer(p); siftUp                   // O(n log n)
        // rebuilding n shared references through repeated insertion

getProductsOrderedByExpiry():                                            // complete sorted listing
    copy ← new PriorityQueue(expiryQueue)                                // O(n) heapify; shallow copy
    result ← []
    while copy not empty: result.append(copy(copy.poll()))               // O(n log n); n polls
    return result                                                        // +O(n) output; original untouched
                                                                          // total O(n log n), O(n) extra space
```

### ArrayDeque FIFO restock processing

```
createRestockRequest(requestId, productId, requestedQuantity):
    validate non-blank ids; productMap.containsKey(productId); quantity > 0
    scan pending ids → reject duplicate requestId                        // O(r)
    snapshot ← captureStateSnapshot()                                    // O(n + r)
    request ← immutable RestockRequest(requestId, productId, requestedQuantity, LocalDateTime.now())
    restockQueue.offer(requestCopy)                                      // append tail; amortized O(1)
    ensureConsistency(); persistOrRollback(snapshot); return copy

peekNextRestockRequest():  return copy(restockQueue.peek())               // O(1); no removal

processNextRestockRequest():                                             // ONE synchronized lock
    request ← restockQueue.peek()                                        // inspect head; not removed
    if request == null: return null
    validatePendingRestockRequestBeforeProcessing(request)               // re-check fields
    product ← productMap.get(request.productId); if null throw           // average O(1); still exists
    currentQuantity; requestedQuantity
    if currentQuantity < 0: throw
    if requestedQuantity <= 0: throw
    if currentQuantity > Integer.MAX_VALUE - requestedQuantity: throw    // check BEFORE arithmetic
    updatedQuantity ← currentQuantity + requestedQuantity                // no overflow
    validate full resulting product copy                                 // before mutation
    snapshot ← captureStateSnapshot()                                    // O(n + r); pre-change valid
    product.quantity ← updatedQuantity                                   // PART 1; shared reference
    processed ← restockQueue.poll()                                      // PART 2; remove oldest head
    refreshInventoryAndDashboardData()                                   // ensureConsistency O(n + r)
    persistOrRollback(snapshot)                                          // persist BOTH parts; rollback BOTH
    return copy(processed)
```

**Failure atomicity.** If any check fails before snapshot, nothing changed.
If `persistOrRollback` fails, `restoreStateSnapshot(snapshotBefore)`
restores product fields, product membership, expiry ordering, FIFO order,
and settings; rebuilds shared references; `ensureConsistency()`; rethrows
`PersistenceFailedException`. A failed restock therefore does **not** leave
quantity increased while the same request is still pending; a failed save
cannot leave `productMap`, `productList`, `expiryQueue`, `restockQueue`, and
settings mutually inconsistent. If the persisted file replacement had
already begun inside a non-atomic fallback, best effort restores previous
file bytes; if atomic replacement failed, previous file remains. No claim of
database-level transactions, crash-proof persistence, or ACID.

### Settings updates

```
setInventorySettings(newSettings):   validate both non-negative ints; snapshot; assign copy; persistOrRollback
setLowStockThreshold(v):            v >= 0; snapshot; copy settings; set; persistOrRollback
setExpiryWarningDays(v):            v >= 0; snapshot; copy settings; set; persistOrRollback
```
Stock + expiry classifications read current settings on every query; no
cache. Snapshot-based rollback restores prior settings + all collections on
save failure.

### Consistency (`ensureConsistency()`)

Verified after mutation + on persistence load + on rollback; checks:

1. `productMap.size == productList.size == expiryQueue.size`; all non-null.
2. No duplicate product IDs in list; no blank keys; map key == `productId`.
3. `productMap.get(id) == listEntry == expiryQueueEntry` — **identical shared
   reference**; no stale/extra/missing references; `productId` ordering of
   heap not required, only contents (heap order construction checked
   separately); original expiry queue never rebuilt outside lock.
4. Products valid; no invalid loaded records; pending restocks non-null;
   non-blank `requestId` / `productId`; `requestedQuantity > 0`;
   `requestDate != null`; `productId` exists in `productMap`; unique pending
   `requestId`.
5. FIFO queue order is the ArrayDeque iteration order; not re-sorted.
6. On persistence load, every product is inserted once into
   `productList` + `productMap` + `expiryQueue`; expiry queue rebuilt with
   `EXPIRY_ORDER`; restock requests re-offered in saved FIFO order; settings
   restored; duplicate product IDs and invalid records rejected; missing file
   → empty inventory + defaults; malformed JSON → error, no silent
   overwrite; loaded products must not alias duplicate copies.

---

## 4. Time complexity table

### Core data-structure operation complexity (isolated structure, not whole app)

| Structure | Operation | Time | Space |
| --- | --- | --- | --- |
| `HashMap` | `get(key)`, `put`, `remove`, `containsKey` | average **O(1)**; worst O(n) collisions | O(1) per operation; structure O(n) |
| `HashMap` | key scan if one chose not to use key | O(n) | O(1) extra |
| `ArrayList` | append `add` | amortized **O(1)** | O(1) amortized growth |
| `ArrayList` | indexed `get(i)` | O(1) | O(1) |
| `ArrayList` | traversal | **O(n)** | O(1) extra; matching output O(m) |
| `ArrayList` | linear search by name | **O(n)** | O(1) scan; output O(m) |
| `ArrayList` | find + remove by ID | **O(n)** find + **O(n)** shifting | O(1) extra |
| `PriorityQueue` | `peek` | **O(1)** | O(1) |
| `PriorityQueue` | `offer` | **O(log n)** sift-up; comparator costs counted separately | O(1) extra |
| `PriorityQueue` | `poll` | **O(log n)** sift-down | O(1) extra |
| `PriorityQueue` | rebuilding through repeated `offer` | **O(n log n)** | O(1) extra; heap itself O(n); repeated insertion sifts |
| `PriorityQueue` | bulk-heapify note | Java bulk constructor can heapify in O(n); **not used here** | — |
| `PriorityQueue` | complete sorted listing from copied queue + repeated `poll` | **O(n log n)** | **O(n)** additional + O(n) output; original untouched |
| `ArrayDeque` | `offer` (insertion at tail) | **amortized O(1)**; occasional internal array growth/copying | O(1) amortized growth |
| `ArrayDeque` | `peek` | **O(1)** | O(1) |
| `ArrayDeque` | `poll` (remove head) | **O(1)**; no array shifting of remaining elements; amortized vs strictly per-call phrasing applies to insertion growth | O(1) |
| `ArrayDeque` | FIFO snapshot traversal | O(r) | O(r) output |

### Complete `InventoryService` operation complexity (validation + rebuild + checks + scans + output; NOT persistence unless noted)

Let **P** = persistence cost; **S** = serialized output size; **D** = disk-write cost.
Persistence for every mutation below adds snapshot preparation **O(n + r)**,
snapshot rollback copy space **O(n + r)**, full-state JSON serialization
**O(n + r)** in record count (and **O(S)** in output bytes; bounded record
sizes make record-count bound sufficient), temporary file writing + rename
I/O, **D**, which cannot be reduced to in-memory O(1)/O(log n). Rollback on
failure adds **O(n log n + r)** restoration (PriorityQueue rebuild + FIFO
restore) within O(n + r + output) space. Synchronization waiting, allocation,
GC, HTTP serialization, and lock hold time are not hidden inside raw bounds.

| Operation | Core work in actual `InventoryService` | Complete mutation (+ `persistOrRollback`, snapshot + JSON + file + possible rollback + validation + checks) |
| --- | --- | --- |
| `findProductById` | average O(1); returns O(1) copy | O(1); plus HTTP/DTO/JSON + rendering if measured; no P |
| `searchProductsByName` | O(n + total name characters + m); output O(m) | same + output JSON; no P (read) |
| `getProductList` | O(n); output O(n) | + output; no P (read) |
| `getProductsOrderedByExpiry` | O(n log n); O(n); original untouched | + output; no P (read); extra `getExpiryProductResponses` mapping O(n) |
| `getDashboard` | O(n); O(1); calls `getExpiryStatusCounts` O(n) + `getStockStatusCounts` O(n); `productList.size` O(1); `restockQueue.size` O(1); output O(1); counts O(1) keys | + output; no P (read); **dashboard refresh** see §5 |
| `addProduct` | raw list append + map put O(1); rebuild O(n log n); checks O(n + r); validation O(1); complete in-memory O(n log n + r) | O(n log n + r) + P; snapshot O(n + r); serialization O(n + r + S); rollback O(n log n + r); disk D |
| `updateProduct`, no expiry change | O(n + r); raw map find O(1); no rebuild | + P; snapshot + serialization O(n + r + S); rollback O(n log n + r); disk D |
| `updateProduct`, expiry changed | O(n log n + r); rebuild O(n log n); checks O(n + r) | + P; snapshot + serialization + rollback + disk; same shared object identity preserved in memory on success |
| `updateExpiryDate`, unchanged | O(1); nothing changes; no P triggered (actual method returns) | — |
| `updateExpiryDate`, changed | O(n log n + r); rebuild + checks; raw find O(1) | + P; snapshot + serialization + rollback + disk |
| `deleteProduct`, absent | O(1); nothing changes; no P triggered | — |
| `deleteProduct`, present | O(n log n + r); **list find/remove O(n)**; rebuild O(n log n); **restock scan O(r)**; checks O(n + r); raw map remove O(1) | + P; snapshot + serialization + rollback + disk; total in-memory O(n log n + r); cannot write shorter O(n log n) without noting **O(r)** + list scan; restock requests for removed product cancelled; others' FIFO order kept |
| `createRestockRequest` / `enqueueRestockRequest` | O(r) pending-ID scan; product check O(1); raw `offer` amortized O(1); checks O(n + r); creation itself O(1); complete in-memory O(n + r); output O(1) | + P; snapshot + serialization + rollback + disk; raw insertion amortized O(1) does NOT imply complete O(1) |
| `peekRestockRequest` | O(1) + output copy | read; + HTTP/JSON if measured; no P |
| `removeNextRestockRequest`, present | raw `poll` O(1); checks O(n + r) in actual method; O(r?) no; no restock rescan | + P; snapshot + serialization + rollback + disk; FIFO head restored on failed save; empty returns before snapshot/save |
| `removeNextRestockRequest`, empty | O(1); no mutation; no save | — |
| `processNextRestockRequest`, empty | O(1); returns null; no P | + response mapping; no snapshot/save; + dashboard refresh only if caller requests it |
| `processNextRestockRequest`, present | re-validation O(1); product find average O(1); raw `peek` + `poll` O(1); **checks O(n + r)**; no PriorityQueue rebuild (expiry + order unchanged); complete in-memory O(n + r); arithmetic + overflow O(1); **two changes together**; no newer bypass | + P (**full-state snapshot + JSON serialization + temp file + atomic/fallback replace + file write**); snapshot preparation O(n + r); serialization O(n + r + S); rollback O(n log n + r); disk D; + output; complete app mutation is NOT O(1)/O(log n); optional dashboard refresh adds §5; failed checks before snapshot leave all unchanged; failed persistence restores quantity + request + all structures |
| `setInventorySettings`, `setLowStockThreshold`, `setExpiryWarningDays` | validation O(1); settings copy O(1); **actual snapshot includes products + restocks!** `captureStateSnapshot()` O(n + r); checks not run; complete in-memory O(n + r) in current implementation | + P; snapshot + serialization O(n + r + S); rollback O(n log n + r); disk D; operation not O(1); failed save restores previous settings; classifications read fresh after success |

### Persistence-phase complexity (accuracy for complete mutation operations)

| Component | Time | Space |
| --- | --- | --- |
| `captureStateSnapshot` | **O(n + r)** deep copies | **O(n + r)** snapshot retained until mutation ends; released after |
| `restoreStateSnapshot` | **O(n log n + r)** rebuild + checks | O(n + r); previous valid snapshot consumed |
| Build persistence snapshot (`buildStateSnapshot` in `PersistenceService`) | **O(n + r)** copies from live structures | **O(n + r)** transient output object + JSON output |
| **Inventory state serialization** | **O(n + r)** in record count; O(S) in serialized byte size; assuming bounded record sizes | output string/stream O(S); temp file on disk O(S); bounded-size assumption gives O(n + r) |
| Temporary file + atomic `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)` | file-system cost; not expressible purely in n + r; O(S) bytes written | temporary file in same directory; removed or renamed |
| Atomic-unsupported fallback | read backup + copy + rename fallback best-effort restore; file-system cost; explicitly handled | O(S) backup bytes in memory if backup possible |
| **Load** | read file O(S); Jackson parse O(n + r + S); validation O(n + r); rebuild PQ O(n log n); FIFO restore O(r); shared references O(n); output none | O(n + r); raw file O(S); temporary parse structures O(n + r + S); retained O(n + r); malformed file untouched; missing file → empty + defaults |
| **Sample data** | adding k sample products + r sample requests through normal mutations; k=8, requests=3; **not normal startup**; **never overwrites** non-empty inventory; saves after mutation in sample loader once at end | O(n + r) retained; no claim k=n unless sample applies to empty inventory; development only |

---

## 5. Complete application operation costs vs core structure costs

### Layered view

1. **Core data-structure operation** — one `HashMap`, `ArrayList`,
   `PriorityQueue`, or `ArrayDeque` call in isolation. Bounds above.
2. **Complete `InventoryService` synchronized operation** — validation;
   snapshot; mutation; rebuilding; `removeIf`; `ensureConsistency`; output
   copying; persistence; rollback; settings reads; synchronization waiting.
   Bounds above. Average O(1) `HashMap` lookup does not make `addProduct`,
   `deleteProduct`, `processNextRestockRequest`, or settings changes O(1).
3. **Complete HTTP request** — controller receiving + validating JSON body;
   `ProductRequest`/`RestockRequestCreate` conversion; calling service;
   DTO mapping; Spring + Jackson serialization; HTTP transport; error
   mapping; client receiving. Adds at least output-size cost **O(S)** and
   framework/server work; product name/category/supplier/price string sizes
   matter for byte output even though record-count bounds say O(n + r);
   request payload parsing O(payload bytes). Endpoint paths (existing REST
   surface) do not change complexity claims.
4. **Dashboard refresh** — frontend `DashboardPage.load()` issues five
   concurrent requests: `GET /api/dashboard`, `GET /api/products`,
   `GET /api/expiry`, `GET /api/stock/low`, `GET /api/stock/out-of-stock`.
   Backend per read: `GET /api/dashboard` O(n); products O(n);
   expiry ordered O(n log n); low stock O(n); out-of-stock O(n); output
   O(n); JSON serialization O(S); plus `GET /api/products` value/chart
   aggregation in browser O(n); expiry rendering O(n); low-stock rendering
   O(m); network latency. Total dashboard refresh is not a hidden part of
   backend `processNextRestockRequest`; it happens only when caller requests
   it (e.g. frontend after processing), adding its own O(n log n + n + S)
   across reads. No cached dashboard stats exist; refresh recomputes.
5. **JSON persistence per mutation** — snapshot O(n + r); serialization
   O(n + r + S); temp file write; atomic replace; possible backup; possible
   fallback; disk **D**; rollback O(n log n + r) if restoration needed;
   **lock is held while persistence is attempted**, so synchronization
   waiting includes disk time. Requirement note: complete application
   mutations are *not* O(1) or O(log n) merely because a core insertion is;
   every successful mutation saves full state. Malformed JSON on startup
   does not trigger a save/overwrite; a failed save does not report success.

### Honest complexity examples

| Claim | Accuracy |
| --- | --- |
| HashMap lookup by product ID average O(1) | ✅ `productMap.get(id)`; not full app cost |
| Core product insertion O(log n) under average + amortized assumptions | ✅ for *raw* `HashMap.put` O(1) + `ArrayList.add` amortized O(1) + one `PriorityQueue.offer` O(log n); **actual `addProduct` instead rebuilds PQ → O(n log n + r); + persistence**; say which layer |
| `PriorityQueue.peek` O(1) | ✅ raw + `getEarliestExpiringProduct`; complete request adds output/HTTP; no removal |
| `PriorityQueue` rebuilding through repeated insertion O(n log n) | ✅ `rebuildExpiryQueue` clear + repeated offer; not O(n) heapify claim; actual project uses repeated `offer`, not Java bulk constructor |
| Complete sorted expiry listing O(n log n), O(n) extra | ✅ copied queue + repeated `poll`; output O(n); original O(n) untouched; +mapping/HTTP/render for complete request |
| `ArrayDeque` insertion amortized O(1) | ✅ `offer`; complete `createRestockRequest` is O(n + r + persistence), not O(1) |
| `ArrayDeque` peek/poll O(1) | ✅ raw; complete processing is O(n + r + persistence); peek complete request + output only |
| Serialization O(n + r), bounded records | ✅ record count; plus O(S) bytes; full JSON snapshot, not incremental |
| Snapshot prep O(n + r) | ✅ `captureStateSnapshot` + `buildStateSnapshot`; also PQ restoration rebuild adds O(n log n) |
| Main storage O(n + r) | ✅ one shared Product per product + r restocks; references don't multiply product count; +temporary O(n + r); disk separate; settings O(1) |
| Delete product includes O(r) scan | ✅ `restockQueue.removeIf`; plus list O(n); rebuild O(n log n); persistence; complete not merely O(n log n); restock matching requests cancelled; remaining FIFO kept |
| Process restock | core `peek` + `poll` O(1); product find average O(1); complete adds `ensureConsistency` O(n + r); persistence O(n + r + S + D); snapshot O(n + r); no PriorityQueue rebuild; two changes saved atomically in one JSON replace; rollback restores both; complete not O(1)/O(log n) |

---

## 6. Space complexity analysis

**Retained core storage: O(n + r).**

- n `Product` objects, each stored **once**. `productMap`, `productList`,
  `expiryQueue` hold n references each (3n references total) but only n
  product objects; not 3n product copies. References are to identical shared
  instances. `BigDecimal`, `LocalDate`, `String`, enums fields inside
  products counted within n records; bounded field sizes assumed for O(n + r).
- r immutable `RestockRequest`s in `restockQueue`, in FIFO order; no
  duplicate persistence list in memory besides transient snapshots.
- `InventorySettings` O(1).
- Expiry queue heap array O(n); ArrayList array O(n); HashMap table O(n);
  ArrayDeque ring O(r); amortized growth slack still O(n + r).
- Rebuilding PQ clears + re-offers; does not duplicate Product objects.
- `getProductList`, `getRestockRequests`, filters, `getProductsOrderedByExpiry`
  create O(n)/O(r)/O(m) outputs; matching output + scan space separate.
- Sorted listing needs O(n) temporary + output; `getProductsOrderedByExpiry`
  uses a shallow temporary PQ O(n); copying returned Products O(n); original
  inventory unchanged.
- Consistency checking uses temporary `productsByIdFromList`, `IdentityHashMap`,
  `restockRequestIds`, etc. O(n + r); discarded after checks.
- **Rollback snapshot** O(n + r); restoration rebuilds O(n + r); validation
  temporaries O(n + r); no permanently duplicated products. Snapshot holds
  independent product copies only while mutation/persistence is in flight.
- **Persistence transients:** build snapshot O(n + r); JSON output O(S);
  temporary file O(S); backup bytes O(S) in non-atomic fallback; temporary
  file removed or renamed; disk snapshot persists separately. Saving does
  not change retained in-memory O(n + r).
- Disk file contains n products + r restocks + settings; one product per
  product; no serialized HashMap + ArrayList + PriorityQueue duplicates;
  FIFO array order saved; expiry heap reconstructed. Bounded record sizes
  give O(n + r) record count; O(S) bytes physical.
- **Total** for any mutation including persistence: O(n + r) retained +
  temporary O(n + r + S) + disk O(S); rollback adds transient O(n + r).
  Complete HTTP + dashboard add output/rendering buffers on top.

---

## 7. Collection consistency explanation

The service enforces one shared inventory truth, not four drifting copies.

1. **One Product object per product.** `storedProduct` (add) or
   `existingProduct` (update) is the identical reference stored in
   `productList`, `productMap`, `expiryQueue`. `findProductById`,
   `getProductList`, `getProductsOrderedByExpiry`, `getProductResponse*`
   return defensive copies only at API boundaries. No per-collection
   Product copies. On JSON load, freshly read products are inserted as one
   shared reference each; no serialized per-structure duplicates. On
   snapshot rollback, saved product copies are restored as one shared
   reference per product; FIFO + expiry + map + list are rebuilt together.
2. **Insertion:** validate; duplicate key check; append list; put map;
   rebuild expiry; consistency; persist; on persistence failure restore
   snapshot + recheck. No partial insertion can survive a persistence error.
3. **Update:** validate full replacement first; mutate *fields* on shared
   object (not replace reference); productId immutable; rebuild expiry
   **only if expiryDate changed**; name/category/supplier/price/quantity
   don't affect ordering; quantity-only restock doesn't rebuild expiry;
   consistency; persist; rollback restores original field values + queue
   ordering + FIFO.
4. **Delete:** remove map + list; rebuild expiry; cancel matching restocks;
   preserve other FIFO order; consistency; persist; rollback restores
   product + map + list + expiry + cancelled restocks (in original FIFO
   positions); persisted file rollback attempted.
5. **Restock create:** product must exist; requestId unique pending; FIFO
   append; consistency; persist; failed persistence removes only the append
   and restores exactly previous queue order.
6. **Restock process:** recheck request + product + quantity + overflow;
   snapshot; quantity increase + oldest `poll`; both changes persisted
   together in one complete JSON replace; on persistence failure both are
   restored; quantity not increased while request remains pending; nothing
   reported as success; oldest cannot be bypassed; expiry needs no rebuild.
7. **Delete-time cleanup:** restock requests cannot remain pointing at a
   removed product in valid state; processing re-checks product exists
   anyway; loaded state rejects restocks for missing products.
8. **Expiry rebuild triggers:** add, expiry-change, delete; **not**
   name/category/supplier/price/quantity/restock/settings-only expiry
   warning changes... note `setExpiryWarningDays` changes *classification
   window*, not any product's `expiryDate`; PriorityQueue ordering uses
   `expiryDate`, so no rebuild; status queries read current settings.
   `setExpiryWarningDays` still takes a full rollback snapshot of products
   + restocks in this implementation, even though only settings change.
9. **FIFO order** is ArrayDeque iteration order matching insertion order;
   not sorted by `requestDate`, `requestId`, product, or quantity;
   processing removes only head; requested head must not block silently;
   failed attempts leave order unchanged.
10. **Mutual consistency checks** verify sizes, nulls, IDs, duplicates,
    shared references, expiry membership, restock validity + order
    invariants, restock `productId` membership; checked after mutation;
    checked on JSON load; checked after rollback. Because checks throw
    `IllegalStateException`, internal inconsistency is not hidden.
11. **Synchronization** one `synchronized` lock on `InventoryService`;
    mutation + persistence + rollback inside; reads see consistent
    snapshots; no partial collection changes; no external mutable references.
12. **Persistence consistency** complete snapshot after every successful
    mutation; if save fails operation is rejected + in-memory restored;
    previously valid persisted file not intentionally replaced; best-effort
    restoration in non-atomic fallback; JSON reload rebuilds all structures
    + settings; one JSON `InventoryState`; no separate serialization of
    three references to same product.

---

## 8. Practical demonstration (matches live About Project section)

The **About Project → Educational Data Structures Demonstration** page
renders the real current inventory (nothing fabricated):

- **HashMap** table `key=productId → value=Product`; read-only "Find by ID"
  calls `GET /api/products/{id}` (average O(1)); miss returns not-found;
  unsafe HTML in product data is escaped; real current entries only.
- **ArrayList** numbered rows in insertion order from `GET /api/products`;
  "Scan by name" calls `GET /api/products/search?name=`; scan checks all
  names; insertion, traversal, removal + update explanations; O(n); O(1)
  indexed access contrast.
- **PriorityQueue** renders `GET /api/expiry` (copied queue + repeated
  `poll`); shows earliest expiry first + `productId` tie-break; root marked;
  `remainingDays`, status badge; "Peek earliest" calls
  `GET /api/expiry/earliest`, O(1), no removal; rebuilding + sorted-listing
  costs; earliest product shown.
- **ArrayDeque** renders `GET /api/restock`; FIFO positions; head / tail;
  `requestId`, `productId`, `requestedQuantity`; first marked "next poll";
  `offer` tail + `peek` + `poll`; FIFO `processNextRestockRequest` can be
  exercised read-safely on **Restock Requests** page (it is a real
  mutation; not triggered inside this read-only demo); no reordering.
- **Overall space** O(n + r); shared references; separate restocks;
  transient outputs; settings O(1); persistence separate.

---

## 9. Conflicts / limitations honestly documented

1. **Actual `addProduct` is not a single O(log n) insertion.** Raw PQ
   offer is O(log n); this project *rebuilds* PQ → O(n log n); full service
   adds checks + persistence. Docs keep layers separate rather than
   flattening everything to O(1).
2. **`deleteProduct`** includes list removal + PQ rebuild + **O(r)** restock
   scan + persistence; complete cost exceeds O(n log n); O(r) not omitted.
3. **Settings changes** in this implementation call `captureStateSnapshot()`
   O(n + r) for uniform snapshot-and-rollback even though only settings
   change; + full persistence O(n + r + S + D); not O(1).
4. **Every successful mutation saves full JSON state**, not incremental
   append; complete mutation complexity includes O(n + r + S) + disk;
   O(n + r) *record-count* serialization assumes bounded record sizes.
5. **Atomic replacement** used when supported; explicitly handled fallback
   when not; **no claim** crash-proof persistence, power-loss durability,
   filesystem journaling, database-level transactions, or ACID. Rollback
   protects observed in-memory + attempted persistence failures returned by
   `saveState`, not arbitrary OS crash windows; `fsync`/backup of directory
   not claimed.
6. **Malformed JSON on startup** is not silently overwritten; app reports
   error + leaves file; existing in-memory state is left unchanged; no
   partial records are loaded; saving is **blocked** while an existing file
   cannot be read or validated, so no later mutation can replace it; user
   must repair or remove `inventory-state.json`, then restart (or call
   `loadState()` again after repair) to load. **Invalid records in
   well-formed JSON are rejected atomically**; duplicate product IDs;
   duplicate pending `requestId`; blank/invalid fields; negative values;
   non-positive quantities; nulls; restock requests for missing products;
   invalid settings; rejected. Missing file ≠ malformed file: only a missing
   file starts empty + defaults. (See `PersistenceService.loadState`.)
   Failed *mutation* saves restore previously valid in-memory + persisted
   state when possible; a failed *startup* load does not start saving over
   malformed/existing data.
7. **PriorityQueue iteration order** is not sorted output; sorted views
   drain a copy; original not modified; JSON persists products not heap
   array; rebuilt on load. `PriorityQueue` `peek` returns root reference
   internally but service returns a defensive copy.
8. **Theoretical vs measured.** No benchmarks claimed; asymptotic bounds
   are verification against code, not measurements. HashMap average O(1)
   not worst-case O(1); ArrayList append amortized; ArrayDeque insertion
   amortized; PriorityQueue under normal heap operation + bounded
   comparator assumptions; serialization assumes bounded record sizes;
   disk + HTTP + rendering not hidden.
9. **Sample data** optional development only; `POST /api/dev/sample-data`
   and `PersistenceService.loadSampleData`; **only when inventory +
   pending restocks are empty**; never overwrites; never loaded
   automatically in normal startup; no property flag in application
   properties for it; not part of required production workflow.
10. **Frontend** demonstration renders backend truth; it does not duplicate
    backend classification or processing logic; no chart DB; no placeholder
    data; network errors shown; unsafe strings escaped.
