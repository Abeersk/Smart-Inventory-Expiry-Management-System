package edu.hitms.inventory.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Complete serializable application state for JSON persistence.
 * Contains one copy of each product (shared references are reconstructed on load).
 * Does not separately serialize HashMap, ArrayList, or PriorityQueue.
 */
public class InventoryState {

    private List<Product> products = new ArrayList<>();
    private List<RestockRequest> restockRequests = new ArrayList<>();
    private InventorySettings settings;

    public InventoryState() {
    }

    public InventoryState(List<Product> products, List<RestockRequest> restockRequests, InventorySettings settings) {
        this.products = products != null ? products : new ArrayList<>();
        this.restockRequests = restockRequests != null ? restockRequests : new ArrayList<>();
        this.settings = settings;
    }

    public List<Product> getProducts() {
        return products;
    }

    public void setProducts(List<Product> products) {
        this.products = products != null ? products : new ArrayList<>();
    }

    public List<RestockRequest> getRestockRequests() {
        return restockRequests;
    }

    public void setRestockRequests(List<RestockRequest> restockRequests) {
        this.restockRequests = restockRequests != null ? restockRequests : new ArrayList<>();
    }

    public InventorySettings getSettings() {
        return settings;
    }

    public void setSettings(InventorySettings settings) {
        this.settings = settings;
    }
}