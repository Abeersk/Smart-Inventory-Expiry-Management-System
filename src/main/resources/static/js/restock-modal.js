/**
 * Shared "create restock request" modal used by both the Low Stock page and
 * the Restock Requests page. Keeps one form implementation for both entry
 * points while the backend records the authoritative request date.
 */

import { api } from './api.js';
import {
    qs,
    escapeHtml,
    showToast,
    openModal,
    hideModal,
    validateForm,
    setButtonLoading
} from './ui.js';

let initialized = false;
let onCreatedCallback = null;
let submitting = false;

function generateRequestId() {
    const now = new Date();
    const stamp = [
        now.getFullYear(),
        String(now.getMonth() + 1).padStart(2, '0'),
        String(now.getDate()).padStart(2, '0')
    ].join('');
    const suffix = String(Math.floor(1000 + Math.random() * 9000));
    return `REQ-${stamp}-${suffix}`;
}

async function populateProductOptions(selectedProductId) {
    const select = qs('#restockProductSelect');
    select.disabled = true;
    select.innerHTML = '<option value="">Loading products…</option>';

    try {
        const products = await api.getProducts();
        if (!products || products.length === 0) {
            select.innerHTML = '<option value="">No products available</option>';
            return;
        }

        select.innerHTML = '<option value="">Select a product</option>' + products.map((product) =>
            `<option value="${escapeHtml(product.productId)}">${escapeHtml(product.productId)} — ${escapeHtml(product.productName)} (${product.quantity} in stock)</option>`
        ).join('');

        if (selectedProductId && products.some((product) => product.productId === selectedProductId)) {
            select.value = selectedProductId;
        }
    } finally {
        select.disabled = false;
    }
}

function initRestockModal() {
    if (initialized) {
        return;
    }
    initialized = true;

    qs('#restockRequestIdGenerate').addEventListener('click', () => {
        const input = qs('#restockRequestIdInput');
        input.value = generateRequestId();
        input.setCustomValidity('');
    });

    qs('#restockRequestIdInput').addEventListener('input', (event) => {
        event.target.setCustomValidity('');
    });

    qs('#restockForm').addEventListener('submit', async (event) => {
        event.preventDefault();
        if (submitting) {
            return;
        }
        const form = qs('#restockForm');
        const requestIdInput = qs('#restockRequestIdInput');

        requestIdInput.setCustomValidity('');
        if (!requestIdInput.value.trim()) {
            requestIdInput.setCustomValidity('Request ID is required.');
        }

        if (!validateForm(form)) {
            showToast('Please correct the highlighted fields.', 'warning', 'Check the form');
            return;
        }

        const payload = {
            requestId: requestIdInput.value.trim(),
            productId: qs('#restockProductSelect').value,
            requestedQuantity: Number(qs('#restockQuantityInput').value)
        };

        if (!Number.isInteger(payload.requestedQuantity) || payload.requestedQuantity < 1) {
            showToast('Requested quantity must be a positive whole number.', 'warning', 'Invalid quantity');
            return;
        }

        const submitButton = qs('#restockSubmitBtn');
        submitting = true;
        setButtonLoading(submitButton, true, 'Creating…');

        try {
            const created = await api.createRestockRequest(payload);
            showToast(
                `Request ${created.requestId} for ${created.requestedQuantity} unit${created.requestedQuantity === 1 ? '' : 's'} was added to the FIFO queue.`,
                'success',
                'Restock request created'
            );
            hideModal('restockModal');

            if (onCreatedCallback) {
                await onCreatedCallback();
            }
        } catch (error) {
            showToast(error.message, 'danger', 'Could not create request');
        } finally {
            submitting = false;
            setButtonLoading(submitButton, false);
        }
    });

    qs('#restockModal').addEventListener('hidden.bs.modal', () => {
        qs('#restockForm').classList.remove('was-validated');
    });
}

export async function openRestockModal({ productId = '', onCreated = null } = {}) {
    initRestockModal();
    onCreatedCallback = typeof onCreated === 'function' ? onCreated : null;

    const form = qs('#restockForm');
    form.reset();
    form.classList.remove('was-validated');
    qs('#restockRequestIdInput').setCustomValidity('');
    qs('#restockRequestIdInput').value = generateRequestId();
    qs('#restockProductSelect').innerHTML = '<option value="">Loading products…</option>';

    openModal('restockModal');

    try {
        await populateProductOptions(productId);
    } catch (error) {
        hideModal('restockModal');
        showToast(error.message, 'danger', 'Products unavailable');
    }
}
