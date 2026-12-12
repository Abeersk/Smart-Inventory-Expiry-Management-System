package edu.hitms.inventory.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.hitms.inventory.dto.DashboardResponse;
import edu.hitms.inventory.service.InventoryService;

/** Real dashboard statistics; no hardcoded counts in controller/service. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final InventoryService inventoryService;

    public DashboardController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** GET /api/dashboard; separate expiry + stock + restock counts. */
    @GetMapping
    public DashboardResponse getDashboard() {
        return inventoryService.getDashboard();
    }
}
