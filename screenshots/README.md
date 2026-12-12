# Screenshots

This folder holds screenshots of the **running application**, captured from the real Spring Boot server with a real
JSON-persisted inventory. No image is mocked, edited, stitched together or generated from design tools.

## Genuine captures included

All five captures below were produced by driving the actual application in headless Google Chrome (Playwright,
`1440 × 950` viewport, full-page screenshots) against a **separate temporary demonstration data directory**
(`-Dinventory.data-directory=<temp dir>`), so no developer inventory data was created inside the project.

| File | What it shows | Why it is evidence |
| --- | --- | --- |
| `01-dashboard.png` | Dashboard with 10 real products: `totalProducts=10`, `expired=2`, `expiresToday=1`, `nearExpiry=4`, `safe=3`, `outOfStock=1`, `lowStock=4`, `inStock=5`, `pendingRestockRequests=3`, inventory value `Rs 89,263.00`, upcoming expiries, category breakdown and low-stock overview. | Counts add up (`2+1+4+3 = 10` expiry, `1+4+5 = 10` stock) and match the product rows listed further down the page and on the Inventory page. |
| `02-product-form-validation.png` | "Add Product" modal after submitting invalid input: missing Product ID, missing Product Name, negative quantity, negative price. | Real client + server validation messages (`Product ID is required.`, `Enter a non-negative whole number.`, `Enter a non-negative price.`) and the form-level warning toast. |
| `03-inventory-search.png` | Inventory page with the name search `milk` applied: `1 of 10 products match the active filters`, row `P-1003 · Milk Pack 1L`. | Search, filters, sorting and pagination run on live `GET /api/products` data. |
| `04-expiry-monitor.png` | Expiry Monitor ordered by earliest expiry: `EXPIRED 2`, `EXPIRES TODAY 1`, `NEAR EXPIRY 4`, `SAFE 3`; earliest expiring product `Yogurt 500g` (3 days overdue); ordered rows with "3 days overdue / Today / 1 day / 4 days ..." and backend status badges. | Ordering and statuses come from the `PriorityQueue`-backed backend; the page performs no classification in JavaScript. |
| `05-restock-fifo.png` | Restock Requests after processing the oldest request: success toast, `PENDING REQUESTS 2`, next request `REQ-2002`, remaining queue `REQ-2002` → `REQ-2003` in received order. | Proves FIFO processing: the first request (`REQ-2001`) was processed and removed, and the next arrival became the head. |

## Manual screenshot checklist (for the final report / demo)

Recapture these manually if the front end changes. Capture the **real** application only.

- [ ] **Dashboard** (`#/dashboard`) showing non-zero statistics, upcoming expiries, category chart and low-stock overview.
- [ ] **Product form validation** (`#/products` → Add Product) showing error messages for invalid input.
- [ ] **Inventory table** (`#/inventory`) showing real records plus a search/filter/sort result.
- [ ] **Expiry monitor** (`#/expiry`) showing earliest-expiry ordering and `EXPIRED` / `EXPIRES TODAY` / `NEAR EXPIRY` / `SAFE` badges.
- [ ] **Restock FIFO** (`#/restock`) showing pending requests in received order and the result of processing the oldest one.

## Rules for this folder

- Never commit a fabricated, edited, mock or "representative" image.
- Screenshots must not be used to claim behaviour that the code does not implement.
- Do not capture real supplier or personal data.
- Freeze the code first, then capture, so the report and the screenshots describe the same build.
