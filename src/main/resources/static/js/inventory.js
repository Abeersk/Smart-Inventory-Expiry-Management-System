/**
 * Inventory page: read-only traversal view of every product with live
 * client-side filtering, sorting and pagination. Status values are still
 * classified by the backend.
 */

import { api } from './api.js';
import {
    qs,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    expiryBadge,
    stockBadge,
    emptyStateRow,
    loadingRow,
    showToast
} from './ui.js';

const DEFAULT_PAGE_SIZE = 10;

let allProducts = [];
let currentPage = 1;
let pageSize = DEFAULT_PAGE_SIZE;

function populateCategoryFilter() {
    const select = qs('#inventoryCategoryFilter');
    const selected = select.value;
    const categories = Array.from(new Set(
        allProducts.map((product) => (product.category || '').trim()).filter(Boolean)
    )).sort((left, right) => left.localeCompare(right));

    select.innerHTML = '<option value="">All categories</option>' + categories.map((category) =>
        `<option value="${escapeHtml(category)}">${escapeHtml(category)}</option>`
    ).join('');

    select.value = categories.includes(selected) ? selected : '';
}

function sortProducts(products) {
    const [field, direction] = qs('#inventorySort').value.split('-');
    const factor = direction === 'desc' ? -1 : 1;

    const comparators = {
        name: (left, right) => left.productName.localeCompare(right.productName, undefined, { sensitivity: 'base' }),
        quantity: (left, right) => Number(left.quantity) - Number(right.quantity),
        price: (left, right) => Number(left.unitPrice) - Number(right.unitPrice),
        expiry: (left, right) => String(left.expiryDate).localeCompare(String(right.expiryDate))
    };
    const compare = comparators[field] || comparators.name;

    return [...products].sort((left, right) =>
        factor * compare(left, right) || left.productId.localeCompare(right.productId)
    );
}

function updatePagination(total, startIndex, visibleCount) {
    const totalPages = Math.max(1, Math.ceil(total / pageSize));
    const info = qs('#inventoryPaginationInfo');
    const label = qs('#inventoryPageLabel');
    const previousButton = qs('#inventoryPrevPage');
    const nextButton = qs('#inventoryNextPage');

    if (total === 0) {
        info.textContent = 'No products to display.';
    } else {
        const first = startIndex + 1;
        const last = startIndex + visibleCount;
        info.textContent = `Showing ${formatNumber(first)}–${formatNumber(last)} of ${formatNumber(total)} product${total === 1 ? '' : 's'}.`;
    }

    label.textContent = `Page ${currentPage} of ${totalPages}`;
    previousButton.disabled = currentPage <= 1;
    nextButton.disabled = currentPage >= totalPages;
}

function renderInventory() {
    const term = qs('#inventorySearch').value.trim().toLowerCase();
    const category = qs('#inventoryCategoryFilter').value;
    const stockStatus = qs('#inventoryStockFilter').value;
    const expiryStatus = qs('#inventoryExpiryFilter').value;

    const filtered = allProducts.filter((product) => {
        const matchesTerm = !term || [product.productId, product.productName, product.category, product.supplierName]
            .filter(Boolean)
            .some((value) => String(value).toLowerCase().includes(term));
        const matchesCategory = !category || product.category === category;
        const matchesStock = !stockStatus || product.stockStatus === stockStatus;
        const matchesExpiry = !expiryStatus || product.expiryStatus === expiryStatus;
        return matchesTerm && matchesCategory && matchesStock && matchesExpiry;
    });

    const sorted = sortProducts(filtered);
    const totalPages = Math.max(1, Math.ceil(sorted.length / pageSize));
    currentPage = Math.min(Math.max(currentPage, 1), totalPages);
    const startIndex = (currentPage - 1) * pageSize;
    const pageItems = sorted.slice(startIndex, startIndex + pageSize);

    const filtersActive = Boolean(term || category || stockStatus || expiryStatus);
    qs('#inventoryTableSubtitle').textContent = filtersActive
        ? `${formatNumber(sorted.length)} of ${formatNumber(allProducts.length)} products match the active filters.`
        : `${formatNumber(allProducts.length)} product${allProducts.length === 1 ? '' : 's'} in the live inventory.`;

    const body = qs('#inventoryTableBody');
    if (pageItems.length === 0) {
        body.innerHTML = allProducts.length === 0
            ? emptyStateRow(10, 'No inventory yet', 'Add products from Product Management to populate the table.', 'bi-boxes')
            : emptyStateRow(10, 'No matching products', 'Adjust the search text or filters to see more results.', 'bi-funnel');
        updatePagination(sorted.length, startIndex, 0);
        return;
    }

    body.innerHTML = pageItems.map((product) => {
        const value = (Number(product.quantity) || 0) * (Number(product.unitPrice) || 0);
        return `
            <tr>
                <td class="mono" data-label="Product ID">${escapeHtml(product.productId)}</td>
                <td class="cell-title" data-label="Product">${escapeHtml(product.productName)}</td>
                <td data-label="Category">${escapeHtml(product.category)}</td>
                <td class="text-end" data-label="Quantity">${formatNumber(product.quantity)}</td>
                <td class="text-end" data-label="Unit Price">${formatCurrency(product.unitPrice)}</td>
                <td class="text-end" data-label="Value">${formatCurrency(value)}</td>
                <td data-label="Supplier">${escapeHtml(product.supplierName || '—')}</td>
                <td data-label="Expiry">${formatDate(product.expiryDate)}</td>
                <td data-label="Expiry Status">${expiryBadge(product.expiryStatus)}</td>
                <td data-label="Stock Status">${stockBadge(product.stockStatus)}</td>
            </tr>`;
    }).join('');

    updatePagination(sorted.length, startIndex, pageItems.length);
}

async function load() {
    const page = qs('#page-inventory');
    page.setAttribute('aria-busy', 'true');
    qs('#inventoryTableBody').innerHTML = loadingRow(10, 'Loading inventory…');

    try {
        allProducts = await api.getProducts();
        currentPage = 1;
        populateCategoryFilter();

        const totalUnits = allProducts.reduce((total, product) => total + (Number(product.quantity) || 0), 0);
        const totalValue = allProducts.reduce((total, product) =>
            total + (Number(product.quantity) || 0) * (Number(product.unitPrice) || 0), 0);

        qs('#inventoryTotalProducts').textContent = formatNumber(allProducts.length);
        qs('#inventoryTotalUnits').textContent = formatNumber(totalUnits);
        qs('#inventoryTotalValue').textContent = formatCurrency(totalValue);

        renderInventory();
    } catch (error) {
        qs('#inventoryTableSubtitle').textContent = 'Inventory could not be loaded.';
        qs('#inventoryTableBody').innerHTML = emptyStateRow(10, 'Unable to load inventory', error.message, 'bi-wifi-off');
        qs('#inventoryPaginationInfo').textContent = 'Inventory unavailable.';
        qs('#inventoryPageLabel').textContent = 'Page 1 of 1';
        qs('#inventoryPrevPage').disabled = true;
        qs('#inventoryNextPage').disabled = true;
        showToast(error.message, 'danger', 'Inventory unavailable');
    } finally {
        page.removeAttribute('aria-busy');
    }
}

function applyFilters() {
    currentPage = 1;
    renderInventory();
}

function resetFilters() {
    qs('#inventorySearch').value = '';
    qs('#inventoryCategoryFilter').value = '';
    qs('#inventoryStockFilter').value = '';
    qs('#inventoryExpiryFilter').value = '';
    qs('#inventorySort').value = 'name-asc';
    qs('#inventoryPageSize').value = String(DEFAULT_PAGE_SIZE);
    pageSize = DEFAULT_PAGE_SIZE;
    currentPage = 1;
    renderInventory();
}

export const InventoryPage = {
    init() {
        qs('#inventorySearch').addEventListener('input', applyFilters);
        qs('#inventoryCategoryFilter').addEventListener('change', applyFilters);
        qs('#inventoryStockFilter').addEventListener('change', applyFilters);
        qs('#inventoryExpiryFilter').addEventListener('change', applyFilters);

        qs('#inventorySort').addEventListener('change', applyFilters);
        qs('#inventoryPageSize').addEventListener('change', () => {
            pageSize = Number(qs('#inventoryPageSize').value) || DEFAULT_PAGE_SIZE;
            currentPage = 1;
            renderInventory();
        });

        qs('#inventoryPrevPage').addEventListener('click', () => {
            if (currentPage > 1) {
                currentPage -= 1;
                renderInventory();
            }
        });
        qs('#inventoryNextPage').addEventListener('click', () => {
            currentPage += 1;
            renderInventory();
        });

        qs('#inventoryResetFilters').addEventListener('click', resetFilters);
        qs('#inventoryRefresh').addEventListener('click', load);
    },

    load
};
