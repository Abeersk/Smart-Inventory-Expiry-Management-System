/**
 * Settings page: reads and replaces the two backend monitoring thresholds.
 * Both values are required non-negative integers; the service validates
 * before changing either one.
 */

import { api } from './api.js';
import {
    qs,
    showToast,
    validateForm,
    setButtonLoading
} from './ui.js';

let saving = false;

async function load() {
    const page = qs('#page-settings');
    page.setAttribute('aria-busy', 'true');

    try {
        const settings = await api.getSettings();
        qs('#settingsLowStockThreshold').value = settings.lowStockThreshold;
        qs('#settingsExpiryWarningDays').value = settings.expiryWarningDays;
        qs('#settingsForm').classList.remove('was-validated');
    } catch (error) {
        showToast(error.message, 'danger', 'Settings unavailable');
    } finally {
        page.removeAttribute('aria-busy');
    }
}

async function save(event) {
    event.preventDefault();
    if (saving) {
        return;
    }
    const form = qs('#settingsForm');

    if (!validateForm(form)) {
        showToast('Enter non-negative whole numbers for both thresholds.', 'warning', 'Check the form');
        return;
    }

    const payload = {
        lowStockThreshold: Number(qs('#settingsLowStockThreshold').value),
        expiryWarningDays: Number(qs('#settingsExpiryWarningDays').value)
    };

    if (!Number.isInteger(payload.lowStockThreshold) || payload.lowStockThreshold < 0 ||
        !Number.isInteger(payload.expiryWarningDays) || payload.expiryWarningDays < 0) {
        showToast('Both thresholds must be non-negative whole numbers.', 'warning', 'Invalid thresholds');
        return;
    }

    const saveButton = qs('#settingsSaveBtn');
    saving = true;
    setButtonLoading(saveButton, true, 'Saving…');

    try {
        const saved = await api.updateSettings(payload);
        qs('#settingsLowStockThreshold').value = saved.lowStockThreshold;
        qs('#settingsExpiryWarningDays').value = saved.expiryWarningDays;
        showToast(
            `Low-stock threshold set to ${saved.lowStockThreshold} and expiry warning window set to ${saved.expiryWarningDays} days.`,
            'success',
            'Settings saved'
        );
    } catch (error) {
        showToast(error.message, 'danger', 'Save failed');
    } finally {
        saving = false;
        setButtonLoading(saveButton, false);
    }
}

export const SettingsPage = {
    init() {
        qs('#settingsForm').addEventListener('submit', save);
        qs('#settingsResetBtn').addEventListener('click', load);
    },

    load
};
