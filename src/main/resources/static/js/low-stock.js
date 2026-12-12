/**
 * Low Stock page: separate out-of-stock and low-stock views, with a direct
 * action that opens the shared restock request form.
 */

import { api } from './api.js';
import { openRestockModal } from './restock-modal.js';
import {
    qs,
    escapeHtml,
    formatNumber,
    formatDate,
    expiryBadge,
    emptyStateRow,
    loadingRow,
    showToast
} from './ui.js';

function renderStockTable(bodySelector, products, emptyTitle, emptyText) {
    const body = qs(bodySelector);

    if (products.length === 0) {
        body.innerHTML = emptyStateRow(6, emptyTitle, emptyText, 'bi-check2-circle');
        return;
    }

    body.innerHTML = products.map((product) => `
        <tr>
            <td>
                <div class="cell-title">${escapeHtml(product.productName)}</div>
                <div class="cell-muted mono">${escapeHtml(product.productId)}</div>
            </td>
            <td class="hide-sm">${escapeHtml(product.category)}</td>
            <td class="text-end">${formatNumber(product.quantity)}</td>
            <td class="hide-sm">${formatDate(product.expiryDate)}</td>
            <td>${expiryBadge(product.expiryStatus)}</td>
            <td class="text-end">
                <button type="button" class="btn btn-sm btn-primary" data-restock-product="${escapeHtml(product.productId)}">
                    <i class="bi bi-arrow-repeat" aria-hidden="true"></i> Restock
                </button>
            </td>
        </tr>`).join('');
}

async function load() {
    const page = qs('#page-low-stock');
    page.setAttribute('aria-busy', 'true');
    qs('#outOfStockBody').innerHTML = loadingRow(6, 'Loading out-of-stock products…');
    qs('#lowStockBody').innerHTML = loadingRow(6, 'Loading low-stock products…');

    try {
        const [lowStock, outOfStock, settings] = await Promise.all([
            api.getLowStockProducts(),
            api.getOutOfStockProducts(),
            api.getSettings()
        ]);

        qs('#lowStockStatOut').textContent = formatNumber(outOfStock.length);
        qs('#lowStockStatLow').textContent = formatNumber(lowStock.length);
        qs('#lowStockStatThreshold').textContent = formatNumber(settings.lowStockThreshold);

        renderStockTable(
            '#outOfStockBody',
            outOfStock,
            'No products are out of stock',
            'Every tracked product currently has at least one unit available.'
        );
        renderStockTable(
            '#lowStockBody',
            lowStock,
            'No products are low on stock',
            'No product quantity is at or below the configured threshold.'
        );
    } catch (error) {
        qs('#outOfStockBody').innerHTML = emptyStateRow(6, 'Unable to load stock', error.message, 'bi-wifi-off');
        qs('#lowStockBody').innerHTML = emptyStateRow(6, 'Unable to load stock', error.message, 'bi-wifi-off');
        showToast(error.message, 'danger', 'Stock monitor unavailable');
    } finally {
        page.removeAttribute('aria-busy');
    }
}

function handleRestockClick(event) {
    const button = event.target.closest('button[data-restock-product]');
    if (!button) {
        return;
    }
    openRestockModal({
        productId: button.dataset.restockProduct,
        onCreated: load
    });
}

export const LowStockPage = {
    init() {
        qs('#lowStockRefresh').addEventListener('click', load);
        qs('#outOfStockBody').addEventListener('click', handleRestockClick);
        qs('#lowStockBody').addEventListener('click', handleRestockClick);
    },

    load
};
