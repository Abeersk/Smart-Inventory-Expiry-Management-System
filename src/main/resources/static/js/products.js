/**
 * Product Management: create, read, search, update and delete products
 * through the REST API. All validation is repeated by the backend.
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
    showToast,
    confirmAction,
    openModal,
    hideModal,
    validateForm,
    setButtonLoading
} from './ui.js';

let currentProducts = new Map();
let editingProductId = null;
let loadToken = 0;
let submitting = false;

function trimmedValidity(input) {
    input.setCustomValidity('');
    if (!input.value.trim()) {
        input.setCustomValidity('This field is required.');
    }
}

function updateSubtitle(count, term, mode, notFound) {
    const subtitle = qs('#productTableSubtitle');
    if (!term) {
        subtitle.textContent = count === 0
            ? 'No products in the live inventory.'
            : `${formatNumber(count)} product${count === 1 ? '' : 's'} in the live inventory.`;
        return;
    }
    if (notFound) {
        subtitle.textContent = `No product matches the exact ID “${term}”.`;
        return;
    }
    if (mode === 'id') {
        subtitle.textContent = `1 result for the exact ID “${term}”.`;
        return;
    }
    subtitle.textContent = count === 0
        ? `No products match the name “${term}”.`
        : `${formatNumber(count)} result${count === 1 ? '' : 's'} for the name “${term}”.`;
}

function renderProducts(products, term, mode, notFound = false) {
    const body = qs('#productTableBody');
    currentProducts = new Map(products.map((product) => [product.productId, product]));
    updateSubtitle(products.length, term, mode, notFound);

    if (products.length === 0) {
        body.innerHTML = emptyStateRow(
            9,
            notFound ? 'Product ID not found' : term ? 'No matching products' : 'No products yet',
            notFound
                ? `No product is stored with the exact ID “${term}”.`
                : term
                    ? 'Try a different search term or clear the search.'
                    : 'Add the first product to start tracking expiry and stock.',
            notFound ? 'bi-upc-scan' : term ? 'bi-search' : 'bi-box-seam'
        );
        return;
    }

    body.innerHTML = products.map((product) => `
        <tr>
            <td class="mono" data-label="Product ID">${escapeHtml(product.productId)}</td>
            <td data-label="Product">
                <div class="cell-stack">
                    <div class="cell-title">${escapeHtml(product.productName)}</div>
                    <div class="cell-muted">${escapeHtml(product.supplierName || 'No supplier recorded')}</div>
                </div>
            </td>
            <td data-label="Category">${escapeHtml(product.category)}</td>
            <td data-label="Quantity">${formatNumber(product.quantity)}</td>
            <td data-label="Unit Price">${formatCurrency(product.unitPrice)}</td>
            <td data-label="Expiry">${formatDate(product.expiryDate)}</td>
            <td data-label="Expiry Status">${expiryBadge(product.expiryStatus)}</td>
            <td data-label="Stock Status">${stockBadge(product.stockStatus)}</td>
            <td class="text-end" data-label="Actions">
                <div class="table-actions">
                    <button type="button" class="btn btn-sm btn-outline-secondary" data-action="edit"
                            data-product-id="${escapeHtml(product.productId)}"
                            aria-label="Edit ${escapeHtml(product.productName)}" title="Edit product">
                        <i class="bi bi-pencil" aria-hidden="true"></i>
                    </button>
                    <button type="button" class="btn btn-sm btn-outline-danger" data-action="delete"
                            data-product-id="${escapeHtml(product.productId)}"
                            aria-label="Delete ${escapeHtml(product.productName)}" title="Delete product">
                        <i class="bi bi-trash3" aria-hidden="true"></i>
                    </button>
                </div>
            </td>
        </tr>`).join('');
}

function updateSearchMode() {
    const mode = qs('#productSearchMode').value;
    const input = qs('#productSearchInput');
    const isIdSearch = mode === 'id';
    input.placeholder = isIdSearch
        ? 'Exact ID, for example P-1001'
        : 'Search by product name';
    input.setAttribute('aria-label', isIdSearch ? 'Search products by exact product ID' : 'Search products by name');
}

async function load() {
    const token = ++loadToken;
    const page = qs('#page-products');
    const term = qs('#productSearchInput').value.trim();
    const mode = qs('#productSearchMode').value;
    page.setAttribute('aria-busy', 'true');
    qs('#productTableBody').innerHTML = loadingRow(9, 'Loading products…');

    try {
        let products;
        if (!term) {
            products = await api.getProducts();
        } else if (mode === 'id') {
            try {
                const product = await api.getProduct(term);
                products = [product];
            } catch (error) {
                if (error.status === 404) {
                    if (token === loadToken) {
                        renderProducts([], term, mode, true);
                    }
                    return;
                }
                throw error;
            }
        } else {
            products = await api.searchProducts(term);
        }

        if (token !== loadToken) {
            return;
        }
        renderProducts(products, term, mode);
    } catch (error) {
        if (token !== loadToken) {
            return;
        }
        qs('#productTableSubtitle').textContent = 'Products could not be loaded.';
        qs('#productTableBody').innerHTML = emptyStateRow(
            9,
            'Unable to load products',
            error.message,
            'bi-wifi-off'
        );
        showToast(error.message, 'danger', 'Products unavailable');
    } finally {
        if (token === loadToken) {
            page.removeAttribute('aria-busy');
        }
    }
}

function openCreate() {
    editingProductId = null;
    const form = qs('#productForm');
    form.reset();
    form.classList.remove('was-validated');
    qs('#productIdInput').readOnly = false;
    qs('#productModalTitle').textContent = 'Add Product';
    qs('#productSubmitBtn').textContent = 'Save Product';
    openModal('productModal');
}

function openEdit(product) {
    editingProductId = product.productId;
    const form = qs('#productForm');
    form.classList.remove('was-validated');
    qs('#productIdInput').value = product.productId;
    qs('#productIdInput').readOnly = true;
    qs('#productNameInput').value = product.productName;
    qs('#productCategoryInput').value = product.category;
    qs('#productQuantityInput').value = product.quantity;
    qs('#productPriceInput').value = product.unitPrice;
    qs('#productSupplierInput').value = product.supplierName || '';
    qs('#productExpiryInput').value = product.expiryDate;
    qs('#productModalTitle').textContent = 'Edit Product';
    qs('#productSubmitBtn').textContent = 'Update Product';
    openModal('productModal');
}

async function submitProduct(event) {
    event.preventDefault();
    if (submitting) {
        return;
    }
    const form = qs('#productForm');
    const productIdInput = qs('#productIdInput');
    const nameInput = qs('#productNameInput');
    const categoryInput = qs('#productCategoryInput');

    [productIdInput, nameInput, categoryInput].forEach(trimmedValidity);
    if (!validateForm(form)) {
        showToast('Please correct the highlighted fields.', 'warning', 'Check the form');
        return;
    }

    const payload = {
        productId: productIdInput.value.trim(),
        productName: nameInput.value.trim(),
        category: categoryInput.value.trim(),
        quantity: Number(qs('#productQuantityInput').value),
        unitPrice: Number(qs('#productPriceInput').value),
        supplierName: qs('#productSupplierInput').value.trim() || null,
        expiryDate: qs('#productExpiryInput').value
    };

    if (!Number.isInteger(payload.quantity) || payload.quantity < 0) {
        showToast('Quantity must be a non-negative whole number.', 'warning', 'Invalid quantity');
        return;
    }
    if (!Number.isFinite(payload.unitPrice) || payload.unitPrice < 0) {
        showToast('Unit price must be a non-negative number.', 'warning', 'Invalid price');
        return;
    }

    const submitButton = qs('#productSubmitBtn');
    const wasEditing = editingProductId !== null;
    submitting = true;
    setButtonLoading(submitButton, true, wasEditing ? 'Updating…' : 'Saving…');

    try {
        if (wasEditing) {
            await api.updateProduct(editingProductId, payload);
            showToast(`Product “${payload.productName}” was updated.`, 'success', 'Product updated');
        } else {
            await api.createProduct(payload);
            showToast(`Product “${payload.productName}” was added to inventory.`, 'success', 'Product created');
        }
        hideModal('productModal');
        await load();
    } catch (error) {
        showToast(error.message, 'danger', wasEditing ? 'Update failed' : 'Create failed');
    } finally {
        submitting = false;
        setButtonLoading(submitButton, false);
    }
}

async function deleteProduct(product) {
    const confirmed = await confirmAction({
        title: 'Delete product',
        message: `Delete “${product.productName}” (${product.productId})? Any pending restock requests for this product will also be removed.`,
        confirmLabel: 'Delete Product'
    });
    if (!confirmed) {
        return;
    }

    try {
        const result = await api.deleteProduct(product.productId);
        showToast(result?.message || `Product “${product.productName}” was deleted.`, 'success', 'Product deleted');
        await load();
    } catch (error) {
        showToast(error.message, 'danger', 'Delete failed');
    }
}

export const ProductsPage = {
    init() {
        qs('#addProductBtn').addEventListener('click', openCreate);
        qs('#productsRefresh').addEventListener('click', load);

        qs('#productSearchForm').addEventListener('submit', (event) => {
            event.preventDefault();
            load();
        });

        qs('#productSearchMode').addEventListener('change', updateSearchMode);
        updateSearchMode();

        qs('#productSearchClear').addEventListener('click', () => {
            qs('#productSearchInput').value = '';
            qs('#productSearchInput').focus();
            load();
        });

        qs('#productForm').addEventListener('submit', submitProduct);

        ['productIdInput', 'productNameInput', 'productCategoryInput'].forEach((id) => {
            qs(`#${id}`).addEventListener('input', (event) => event.target.setCustomValidity(''));
        });

        qs('#productTableBody').addEventListener('click', (event) => {
            const button = event.target.closest('button[data-action]');
            if (!button) {
                return;
            }
            const product = currentProducts.get(button.dataset.productId);
            if (!product) {
                return;
            }
            if (button.dataset.action === 'edit') {
                openEdit(product);
            } else if (button.dataset.action === 'delete') {
                deleteProduct(product);
            }
        });

        qs('#productModal').addEventListener('hidden.bs.modal', () => {
            qs('#productForm').classList.remove('was-validated');
            editingProductId = null;
        });
    },

    load
};
