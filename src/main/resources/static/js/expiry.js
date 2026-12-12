/**
 * Expiry Monitor: backend-classified expiry statuses, earliest-expiry
 * highlight from the priority queue, and client-side status filtering.
 */

import { api } from './api.js';
import {
    qs,
    qsa,
    escapeHtml,
    formatNumber,
    formatDate,
    formatRemainingDays,
    expiryBadge,
    emptyStateRow,
    emptyBlock,
    loadingRow,
    showToast
} from './ui.js';

let allExpiry = [];
let activeFilter = 'ALL';

const FILTER_EMPTY = {
    ALL: ['No products yet', 'Add a product to start monitoring expiry dates.'],
    EXPIRED: ['No expired products', 'No product has passed its expiry date.'],
    EXPIRES_TODAY: ['Nothing expires today', 'No product expires on the current date.'],
    NEAR_EXPIRY: ['No near-expiry products', 'No product is inside the configured warning window.'],
    SAFE: ['No safe products', 'No product is beyond the configured warning window.']
};

/** Visual urgency comes from the backend status, never from client date math. */
function urgencyClass(status) {
    if (status === 'EXPIRED') {
        return 'expiry-row-expired';
    }
    if (status === 'EXPIRES_TODAY') {
        return 'expiry-row-today';
    }
    if (status === 'NEAR_EXPIRY') {
        return 'expiry-row-near';
    }
    return '';
}

function renderEarliest(product) {
    const panel = qs('#earliestExpiryPanel');

    if (!product) {
        panel.innerHTML = `<div class="card-body">${emptyBlock(
            'No products in inventory',
            'The priority queue is empty, so there is no earliest expiry to show.',
            'bi-calendar-check'
        )}</div>`;
        return;
    }

    panel.innerHTML = `
        <div class="card-body">
            <div class="earliest-layout">
                <div>
                    <p class="earliest-label">Earliest expiring product</p>
                    <p class="earliest-product">
                        ${escapeHtml(product.productName)}
                        <span class="ms-1">${expiryBadge(product.expiryStatus)}</span>
                    </p>
                    <div class="earliest-meta">
                        <span><i class="bi bi-upc" aria-hidden="true"></i> ${escapeHtml(product.productId)}</span>
                        <span><i class="bi bi-tag" aria-hidden="true"></i> ${escapeHtml(product.category)}</span>
                        <span><i class="bi bi-calendar3" aria-hidden="true"></i> ${formatDate(product.expiryDate)}</span>
                        <span><i class="bi bi-hourglass-split" aria-hidden="true"></i> ${escapeHtml(formatRemainingDays(product.remainingDays))}</span>
                        <span><i class="bi bi-boxes" aria-hidden="true"></i> ${formatNumber(product.quantity)} units</span>
                    </div>
                </div>
                <a class="btn btn-outline-primary btn-sm" href="#/products">Manage products</a>
            </div>
        </div>`;
}

function renderExpiry() {
    const filtered = activeFilter === 'ALL'
        ? allExpiry
        : allExpiry.filter((product) => product.expiryStatus === activeFilter);

    qsa('#expiryFilters [data-expiry-filter]').forEach((button) => {
        const isActive = button.dataset.expiryFilter === activeFilter;
        button.classList.toggle('active', isActive);
        button.setAttribute('aria-pressed', String(isActive));
    });

    const body = qs('#expiryTableBody');
    if (filtered.length === 0) {
        const [title, text] = FILTER_EMPTY[activeFilter] || FILTER_EMPTY.ALL;
        body.innerHTML = emptyStateRow(6, title, text, 'bi-calendar-check');
        return;
    }

    body.innerHTML = filtered.map((product) => `
        <tr class="${urgencyClass(product.expiryStatus)}">
            <td>
                <div class="cell-title">${escapeHtml(product.productName)}</div>
                <div class="cell-muted mono">${escapeHtml(product.productId)}</div>
            </td>
            <td class="hide-sm">${escapeHtml(product.category)}</td>
            <td class="text-end hide-sm">${formatNumber(product.quantity)}</td>
            <td>${formatDate(product.expiryDate)}</td>
            <td class="hide-sm">${escapeHtml(formatRemainingDays(product.remainingDays))}</td>
            <td>${expiryBadge(product.expiryStatus)}</td>
        </tr>`).join('');
}

async function load() {
    const page = qs('#page-expiry');
    page.setAttribute('aria-busy', 'true');
    qs('#earliestExpiryPanel').innerHTML = '<div class="card-body"><div class="loading-block"><span class="spinner-border spinner-border-sm" aria-hidden="true"></span> Loading earliest expiry…</div></div>';
    qs('#expiryTableBody').innerHTML = loadingRow(6, 'Loading expiries…');

    try {
        const [dashboard, expiry, earliest] = await Promise.all([
            api.getDashboard(),
            api.getExpiryInventory(),
            api.getEarliestExpiringProduct()
        ]);

        qs('#expiryStatExpired').textContent = formatNumber(dashboard.expired);
        qs('#expiryStatToday').textContent = formatNumber(dashboard.expiresToday);
        qs('#expiryStatNear').textContent = formatNumber(dashboard.nearExpiry);
        qs('#expiryStatSafe').textContent = formatNumber(dashboard.safe);

        allExpiry = expiry;
        renderEarliest(earliest);
        renderExpiry();
    } catch (error) {
        qs('#earliestExpiryPanel').innerHTML = `<div class="card-body">${emptyBlock('Unable to load earliest expiry', error.message, 'bi-wifi-off')}</div>`;
        qs('#expiryTableBody').innerHTML = emptyStateRow(6, 'Unable to load expiries', error.message, 'bi-wifi-off');
        showToast(error.message, 'danger', 'Expiry monitor unavailable');
    } finally {
        page.removeAttribute('aria-busy');
    }
}

export const ExpiryPage = {
    init() {
        qs('#expiryRefresh').addEventListener('click', load);
        qs('#expiryFilters').addEventListener('click', (event) => {
            const button = event.target.closest('button[data-expiry-filter]');
            if (!button) {
                return;
            }
            activeFilter = button.dataset.expiryFilter;
            renderExpiry();
        });
    },

    load
};
