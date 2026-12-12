/**
 * Restock Requests: FIFO queue visibility, oldest-request processing and
 * creation of new requests. Queue order is never re-sorted on the client.
 */

import { api } from './api.js';
import { openRestockModal } from './restock-modal.js';
import { DashboardPage } from './dashboard.js';
import {
    qs,
    escapeHtml,
    formatNumber,
    formatDateTime,
    emptyStateRow,
    emptyBlock,
    loadingRow,
    showToast,
    confirmAction,
    setButtonLoading
} from './ui.js';

let nextRequest = null;
let productsById = new Map();
let processing = false;

function productLabel(productId) {
    const product = productsById.get(productId);
    return product
        ? `<div class="cell-title">${escapeHtml(product.productName)}</div><div class="cell-muted mono">${escapeHtml(productId)}</div>`
        : `<div class="cell-title">Unknown product</div><div class="cell-muted mono">${escapeHtml(productId)}</div>`;
}

function renderNextRequest() {
    const panel = qs('#nextRestockPanel');

    if (!nextRequest) {
        panel.innerHTML = `<div class="card-body">${emptyBlock(
            'The restock queue is empty',
            'Create a restock request when a product needs replenishing.',
            'bi-inbox'
        )}<div class="text-center"><button type="button" class="btn btn-primary btn-sm" data-open-restock>
            <i class="bi bi-plus-lg" aria-hidden="true"></i> New Restock Request
        </button></div></div>`;
        return;
    }

    const product = productsById.get(nextRequest.productId);
    const productName = product ? product.productName : 'Unknown product';

    panel.innerHTML = `
        <div class="card-body">
            <div class="earliest-layout">
                <div>
                    <p class="next-restock-label">Next in queue (oldest request)</p>
                    <p class="next-restock-id">${escapeHtml(nextRequest.requestId)}</p>
                    <div class="next-restock-meta">
                        <span><i class="bi bi-box-seam" aria-hidden="true"></i> ${escapeHtml(productName)} <span class="mono">(${escapeHtml(nextRequest.productId)})</span></span>
                        <span><i class="bi bi-plus-slash-minus" aria-hidden="true"></i> ${formatNumber(nextRequest.requestedQuantity)} units requested</span>
                        <span><i class="bi bi-clock" aria-hidden="true"></i> ${formatDateTime(nextRequest.requestDate)}</span>
                    </div>
                </div>
                <button type="button" class="btn btn-primary" id="processNextBtn">
                    <i class="bi bi-play-circle" aria-hidden="true"></i> Process Oldest Request
                </button>
            </div>
        </div>`;
}

function renderRestockTable(requests) {
    const body = qs('#restockTableBody');

    if (requests.length === 0) {
        body.innerHTML = emptyStateRow(
            6,
            'No pending restock requests',
            'Requests created from this page or the Low Stock page will appear here in FIFO order.',
            'bi-inbox'
        );
        return;
    }

    body.innerHTML = requests.map((request, index) => {
        const isNext = index === 0;
        return `
        <tr class="${isNext ? 'next-request-row' : ''}">
            <td class="hide-sm">${index + 1}</td>
            <td class="mono">${escapeHtml(request.requestId)}</td>
            <td>${productLabel(request.productId)}</td>
            <td class="text-end">${formatNumber(request.requestedQuantity)}</td>
            <td class="hide-sm">${formatDateTime(request.requestDate)}</td>
            <td>${isNext
                ? '<span class="status-badge badge-blue"><span class="badge-dot"></span>Next to process</span>'
                : '<span class="status-badge badge-blue"><span class="badge-dot"></span>Waiting</span>'}</td>
        </tr>`;
    }).join('');
}

async function load() {
    const page = qs('#page-restock');
    page.setAttribute('aria-busy', 'true');
    qs('#restockTableBody').innerHTML = loadingRow(6, 'Loading restock requests…');
    qs('#nextRestockPanel').innerHTML = '<div class="card-body"><div class="loading-block"><span class="spinner-border spinner-border-sm" aria-hidden="true"></span> Loading next request…</div></div>';

    try {
        const [requests, next, products] = await Promise.all([
            api.getRestockRequests(),
            api.getNextRestockRequest(),
            api.getProducts()
        ]);

        productsById = new Map(products.map((product) => [product.productId, product]));
        nextRequest = next;

        const totalUnits = requests.reduce((total, request) => total + request.requestedQuantity, 0);
        qs('#restockStatPending').textContent = formatNumber(requests.length);
        qs('#restockStatUnits').textContent = formatNumber(totalUnits);
        qs('#restockStatNext').textContent = next ? next.requestId : 'None';

        renderNextRequest();
        renderRestockTable(requests);
    } catch (error) {
        qs('#nextRestockPanel').innerHTML = `<div class="card-body">${emptyBlock('Unable to load the queue', error.message, 'bi-wifi-off')}</div>`;
        qs('#restockTableBody').innerHTML = emptyStateRow(6, 'Unable to load restock requests', error.message, 'bi-wifi-off');
        showToast(error.message, 'danger', 'Restock queue unavailable');
    } finally {
        page.removeAttribute('aria-busy');
    }
}

function openCreate() {
    openRestockModal({ onCreated: load });
}

async function processNext() {
    if (processing) {
        return;
    }
    if (!nextRequest) {
        showToast('There is no pending restock request to process.', 'info', 'Queue empty');
        return;
    }

    const requestToProcess = nextRequest;
    const product = productsById.get(requestToProcess.productId);
    const productName = product ? product.productName : requestToProcess.productId;

    const confirmed = await confirmAction({
        title: 'Process restock request',
        message: `Process ${requestToProcess.requestId} and add ${requestToProcess.requestedQuantity} units to “${productName}”? The request will be removed from the FIFO queue.`,
        confirmLabel: 'Process Request',
        variant: 'primary'
    });
    if (!confirmed) {
        return;
    }

    const button = qs('#processNextBtn');
    processing = true;
    setButtonLoading(button, true, 'Processing…');

    try {
        const result = await api.processNextRestockRequest();
        showToast(
            result.message,
            result.processed ? 'success' : 'info',
            result.processed ? 'Request processed' : 'Nothing processed'
        );
        await load();
        // Keep the dashboard consistent with the updated product quantity.
        await DashboardPage.load();
    } catch (error) {
        showToast(error.message, 'danger', 'Processing failed');
    } finally {
        processing = false;
        setButtonLoading(button, false);
    }
}

export const RestockPage = {
    init() {
        qs('#newRestockBtn').addEventListener('click', openCreate);
        qs('#restockRefresh').addEventListener('click', load);

        qs('#nextRestockPanel').addEventListener('click', (event) => {
            if (event.target.closest('#processNextBtn')) {
                processNext();
            } else if (event.target.closest('[data-open-restock]')) {
                openCreate();
            }
        });
    },

    load
};
