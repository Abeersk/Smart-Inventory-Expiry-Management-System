/**
 * Dashboard page: summary statistics, upcoming expiries, category chart and
 * low-stock overview. Every value comes from the REST API.
 */

import { api } from './api.js';
import {
    qs,
    escapeHtml,
    formatNumber,
    formatCurrency,
    formatDate,
    formatRemainingDays,
    expiryBadge,
    stockBadge,
    emptyStateRow,
    emptyBlock,
    loadingRow,
    showToast
} from './ui.js';

let loadToken = 0;

function setStat(id, value) {
    const element = qs(`#${id}`);
    if (element) {
        element.textContent = value;
    }
}

function renderUpcomingExpiries(products) {
    const body = qs('#upcomingExpiryBody');
    const upcoming = products.filter((product) => product.expiryStatus !== 'EXPIRED').slice(0, 6);

    if (upcoming.length === 0) {
        body.innerHTML = emptyStateRow(
            5,
            'No upcoming expiries',
            'No non-expired products are currently tracked.',
            'bi-calendar-check'
        );
        return;
    }

    body.innerHTML = upcoming.map((product) => `
        <tr>
            <td>
                <div class="cell-title">${escapeHtml(product.productName)}</div>
                <div class="cell-muted mono">${escapeHtml(product.productId)}</div>
            </td>
            <td class="hide-sm">${escapeHtml(product.category)}</td>
            <td>${formatDate(product.expiryDate)}</td>
            <td class="hide-sm">${escapeHtml(formatRemainingDays(product.remainingDays))}</td>
            <td>${expiryBadge(product.expiryStatus)}</td>
        </tr>`).join('');
}

function renderCategoryChart(products) {
    const container = qs('#categoryChart');
    const groups = new Map();

    for (const product of products) {
        const category = (product.category || 'Uncategorized').trim() || 'Uncategorized';
        const current = groups.get(category) || { count: 0, value: 0 };
        current.count += 1;
        current.value += (Number(product.quantity) || 0) * (Number(product.unitPrice) || 0);
        groups.set(category, current);
    }

    if (groups.size === 0) {
        container.innerHTML = emptyBlock(
            'No categories yet',
            'Add a product to see the real category breakdown.',
            'bi-bar-chart'
        );
        return;
    }

    const categories = Array.from(groups.entries())
        .sort((left, right) => right[1].count - left[1].count || left[0].localeCompare(right[0]));
    const maxCount = Math.max(...categories.map(([, data]) => data.count));

    container.innerHTML = `<div class="category-chart">${categories.map(([name, data], index) => {
        const width = Math.max(6, Math.round((data.count / maxCount) * 100));
        const label = `${name}: ${data.count} product${data.count === 1 ? '' : 's'}, ${formatCurrency(data.value)} inventory value`;
        return `
            <div class="category-row">
                <div class="category-row-head">
                    <span class="category-name">${escapeHtml(name)}</span>
                    <span class="category-count">${formatNumber(data.count)} ${data.count === 1 ? 'product' : 'products'}</span>
                </div>
                <div class="chart-track" role="img" aria-label="${escapeHtml(label)}">
                    <div class="chart-fill chart-fill-${(index % 6) + 1}" style="width:${width}%"></div>
                </div>
                <div class="category-value">${formatCurrency(data.value)} inventory value</div>
            </div>`;
    }).join('')}</div>`;
}

function renderLowStockOverview(outOfStock, lowStock) {
    const body = qs('#lowStockOverviewBody');
    const combined = [
        ...outOfStock.map((product) => ({ product, rank: 0 })),
        ...lowStock.map((product) => ({ product, rank: 1 }))
    ].sort((left, right) =>
        left.rank - right.rank ||
        left.product.quantity - right.product.quantity ||
        left.product.productName.localeCompare(right.product.productName)
    ).slice(0, 6);

    if (combined.length === 0) {
        body.innerHTML = emptyStateRow(
            5,
            'Stock levels are healthy',
            'No product is out of stock or at the low-stock threshold.',
            'bi-check2-circle'
        );
        return;
    }

    body.innerHTML = combined.map(({ product }) => `
        <tr>
            <td>
                <div class="cell-title">${escapeHtml(product.productName)}</div>
                <div class="cell-muted mono">${escapeHtml(product.productId)}</div>
            </td>
            <td class="hide-sm">${escapeHtml(product.category)}</td>
            <td>${formatNumber(product.quantity)}</td>
            <td class="hide-sm">${formatDate(product.expiryDate)}</td>
            <td>${stockBadge(product.stockStatus)}</td>
        </tr>`).join('');
}

export const DashboardPage = {
    init() {
        qs('#dashboardRefresh').addEventListener('click', () => this.load());
    },

    async load() {
        const token = ++loadToken;
        const page = qs('#page-dashboard');
        page.setAttribute('aria-busy', 'true');

        ['statTotalProducts', 'statInventoryValue', 'statExpired', 'statNearExpiry',
            'statLowStock', 'statOutOfStock', 'statPendingRestocks'].forEach((id) => setStat(id, '—'));
        qs('#upcomingExpiryBody').innerHTML = loadingRow(5, 'Loading expiries…');
        qs('#lowStockOverviewBody').innerHTML = loadingRow(5, 'Loading stock levels…');
        qs('#categoryChart').innerHTML = '<div class="loading-block"><span class="spinner-border spinner-border-sm" aria-hidden="true"></span> Loading chart…</div>';

        try {
            const [dashboard, products, expiry, lowStock, outOfStock] = await Promise.all([
                api.getDashboard(),
                api.getProducts(),
                api.getExpiryInventory(),
                api.getLowStockProducts(),
                api.getOutOfStockProducts()
            ]);

            if (token !== loadToken) {
                return;
            }

            setStat('statTotalProducts', formatNumber(dashboard.totalProducts));
            setStat('statInventoryValue', formatCurrency(
                products.reduce((total, product) =>
                    total + (Number(product.quantity) || 0) * (Number(product.unitPrice) || 0), 0)
            ));
            setStat('statExpired', formatNumber(dashboard.expired));
            setStat('statNearExpiry', formatNumber(dashboard.nearExpiry));
            setStat('statLowStock', formatNumber(dashboard.lowStock));
            setStat('statOutOfStock', formatNumber(dashboard.outOfStock));
            setStat('statPendingRestocks', formatNumber(dashboard.pendingRestockRequests));

            renderUpcomingExpiries(expiry);
            renderCategoryChart(products);
            renderLowStockOverview(outOfStock, lowStock);
        } catch (error) {
            if (token !== loadToken) {
                return;
            }
            showToast(error.message, 'danger', 'Dashboard unavailable');
            qs('#upcomingExpiryBody').innerHTML = emptyStateRow(5, 'Unable to load expiries', error.message, 'bi-wifi-off');
            qs('#lowStockOverviewBody').innerHTML = emptyStateRow(5, 'Unable to load stock levels', error.message, 'bi-wifi-off');
            qs('#categoryChart').innerHTML = emptyBlock('Chart unavailable', error.message, 'bi-wifi-off');
        } finally {
            if (token === loadToken) {
                page.removeAttribute('aria-busy');
            }
        }
    }
};
