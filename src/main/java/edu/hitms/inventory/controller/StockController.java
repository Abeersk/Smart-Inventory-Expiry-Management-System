package edu.hitms.inventory.controller;

import java.util.ArrayList;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.hitms.inventory.dto.ProductResponse;
import edu.hitms.inventory.service.InventoryService;

/** Low-stock endpoints; LOW_STOCK and OUT_OF_STOCK remain separate. */
@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final InventoryService inventoryService;

    public StockController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** GET /api/stock/low; LOW_STOCK only; excludes OUT_OF_STOCK. */
    @GetMapping("/low")
    public ArrayList<ProductResponse> getLowStockProducts() {
        return inventoryService.getLowStockProductResponses();
    }

    /** GET /api/stock/out-of-stock; quantity==0 only; separate count. */
    @GetMapping("/out-of-stock")
    public ArrayList<ProductResponse> getOutOfStockProducts() {
        return inventoryService.getOutOfStockProductResponses();
    }
}
