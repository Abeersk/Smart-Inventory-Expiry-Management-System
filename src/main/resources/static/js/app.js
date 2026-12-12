/**
 * Application shell: hash router, sidebar navigation, page metadata and
 * one-time initialization of each page module.
 */

import { DashboardPage } from './dashboard.js';
import { ProductsPage } from './products.js';
import { InventoryPage } from './inventory.js';
import { ExpiryPage } from './expiry.js';
import { LowStockPage } from './low-stock.js';
import { RestockPage } from './restock.js';
import { SettingsPage } from './settings.js';
import { AboutPage } from './about.js';
import { qs, qsa, showToast, todayText } from './ui.js';

const ROUTES = {
    dashboard: {
        page: DashboardPage,
        title: 'Dashboard',
        subtitle: 'Live overview of inventory health',
        breadcrumb: 'Dashboard'
    },
    products: {
        page: ProductsPage,
        title: 'Product Management',
        subtitle: 'Create, search and maintain inventory records',
        breadcrumb: 'Product Management'
    },
    inventory: {
        page: InventoryPage,
        title: 'Inventory',
        subtitle: 'Complete product and stock traversal',
        breadcrumb: 'Inventory'
    },
    expiry: {
        page: ExpiryPage,
        title: 'Expiry Monitor',
        subtitle: 'Expired, expiring-today and near-expiry products',
        breadcrumb: 'Expiry Monitor'
    },
    'low-stock': {
        page: LowStockPage,
        title: 'Low Stock',
        subtitle: 'Out-of-stock and low-stock products',
        breadcrumb: 'Low Stock'
    },
    restock: {
        page: RestockPage,
        title: 'Restock Requests',
        subtitle: 'First-in, first-out replenishment queue',
        breadcrumb: 'Restock Requests'
    },
    settings: {
        page: SettingsPage,
        title: 'Settings',
        subtitle: 'Configure low-stock and expiry warning thresholds',
        breadcrumb: 'Settings'
    },
    about: {
        page: AboutPage,
        title: 'About Project',
        subtitle: 'Scope, technology and data structures',
        breadcrumb: 'About Project'
    }
};

const initializedPages = new Set();
let sidebar;

function openSidebar() {
    sidebar.classList.add('open');
    qs('#sidebarBackdrop').hidden = false;
    document.body.classList.add('sidebar-open');
    qs('#sidebarToggle').setAttribute('aria-expanded', 'true');
}

function closeSidebar() {
    sidebar.classList.remove('open');
    qs('#sidebarBackdrop').hidden = true;
    document.body.classList.remove('sidebar-open');
    qs('#sidebarToggle').setAttribute('aria-expanded', 'false');
}

function currentRouteKey() {
    const raw = window.location.hash.replace(/^#\/?/, '').trim();
    return raw.split('?')[0].split('/')[0] || 'dashboard';
}

function applyRoute(key) {
    const route = ROUTES[key];
    const pageElement = qs(`#page-${key}`);

    qsa('.page').forEach((element) => {
        element.hidden = element !== pageElement;
    });

    qsa('.sidebar-link').forEach((link) => {
        const isActive = link.dataset.pageLink === key;
        link.classList.toggle('active', isActive);
        if (isActive) {
            link.setAttribute('aria-current', 'page');
        } else {
            link.removeAttribute('aria-current');
        }
    });

    qs('#pageTitle').textContent = route.title;
    qs('#pageSubtitle').textContent = route.subtitle;
    qs('#breadcrumbCurrent').textContent = route.breadcrumb;
    document.title = `${route.title} | Smart Inventory & Expiry Management System`;
}

async function navigate() {
    const key = currentRouteKey();

    if (!ROUTES[key]) {
        window.location.replace('#/dashboard');
        return;
    }

    closeSidebar();
    applyRoute(key);
    window.scrollTo({ top: 0, behavior: 'auto' });
    qs('#mainContent').focus({ preventScroll: true });

    if (!initializedPages.has(key)) {
        initializedPages.add(key);
        try {
            ROUTES[key].page.init?.();
        } catch (error) {
            showToast(error.message || 'Page initialization failed.', 'danger', 'Page error');
            return;
        }
    }

    try {
        await ROUTES[key].page.load?.();
    } catch (error) {
        showToast(error.message || 'Page data could not be loaded.', 'danger', 'Page error');
    }
}

function start() {
    sidebar = qs('#sidebar');
    qs('#todayText').textContent = todayText();

    qs('#sidebarToggle').addEventListener('click', () => {
        if (sidebar.classList.contains('open')) {
            closeSidebar();
        } else {
            openSidebar();
        }
    });
    qs('#sidebarClose').addEventListener('click', closeSidebar);
    qs('#sidebarBackdrop').addEventListener('click', closeSidebar);

    document.addEventListener('keydown', (event) => {
        if (event.key === 'Escape' && sidebar.classList.contains('open')) {
            closeSidebar();
        }
    });

    window.matchMedia('(min-width: 992px)').addEventListener('change', (event) => {
        if (event.matches) {
            closeSidebar();
        }
    });

    qsa('.sidebar-link').forEach((link) => {
        link.addEventListener('click', closeSidebar);
    });

    if (!window.location.hash) {
        window.history.replaceState(null, '', '#/dashboard');
    }

    window.addEventListener('hashchange', navigate);
    navigate();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', start);
} else {
    start();
}
