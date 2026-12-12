/**
 * Shared presentation helpers: escaping, formatting, status badges,
 * empty/loading states, toast notifications and confirmation dialogs.
 * These helpers contain no business classification rules; the backend
 * supplies expiry and stock statuses.
 */

export const qs = (selector, root = document) => root.querySelector(selector);
export const qsa = (selector, root = document) => Array.from(root.querySelectorAll(selector));

const HTML_ENTITIES = {
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
};

export function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (character) => HTML_ENTITIES[character]);
}

const numberFormatter = new Intl.NumberFormat('en-PK');
const currencyFormatter = new Intl.NumberFormat('en-PK', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
});

export function formatNumber(value) {
    const number = Number(value);
    return Number.isFinite(number) ? numberFormatter.format(number) : '—';
}

export function formatCurrency(value) {
    const number = Number(value);
    return Number.isFinite(number) ? `Rs ${currencyFormatter.format(number)}` : '—';
}

export function formatDate(value) {
    if (!value) {
        return '—';
    }
    const parts = String(value).split('-').map(Number);
    if (parts.length !== 3 || parts.some((part) => !Number.isFinite(part))) {
        return String(value);
    }
    const date = new Date(parts[0], parts[1] - 1, parts[2]);
    return date.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
}

export function formatDateTime(value) {
    if (!value) {
        return '—';
    }
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) {
        return String(value);
    }
    return date.toLocaleString('en-GB', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
    });
}

export function formatRemainingDays(remainingDays) {
    const days = Number(remainingDays);
    if (!Number.isFinite(days)) {
        return '—';
    }
    if (days < 0) {
        const overdue = Math.abs(days);
        return `${overdue} ${overdue === 1 ? 'day' : 'days'} overdue`;
    }
    if (days === 0) {
        return 'Today';
    }
    return `${days} ${days === 1 ? 'day' : 'days'}`;
}

function statusBadge(text, variant) {
    return `<span class="status-badge badge-${variant}"><span class="badge-dot"></span>${escapeHtml(text)}</span>`;
}

const EXPIRY_STATUS = {
    EXPIRED: { label: 'Expired', variant: 'red' },
    EXPIRES_TODAY: { label: 'Expires today', variant: 'amber' },
    NEAR_EXPIRY: { label: 'Near expiry', variant: 'amber' },
    SAFE: { label: 'Safe', variant: 'green' }
};

const STOCK_STATUS = {
    OUT_OF_STOCK: { label: 'Out of stock', variant: 'red' },
    LOW_STOCK: { label: 'Low stock', variant: 'amber' },
    IN_STOCK: { label: 'In stock', variant: 'green' }
};

export function expiryBadge(status) {
    const definition = EXPIRY_STATUS[status] || { label: status || 'Unknown', variant: 'gray' };
    return statusBadge(definition.label, definition.variant);
}

export function stockBadge(status) {
    const definition = STOCK_STATUS[status] || { label: status || 'Unknown', variant: 'gray' };
    return statusBadge(definition.label, definition.variant);
}

export function loadingRow(colspan, label = 'Loading…') {
    return `<tr><td colspan="${colspan}" class="table-loading table-empty">
        <span class="spinner-border spinner-border-sm text-primary me-2" aria-hidden="true"></span>${escapeHtml(label)}
    </td></tr>`;
}

export function emptyStateRow(colspan, title, text, icon = 'bi-inbox') {
    return `<tr><td colspan="${colspan}" class="table-empty">
        <div class="empty-state empty-state-sm">
            <span class="empty-state-icon"><i class="bi ${escapeHtml(icon)}" aria-hidden="true"></i></span>
            <h3>${escapeHtml(title)}</h3>
            <p>${escapeHtml(text)}</p>
        </div>
    </td></tr>`;
}

export function emptyBlock(title, text, icon = 'bi-inbox') {
    return `<div class="empty-state">
        <span class="empty-state-icon"><i class="bi ${escapeHtml(icon)}" aria-hidden="true"></i></span>
        <h3>${escapeHtml(title)}</h3>
        <p>${escapeHtml(text)}</p>
    </div>`;
}

/* ------------------------------ Toasts --------------------------------- */

const TOAST_DEFINITIONS = {
    success: { title: 'Success', icon: 'bi-check-circle-fill', role: 'status', delay: 4000 },
    danger: { title: 'Error', icon: 'bi-exclamation-octagon-fill', role: 'alert', delay: 6500 },
    warning: { title: 'Attention', icon: 'bi-exclamation-triangle-fill', role: 'status', delay: 5000 },
    info: { title: 'Information', icon: 'bi-info-circle-fill', role: 'status', delay: 4000 }
};

export function showToast(message, variant = 'success', title = null) {
    const definition = TOAST_DEFINITIONS[variant] || TOAST_DEFINITIONS.info;
    const container = qs('#toastContainer');
    if (!container) {
        return;
    }

    const toastElement = document.createElement('div');
    toastElement.className = `toast app-toast toast-${variant}`;
    toastElement.setAttribute('role', definition.role);
    toastElement.setAttribute('aria-live', definition.role === 'alert' ? 'assertive' : 'polite');
    toastElement.setAttribute('aria-atomic', 'true');
    toastElement.innerHTML = `
        <div class="d-flex">
            <div class="toast-body">
                <div class="toast-head">
                    <i class="bi ${definition.icon}" aria-hidden="true"></i>
                    <span>${escapeHtml(title || definition.title)}</span>
                </div>
                <div class="mt-1">${escapeHtml(message)}</div>
            </div>
            <button type="button" class="btn-close me-2 m-auto" data-bs-dismiss="toast" aria-label="Close notification"></button>
        </div>`;

    container.appendChild(toastElement);
    const toast = new bootstrap.Toast(toastElement, { delay: definition.delay });
    toastElement.addEventListener('hidden.bs.toast', () => toastElement.remove());
    toast.show();
}

/* --------------------------- Confirmation ------------------------------ */

let confirmationResolve = null;
let confirmationConfigured = false;

function configureConfirmationModal() {
    if (confirmationConfigured) {
        return;
    }
    confirmationConfigured = true;

    const modalElement = qs('#confirmModal');
    qs('#confirmModalConfirm').addEventListener('click', () => {
        const resolve = confirmationResolve;
        confirmationResolve = null;
        bootstrap.Modal.getOrCreateInstance(modalElement).hide();
        if (resolve) {
            resolve(true);
        }
    });

    modalElement.addEventListener('hidden.bs.modal', () => {
        const resolve = confirmationResolve;
        confirmationResolve = null;
        if (resolve) {
            resolve(false);
        }
    });
}

/**
 * Opens the shared confirmation modal and resolves true only when the user
 * confirms. Used for every destructive or state-changing action.
 */
export function confirmAction({ title, message, confirmLabel = 'Confirm', variant = 'danger' }) {
    configureConfirmationModal();
    const modalElement = qs('#confirmModal');
    qs('#confirmModalTitle').textContent = title;
    qs('#confirmModalMessage').textContent = message;

    const confirmButton = qs('#confirmModalConfirm');
    confirmButton.textContent = confirmLabel;
    confirmButton.className = `btn btn-${variant}`;

    if (confirmationResolve) {
        const previousResolve = confirmationResolve;
        confirmationResolve = null;
        previousResolve(false);
    }

    return new Promise((resolve) => {
        confirmationResolve = resolve;
        bootstrap.Modal.getOrCreateInstance(modalElement).show();
    });
}

/* ------------------------------ Forms ---------------------------------- */

export function validateForm(form) {
    form.classList.add('was-validated');
    return form.checkValidity();
}

export function setButtonLoading(button, isLoading, loadingLabel = 'Working…') {
    if (!button) {
        return;
    }
    if (isLoading) {
        if (!button.dataset.originalHtml) {
            button.dataset.originalHtml = button.innerHTML;
        }
        button.disabled = true;
        button.innerHTML = `<span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>${escapeHtml(loadingLabel)}`;
    } else {
        button.disabled = false;
        if (button.dataset.originalHtml) {
            button.innerHTML = button.dataset.originalHtml;
            delete button.dataset.originalHtml;
        }
    }
}

export function openModal(modalId) {
    bootstrap.Modal.getOrCreateInstance(qs(`#${modalId}`)).show();
}

/**
 * Closes a modal and keeps the close reliable even when it is requested very
 * quickly after opening. Bootstrap silently ignores hide() while the opening
 * transition is still running, so the request is retried once that finishes.
 */
export function hideModal(modalId) {
    const element = qs(`#${modalId}`);
    const instance = bootstrap.Modal.getOrCreateInstance(element);
    instance.hide();

    if (!element.classList.contains('show')) {
        return;
    }

    const retryHide = () => {
        if (element.classList.contains('show')) {
            instance.hide();
        }
    };
    element.addEventListener('shown.bs.modal', retryHide, { once: true });
    window.setTimeout(retryHide, 400);
}

export function todayText() {
    return new Date().toLocaleDateString('en-GB', {
        weekday: 'short',
        day: '2-digit',
        month: 'short',
        year: 'numeric'
    });
}
