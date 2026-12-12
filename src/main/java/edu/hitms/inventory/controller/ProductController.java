package edu.hitms.inventory.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.hitms.inventory.dto.MessageResponse;
import edu.hitms.inventory.dto.ProductRequest;
import edu.hitms.inventory.dto.ProductResponse;
import edu.hitms.inventory.exception.ProductNotFoundException;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.service.InventoryService;

/** REST endpoints for product management; validation + logic stay in service. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final InventoryService inventoryService;

    public ProductController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /** GET /api/products — all inventory with backend-calculated statuses. */
    @GetMapping
    public ArrayList<ProductResponse> getAllProducts() {
        return inventoryService.getProductResponseList();
    }

    /** GET /api/products/{id}; unknown products map to HTTP 404. */
    @GetMapping("/{id}")
    public ProductResponse getProductById(@PathVariable String id) {
        ProductResponse product = inventoryService.getProductResponse(id);
        if (product == null) {
            throw new ProductNotFoundException("product not found: " + id);
        }
        return product;
    }

    /** GET /api/products/search?name=...; case-insensitive partial match. */
    @GetMapping("/search")
    public ArrayList<ProductResponse> searchProductsByName(@RequestParam("name") String name) {
        return inventoryService.searchProductResponsesByName(name);
    }

    /** POST /api/products; successful creation returns HTTP 201 + JSON. */
    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@RequestBody ProductRequest request) {
        String productId = requireRequest(request).productId();
        inventoryService.addProduct(toProduct(productId, request)); // rejects blank/null ID
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventoryService.getProductResponse(productId));
    }

    /**
     * PUT /api/products/{id}; replaces mutable fields on existing shared
     * Product. Path id cannot change. Optional body productId, if non-null,
     * must match path id; blank/mismatched body IDs are invalid. HTTP 404
     * when id is absent; HTTP 400 for invalid data.
     */
    @PutMapping("/{id}")
    public ProductResponse updateProduct(@PathVariable String id, @RequestBody ProductRequest request) {
        ProductRequest checkedRequest = requireRequest(request);
        String bodyProductId = checkedRequest.productId();
        if (bodyProductId != null) {
            if (bodyProductId.isBlank()) {
                throw new IllegalArgumentException("productId must not be null or blank");
            }
            if (!id.equals(bodyProductId)) {
                throw new IllegalArgumentException("productId is immutable; body productId must match path id");
            }
        }

        inventoryService.updateProduct(id, toProduct(id, checkedRequest));
        ProductResponse updatedProduct = inventoryService.getProductResponse(id);
        if (updatedProduct == null) { // defensive; updateProduct would already reject absence
            throw new ProductNotFoundException("product not found: " + id);
        }
        return updatedProduct;
    }

    /** DELETE /api/products/{id}; returns JSON success + cancels restocks. */
    @DeleteMapping("/{id}")
    public MessageResponse deleteProduct(@PathVariable String id) {
        boolean removed = inventoryService.deleteProduct(id);
        if (!removed) {
            throw new ProductNotFoundException("product not found: " + id);
        }
        return new MessageResponse("Product deleted: " + id + "; associated pending restock requests removed");
    }

    /** Convert request DTO -> model only; no classification/validation duplicated. */
    private static Product toProduct(String productId, ProductRequest request) {
        ProductRequest checkedRequest = requireRequest(request);
        if (checkedRequest.quantity() == null) {
            throw new IllegalArgumentException("quantity must be a non-negative integer");
        }

        int quantity = checkedRequest.quantity(); // rejects fractional/non-numeric JSON before this point
        BigDecimal unitPrice = checkedRequest.unitPrice(); // service validates null/negative
        LocalDate expiryDate = checkedRequest.expiryDate(); // service validates null/valid date
        String supplierName = checkedRequest.supplierName(); // optional

        return new Product(
                productId,
                checkedRequest.productName(),
                checkedRequest.category(),
                quantity,
                unitPrice,
                supplierName,
                expiryDate);
    }

    private static ProductRequest requireRequest(ProductRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("JSON request body must not be null");
        }
        return request;
    }
}
