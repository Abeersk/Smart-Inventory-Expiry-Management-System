/**
 * About Project page. General project information is static; the Educational
 * Data Structures Demonstration section renders REAL live inventory through
 * each required structure (nothing fabricated) and offers read-only lookups.
 */

import { api } from './api.js';
import {
    qs,
    escapeHtml,
    formatNumber,
    formatDate,
    formatRemainingDays,
    expiryBadge,
    emptyStateRow,
    showToast
} from './ui.js';

let loadToken = 0;

/* --------------------------- renderers --------------------------- */

function renderHashMap(products) {
    const body = qs('#dsHashMapBody');
    if (products.length === 0) {
        body.innerHTML = '<tr><td colspan="2" class="table-empty">No entries. Add a product to see key → value mappings.</td></tr>';
        return;
    }

    body.innerHTML = products.map((product) => `
        <tr>
            <td class="mono"><strong>${escapeHtml(product.productId)}</strong></td>
            <td>
                <div class="cell-title">${escapeHtml(product.productName)}</div>
                <div class="cell-muted">${escapeHtml(product.category)} · qty ${formatNumber(product.quantity)}
                    · expiry ${formatDate(product.expiryDate)}</div>
            </td>
        </tr>`).join('');
}

function renderArrayList(products) {
    const body = qs('#dsArrayListBody');
    if (products.length === 0) {
        body.innerHTML = emptyStateRow(4, 'No products yet', 'Add a product to see list insertion order.', 'bi-list-ol');
        return;
    }

    body.innerHTML = products.map((product, index) => `
        <tr>
            <td class="mono">${index}</td>
            <td class="mono">${escapeHtml(product.productId)}</td>
            <td class="cell-title">${escapeHtml(product.productName)}</td>
            <td class="hide-sm">${escapeHtml(product.category)}</td>
        </tr>`).join('');
}

function renderPriorityQueue(orderedProducts) {
    const body = qs('#dsPriorityQueueBody');
    if (orderedProducts.length === 0) {
        body.innerHTML = emptyStateRow(5, 'No products yet', 'Add products to see earliest-expiry ordering.', 'bi-hourglass-split');
        return;
    }

    body.innerHTML = orderedProducts.map((product, index) => `
        <tr class="${index === 0 ? 'next-request-row' : ''}">
            <td class="mono">${index + 1}${index === 0 ? ' · root' : ''}</td>
            <td>
                <div class="cell-title">${escapeHtml(product.productName)}</div>
                <div class="cell-muted mono">${escapeHtml(product.productId)}</div>
            </td>
            <td>${formatDate(product.expiryDate)}</td>
            <td class="hide-sm">${escapeHtml(formatRemainingDays(product.remainingDays))}</td>
            <td>${expiryBadge(product.expiryStatus)}</td>
        </tr>`).join('');
}

function renderArrayDeque(requests) {
    const body = qs('#dsArrayDequeBody');
    if (requests.length === 0) {
        body.innerHTML = emptyStateRow(5, 'Queue empty', 'Create restock requests to see FIFO order.', 'bi-arrow-repeat');
        return;
    }

    body.innerHTML = requests.map((request, index) => {
        const role = index === 0
            ? 'head → next poll'
            : index === requests.length - 1
                ? 'tail → next offer'
                : 'waiting';
        return `
            <tr class="${index === 0 ? 'next-request-row' : ''}">
                <td class="mono">${index + 1}</td>
                <td class="mono">${escapeHtml(request.requestId)}</td>
                <td class="cell-title">${escapeHtml(request.productId)}</td>
                <td class="text-end">${formatNumber(request.requestedQuantity)}</td>
                <td class="hide-sm cell-muted">${escapeHtml(role)}</td>
            </tr>`;
    }).join('');
}

/* --------------------------- interactive lookups (read-only) --------------------------- */

async function lookupByProductId(event) {
    event.preventDefault();
    const input = qs('#dsHashMapLookupId');
    const result = qs('#dsHashMapLookupResult');
    const productId = input.value.trim();
    if (!productId) {
        return;
    }

    result.textContent = 'Looking up…';
    try {
        const product = await api.getProduct(productId);
        result.textContent = '';
        result.innerHTML = `Found key <code>${escapeHtml(product.productId)}</code> in average O(1):
            <strong>${escapeHtml(product.productName)}</strong>, ${escapeHtml(product.category)},
            quantity ${formatNumber(product.quantity)}, expiry ${formatDate(product.expiryDate)}.`;
    } catch (error) {
        if (error.status === 404) {
            result.innerHTML = `Key <code>${escapeHtml(productId)}</code> not found; HashMap.get returns <code>null</code>.`;
        } else {
            result.textContent = `Lookup failed: ${error.message}`;
            showToast(error.message, 'danger', 'Lookup failed');
        }
    }
}

async function lookupByName(event) {
    event.preventDefault();
    const input = qs('#dsArrayListSearchName');
    const result = qs('#dsArrayListSearchResult');
    const query = input.value.trim();
    if (!query) {
        return;
    }

    result.textContent = 'Scanning list…';
    try {
        const matches = await api.searchProducts(query);
        if (matches.length === 0) {
            result.innerHTML = `No match. A linear scan checked every stored name before returning an empty list.
                Query <code>${escapeHtml(query)}</code>.`;
            return;
        }
        result.innerHTML = `Linear scan returned ${formatNumber(matches.length)} match${matches.length === 1 ? '' : 'es'}:
            ${matches.slice(0, 5).map((product) =>
        `<strong>${escapeHtml(product.productName)}</strong> (<span class="mono">${escapeHtml(product.productId)}</span>)`)
        .join(', ')}${matches.length > 5 ? ' …' : ''}`;
    } catch (error) {
        result.textContent = `Search failed: ${error.message}`;
        showToast(error.message, 'danger', 'Search failed');
    }
}

async function peekEarliest() {
    const result = qs('#dsPriorityQueuePeekResult');
    result.textContent = 'Peeking…';
    try {
        const earliest = await api.getEarliestExpiringProduct();
        if (earliest === null) {
            result.textContent = 'Queue empty; peek returns null; nothing was removed.';
            return;
        }
        result.innerHTML = `Root holds <strong>${escapeHtml(earliest.productName)}</strong>
            (<span class="mono">${escapeHtml(earliest.productId)}</span>),
            earliest expiry ${formatDate(earliest.expiryDate)};
            peek returned O(1) root reference; <em>nothing was removed</em>.`;
    } catch (error) {
        result.textContent = `Peek failed: ${error.message}`;
        showToast(error.message, 'danger', 'Peek failed');
    }
}

/* --------------------------- page lifecycle --------------------------- */

async function load() {
    const token = ++loadToken;
    const section = qs('#dataStructuresDemo');
    if (!section) {
        return;
    }
    section.setAttribute('aria-busy', 'true');

    try {
        const [products, expiryOrdered, restockRequests] = await Promise.all([
            api.getProducts(),          // ArrayList traversal + shared records
            api.getExpiryInventory(),   // PriorityQueue copy + repeated poll
            api.getRestockRequests()    // ArrayDeque FIFO snapshot
        ]);

        if (token !== loadToken) {
            return;
        }

        renderHashMap(products);
        renderArrayList(products);
        renderPriorityQueue(expiryOrdered);
        renderArrayDeque(restockRequests);
    } catch (error) {
        if (token !== loadToken) {
            return;
        }
        const message = `<tr><td colspan="4" class="table-empty">${escapeHtml(error.message)}</td></tr>`;
        const message5 = `<tr><td colspan="5" class="table-empty">${escapeHtml(error.message)}</td></tr>`;
        const message2 = `<tr><td colspan="2" class="table-empty">${escapeHtml(error.message)}</td></tr>`;
        qs('#dsHashMapBody').innerHTML = message2;
        qs('#dsArrayListBody').innerHTML = message;
        qs('#dsPriorityQueueBody').innerHTML = message5;
        qs('#dsArrayDequeBody').innerHTML = message5;
        showToast(error.message, 'danger', 'Demonstration unavailable');
    } finally {
        if (token === loadToken) {
            section.removeAttribute('aria-busy');
        }
    }
}

export const AboutPage = {
    init() {
        qs('#dsHashMapLookupForm')?.addEventListener('submit', lookupByProductId);
        qs('#dsArrayListSearchForm')?.addEventListener('submit', lookupByName);
        qs('#dsPriorityQueuePeek')?.addEventListener('click', peekEarliest);
        qs('#dsDemoRefresh')?.addEventListener('click', load);
    },

    load
};