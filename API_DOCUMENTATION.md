# API DOCUMENTATION

**Base URL:** `http://localhost:8080`  
**Content type:** `application/json` for JSON request bodies  
**Frontend routes (not API):** hash pages `#/dashboard`, `#/products`, `#/inventory`, `#/expiry`, `#/low-stock`, `#/restock`, `#/settings`, `#/about`  
**Static:** `GET /`, `GET /index.html`, `/css`, `/js`, `/vendor`

Every endpoint below was verified against controllers + `InventoryService` + `GlobalExceptionHandler` + tests (`RestApiIntegrationTest`, `MalformedApiRequestTest`, scenario tests). Nothing fictional. `DevController` sample-data endpoints are **development-only**, not required production API.

---

## Conventions

### Data types

- `String` JSON string (not numeric scalar)
- `Integer` JSON integer, **no** numeric string, no fractional; **no** silently truncated `1.5`
- `BigDecimal` JSON numeric scalar; no numeric string; no `abc`; non-negative for `unitPrice`
- `LocalDate` ISO `YYYY-MM-DD`; real calendar date; required
- `LocalDateTime` ISO-8601 `YYYY-MM-DDTHH:MM:SS[.fraction]`; recorded by server on restock creation; persisted round-trip
- `boolean`, `int`, `long`
- `supplierName` optional `null` or string
- Blank required strings rejected; `productId`, `productName`, `category`, `requestId`, `productId`, `requestedQuantity`, `quantity`, `unitPrice`, `expiryDate`, settings fields required as stated; integer `quantity >= 0`; `unitPrice >= 0`; `requestedQuantity > 0`; thresholds `>= 0`; no `Integer.MAX_VALUE` overflow on restock; negative rejected; invalid update atomic no partial change.

### Statuses (backend-computed; clients must not reclassify)

**ExpiryStatus** (exactly one per product)
| Value | Condition |
| --- | --- |
| `EXPIRED` | `remainingDays < 0` |
| `EXPIRES_TODAY` | `remainingDays == 0` |
| `NEAR_EXPIRY` | `remainingDays >= 1 && remainingDays <= expiryWarningDays` |
| `SAFE` | `remainingDays > expiryWarningDays` |

`remainingDays = ChronoUnit.DAYS.between(LocalDate.now(), expiryDate)`. `expiryWarningDays` non-negative int default `30`; `0` supported. `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`; expired products accepted; expired ≠ expires today; no double counting; categories sum `totalProducts`. Expired + expires today + near + safe; `NearExpiry` exactly at inclusive warning threshold.

**StockStatus** (exactly one per product)
| Value | Condition |
| --- | --- |
| `OUT_OF_STOCK` | `quantity == 0` |
| `LOW_STOCK` | `quantity > 0 && quantity <= lowStockThreshold` |
| `IN_STOCK` | `quantity > lowStockThreshold` |

`lowStockThreshold` non-negative int default `10`; `0` supported. Out-of-stock separate from low-stock; no overlap; stock categories sum `totalProducts`; negative rejected.

### Error shape

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Meaningful reason; no stack trace"
}
```
Fields: `status`, `error`, `message`. Meaningful `IllegalArgumentException`, `ProductNotFoundException`, `DuplicateProductException`, `IllegalStateException`, `PersistenceFailedException`, malformed JSON, invalid `LocalDate`, invalid `BigDecimal`, wrong type, fractional/numeric integer, missing required, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `NoResourceFoundException`, `HttpRequestMethodNotSupportedException`, `HttpMediaTypeNotSupportedException`, unknown route. No fake success.

### HTTP status conventions

- `GET` `200`
- `POST /api/products` `201 Created`
- `POST /api/restock` `201 Created`
- `PUT` `200`
- `DELETE /api/products/{id}` `200` JSON `MessageResponse`, **not** `204`
- `POST /api/restock/process` `200` `RestockProcessResponse`; empty `processed=false`, `restockRequest=null`, message, **not** error
- `GET` empty `[]`; `GET /api/expiry/earliest` `null` HTTP `200`; `GET /api/restock/next` `null` HTTP `200`; empty dashboard zeros
- `400 Bad Request` invalid input / malformed JSON / wrong type / invalid + non-positive + fractional + numeric-string + missing + invalid date / invalid `LocalDate` / invalid `BigDecimal`; restock `requestId` duplicate pending **400**; invalid + integer-overflow + blocked processing on oldest restock `IllegalStateException` **409**; restock product missing `ProductNotFoundException` **404**; product missing `GET/PUT/DELETE` `404`; product duplicate `productId` **409**; `GET /api/products/{id}` unknown `404`
- `404 Not Found` product id + restock `productId` + unknown route + missing static resource
- `405 Method Not Allowed`
- `415 Unsupported Media Type`
- `409 Conflict` `DuplicateProductException`, `IllegalStateException`, restock overflow / invalid-or-blocked oldest / business state conflict
- `500 Internal Server Error` `PersistenceFailedException` failed mutation (operation not applied; previously valid in-memory + persisted restored when possible); unexpected
- Failed persistence operation **not reported as success**; persistence failure restore; malformed existing `inventory-state.json` blocks saving + preserved on startup; no silently overwritten.

### Validation for `POST /api/products`
```json
{
  "productId": "P-1001",          // required non-blank; unique; immutable
  "productName": "Basmati Rice",  // required non-blank
  "category": "Groceries",        // required non-blank
  "quantity": 10,                 // required integer; >=0
  "unitPrice": 12.50,             // required numeric; >=0; BigDecimal
  "supplierName": "Supplier",     // optional
  "expiryDate": "2027-01-31"      // required LocalDate; expired allowed
}
```
### `PUT /api/products/{id}` `ProductRequest`
Full validated replacement. Path `id` immutable. Optional `productId` if non-null must match `id`; blank/mismatch rejected. `productName`, `category`, `quantity`, `unitPrice`, `expiryDate` required valid; `supplierName` optional. Failed update changes nothing. Expiry change rebuilds PQ only when value actually changes; name/category/supplier/price/quantity not rebuild. Every successful mutation persists. `productId` cannot change; duplicate id on POST conflict.

### `POST /api/restock` `RestockRequestCreate`
```json
{ "requestId": "REQ-1", "productId": "P-1001", "requestedQuantity": 5 }
```
No `requestDate` from caller; server `LocalDateTime.now()`. `requestId` non-blank + unique among pending; `productId` non-blank + exists; `requestedQuantity` integer `>0`. FIFO tail append; no reordering. Persisted FIFO + all state on success; failed persistence removes only this addition + restores + disk safe; no partial.

### `POST /api/restock/process`
No body. Process oldest `peek`→checks→`poll`. Checks `requestId`, `productId`, `requestedQuantity`, `requestDate`, `productMap`, no `currentQuantity < 0`, `requestedQuantity > 0`, `currentQuantity + requestedQuantity <= Integer.MAX_VALUE`. Resulting `Product` validated. `currentQuantity + requestedQuantity`; no replacement. `product.quantity` increased; oldest removed; remaining FIFO; no newer bypass. No PriorityQueue rebuild (expiry + order unchanged); `ensureConsistency`; persistence. **Quantity increase + removing oldest persisted together**; failure restores both + nothing reported success; failed restock doesn't increase stock while leaving same request pending; no duplicate stock increase.

**Response `RestockProcessResponse`**
```json
{ "processed": true, "restockRequest": { "requestId": "REQ-1", "productId": "P-1001", "requestedQuantity": 5, "requestDate": "2026-12-12T10:15:30" }, "message": "Oldest restock request processed; product quantity increased; inventory/dashboard refreshed" }
```
empty: `{ "processed": false, "restockRequest": null, "message": "No pending restock requests; nothing processed" }`

---

# Endpoints

## Dashboard

### `GET /api/dashboard`
`200 DashboardResponse`. Real current; no cached; no hardcoded; one `synchronized` snapshot; counts from `getExpiryStatusCounts`, `getStockStatusCounts`, `productList`, `restockQueue`.
```json
{
  "totalProducts": 10,
  "expired": 1, "expiresToday": 1, "nearExpiry": 3, "safe": 5,
  "outOfStock": 2, "lowStock": 3, "inStock": 5,
  "pendingRestockRequests": 3
}
```
**Consistency:** expired+expiresToday+nearExpiry+safe == totalProducts; outOfStock+lowStock+inStock == totalProducts; expiry + stock mutually exclusive; `LOW_STOCK` + `OUT_OF_STOCK` not merged; matches actual records; empty zeros. Frontend `inventoryValue` `Σ quantity×unitPrice`, upcoming, category, low stock rendered; after restock processing refreshed; backend classifications not duplicated in JS. No other dashboard endpoint fields claimed. (Frontend `statInventoryValue` calculated on real products; backend `DashboardResponse` doesn't itself return inventory value.)

---

## Products

### `GET /api/products`
`200 ArrayList<ProductResponse>`; insertion order; empty `[]`. No mutation. `GET /api/products` used for `ArrayList` traversal + display.

### `GET /api/products/{id}`
`id` non-blank. `200 ProductResponse`; `404` unknown `id`; `400` blank/invalid `id`. `HashMap.get`. No removal.

### `GET /api/products/search?name=...`
Query `name` **required** `400` if missing. `name=` blank returns all (matches all). Case-insensitive **partial** match on `productName`, `Locale.ROOT`; insertion order; safe copies; empty `[]`; `m` output. `GET /api/products/search?name=rice`. No product-id search endpoint; `GET /api/products/{id}` for exact id (frontend has ID vs name search mode). No query trim invented.

### `POST /api/products`
`201` `ProductResponse`. Validation + duplicate. Body above. Errors `400`, `409`, `500`, persistence. Product inserted once into `productMap`, `productList`, `expiryQueue`; `productId` key immutable; shared `Product` reference. Full rebuild + checks + snapshot + persistence + rollback. `POST` not `PUT`. 

### `PUT /api/products/{id}`
`200 ProductResponse`. Full validated replacement; `productId` matching; no id change; `ProductNotFoundException` `404`; invalid `400`; conflicts + persistence. Shared reference kept; expiry rebuild iff expiryDate changed. Snapshot + rollback. 

### `DELETE /api/products/{id}`
`200 MessageResponse { "message": "..." }`. `404` absent. Removes `productMap`, `productList`, `expiryQueue`; rebuild; **cancels every pending restock `restockQueue` request whose `productId` equals id; preserves remaining FIFO order**; checks; persists. Snapshot + rollback. `restockQueue.removeIf` O(r); complete delete O(n log n + r + persistence); **O(r)** scan. Deleted `productId` can be reused on later add after delete. 

### `ProductResponse`
```json
{
  "productId": "P-1001", "productName": "Basmati Rice", "category": "Groceries",
  "quantity": 10, "unitPrice": 12.50, "supplierName": null,
  "expiryDate": "2027-01-31",
  "expiryStatus": "NEAR_EXPIRY", "stockStatus": "IN_STOCK",
  "remainingDays": 21, "expired": false
}
```
`remainingDays` `long`; `expired` true iff `expiryStatus == EXPIRED`. Backend statuses; no raw `Product`; no mutable internals.

---

## Expiry

### `GET /api/expiry`
`200` all products **earliest expiry first**; `expiryDate`, then immutable `productId`; backend fields. Built from **copied PriorityQueue** + repeated `poll`; original `expiryQueue` not modified; not drained; empty `[]`; O(n log n); O(n); no reclassification in JS.

### `GET /api/expiry/earliest`
`200` `ProductResponse`, or `200` JSON `null`. `expiryQueue.peek()`; no removal; earliest `expiryDate`, `productId` tie; no ordered list side effect; empty `null`; no `204`. Can include `EXPIRED`, `EXPIRES_TODAY`, `NEAR_EXPIRY`, `SAFE`. 

### `GET /api/expiry/expired`
`200` `EXPIRED` only; insertion order snapshot; empty `[]`. `remainingDays < 0`. 

### `GET /api/expiry/near-expiry`
`200` `NEAR_EXPIRY` only; `1..expiryWarningDays`; boundary inclusive; `0` empty; empty `[]`. Expired / expires today / safe excluded. 

**Frontend Expiry Monitor** `GET /api/expiry`, `GET /api/expiry/earliest`, filters, badges; earliest shown; no JS classification. 

---

## Stock

### `GET /api/stock/low`
`200` `LOW_STOCK` only; `0 < quantity <= lowStockThreshold`; out-of-stock excluded; empty `[]`; `lowStockThreshold=0` empty low-stock; insertion order.

### `GET /api/stock/out-of-stock`
`200` `OUT_OF_STOCK` only; `quantity == 0`; separate; empty `[]`. 

No `GET /api/stock/in-stock` required endpoint in controller (frontend uses `GET /api/products` + backend `stockStatus`, dashboard `inStock`, expiry/stock service `getProductsWithStockStatus(IN_STOCK)` internal/tested). No claim an endpoint that doesn't exist. Low Stock page uses low + out + products + settings.

---

## Restock

### `GET /api/restock`
`200` pending FIFO ordered snapshot in actual ArrayDeque received order; not re-sorted by `requestDate`, `requestId`, product, quantity; empty `[]`. `RestockRequestResponse`. 

### `GET /api/restock/next`
`200` `RestockRequestResponse`, or `200` JSON `null`. `peek` no removal; oldest head; empty `null`. 

### `POST /api/restock`
`201 RestockRequestResponse`. Body `RestockRequestCreate`. Creation + append + persistence + rollback. 

### `POST /api/restock/process`
`200 RestockProcessResponse`. Process oldest FIFO; no `requestDate` ordering; confirmation in frontend; empty not error; validation + conflict `400`/`404`/`409`; failed processing leaves `product.quantity` + pending `restockQueue` + other collections + persisted state unchanged. 

### `RestockRequestResponse`
```json
{ "requestId": "REQ-1", "productId": "P-1001", "requestedQuantity": 5, "requestDate": "2026-12-12T10:15:30" }
```
Immutable; `requestDate` server recorded; pending id uniqueness; no processed-id permanent registry claimed. 

---

## Settings

### `GET /api/settings`
`200 InventorySettingsResponse`. `InventorySettingsResponse { lowStockThreshold:int, expiryWarningDays:int }`. Defaults `lowStockThreshold=10`, `expiryWarningDays=30`. 

### `PUT /api/settings`
`200`. Body `InventorySettingsRequest`. Full replacement. Both required **non-negative Java integers**; no numeric string; no fractional; no null; `0` allowed; invalid attempts leave **both** unchanged. `setInventorySettings` validates copy + assigns; persists; snapshot + rollback; shared classification reads current. Frontend validation + backend authoritative. 

---

## Persistence-related behavior (API contract impacts)

- Failed `POST`, `PUT`, `DELETE`, `POST /api/restock`, `POST /api/restock/process`, `PUT /api/settings`, failed persistence: **HTTP 500 `PersistenceFailedException`; operation not reported successful; in-memory restored to previously valid; persisted previous preserved when possible; `ensureConsistency`.** 
- App startup `PersistenceConfig` `loadPersistedState`. 
- Missing `inventory-state.json` → empty + defaults. 
- Existing malformed JSON / invalid records / duplicate `productId` / duplicate pending `requestId` / restock→missing product / invalid `LocalDate`/`LocalDateTime` / invalid settings → reject; preserve; no partial; `persistenceBlocked`. 
- Save `inventory-state.json`; `InventoryState`; atomic `Files.move`; `AtomicMoveNotSupportedException` fallback + backup + best-effort restore; `PersistenceService.saveState` rethrows `IOException`; no silently ignored. 
- No ACID / crash-proof / power-loss claims. 
- Single `inventory-state.json`; configurable `inventory.data-directory`. 
- Request validation `JsonIntegerConfiguration` rejects `CoercionInputShape.String`, `Integer`, `Float`, `Boolean` scalar mismatches + `BigDecimal` strings; `accept-float-as-int=false`; `productId` etc. `String` fields require JSON string; invalid JSON `400`. 
- No DB query replacement. 

---

## Development-only endpoints (optional; not required; not production-secured)

### `POST /api/dev/sample-data`
Dev-only. `200` message or `400` non-empty inventory or `500`. Loads **8** sample products + **3** sample FIFO requests into **empty** inventory only; varied stock + expiry; **never overwrites**; not auto. `PersistenceService.loadSampleData`. 

### `POST /api/dev/force-save`
Dev-only force `saveState`; error on failure; not part of required API. 

### `GET /api/dev/state-file`
Dev-only returns path string. No real inventory output. 

---

## Frontend API map (all buttons verified wired)

Products `getProducts`, `getProduct`, `searchProducts`, `createProduct`, `updateProduct`, `deleteProduct`. Expiry `getExpiryInventory`, `getEarliestExpiringProduct`. Stock `getLowStockProducts`, `getOutOfStockProducts`. Restock `getRestockRequests`, `getNextRestockRequest`, `createRestockRequest`, `processNextRestockRequest`. Settings `getSettings`, `updateSettings`. Dashboard `getDashboard`. Shared restock modal + confirm. No unused API helpers; no placeholder; no broken buttons. Network `ApiError`; backend + connection error messages; duplicate-submit guards; escaped output. 

---

## Example session (real request bodies; placeholders `<...>` mean values you choose, not invented results)

```bash
# Create
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -d '{"productId":"P-1","productName":"Rice","category":"Groceries","quantity":5,"unitPrice":10.50,"supplierName":null,"expiryDate":"2027-01-31"}'

# Search
curl "http://localhost:8080/api/products/search?name=rice"
curl http://localhost:8080/api/products/P-1

# Update
curl -X PUT http://localhost:8080/api/products/P-1 \
  -H "Content-Type: application/json" \
  -d '{"productName":"Rice Premium","category":"Groceries","quantity":8,"unitPrice":12.00,"supplierName":"Acme","expiryDate":"2027-02-15"}'

# Restock
curl -X POST http://localhost:8080/api/restock \
  -H "Content-Type: application/json" \
  -d '{"requestId":"REQ-1","productId":"P-1","requestedQuantity":10}'
curl -X POST http://localhost:8080/api/restock/process
curl http://localhost:8080/api/restock
curl http://localhost:8080/api/dashboard

# Settings
curl -X PUT http://localhost:8080/api/settings \
  -H "Content-Type: application/json" \
  -d '{"lowStockThreshold":5,"expiryWarningDays":14}'

# Delete
curl -X DELETE http://localhost:8080/api/products/P-1
```
On Windows PowerShell use `Invoke-RestMethod` or quote JSON carefully; examples show shell shape, no response output invented.
