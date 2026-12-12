/**
 * Single communication layer for every backend REST endpoint.
 * Page modules never call fetch directly; they use these functions.
 */

const API_BASE = '/api';

export class ApiError extends Error {
    constructor(message, status, data) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
        this.data = data;
    }
}

async function request(path, { method = 'GET', body } = {}) {
    const options = {
        method,
        headers: { Accept: 'application/json' }
    };

    if (body !== undefined) {
        options.headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(body);
    }

    let response;
    try {
        response = await fetch(`${API_BASE}${path}`, options);
    } catch (networkError) {
        throw new ApiError(
            'Cannot reach the backend. Make sure the Spring Boot application is running.',
            0,
            networkError
        );
    }

    const rawText = await response.text();
    let data = null;
    if (rawText) {
        try {
            data = JSON.parse(rawText);
        } catch {
            data = rawText;
        }
    }

    if (!response.ok) {
        let message = `Request failed with HTTP ${response.status}`;
        if (data && typeof data === 'object' && data.message) {
            message = data.message;
        } else if (typeof data === 'string' && data.trim()) {
            message = data;
        }
        throw new ApiError(message, response.status, data);
    }

    return data;
}

function productPath(productId) {
    return `/products/${encodeURIComponent(productId)}`;
}

export const api = {
    // Dashboard
    getDashboard: () => request('/dashboard'),

    // Products
    getProducts: () => request('/products'),
    getProduct: (productId) => request(productPath(productId)),
    searchProducts: (name) => request(`/products/search?name=${encodeURIComponent(name)}`),
    createProduct: (product) => request('/products', { method: 'POST', body: product }),
    updateProduct: (productId, product) => request(productPath(productId), { method: 'PUT', body: product }),
    deleteProduct: (productId) => request(productPath(productId), { method: 'DELETE' }),

    // Expiry monitoring
    getExpiryInventory: () => request('/expiry'),
    getEarliestExpiringProduct: () => request('/expiry/earliest'),

    // Stock monitoring
    getLowStockProducts: () => request('/stock/low'),
    getOutOfStockProducts: () => request('/stock/out-of-stock'),

    // Restock queue
    getRestockRequests: () => request('/restock'),
    getNextRestockRequest: () => request('/restock/next'),
    createRestockRequest: (restockRequest) => request('/restock', { method: 'POST', body: restockRequest }),
    processNextRestockRequest: () => request('/restock/process', { method: 'POST' }),

    // Settings
    getSettings: () => request('/settings'),
    updateSettings: (settings) => request('/settings', { method: 'PUT', body: settings })
};
