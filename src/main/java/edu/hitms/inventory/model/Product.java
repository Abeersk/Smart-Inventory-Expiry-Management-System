package edu.hitms.inventory.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Product stored in the inventory.
 *
 * <p>The product ID is final and has no mutator. Other fields can be edited on
 * an external product, but an {@code InventoryService} validates changes before
 * applying them. Products returned by that service are defensive copies.
 * Callers should change inventory products only through {@code InventoryService}.
 * In particular, changing expiry date on an object already inside a
 * {@link java.util.PriorityQueue} does not repair the queue's heap order;
 * {@code InventoryService} rebuilds its expiry queue after such a change.</p>
 */
public class Product {

    /** Unique product ID; immutable after this Product is created. */
    private final String productId;

    private String productName;
    private String category;
    private int quantity;
    private BigDecimal unitPrice;

    /** Optional supplier name; {@code null} means no supplier was supplied. */
    private String supplierName;

    private LocalDate expiryDate;

    /**
     * Creates a product with all fields, including optional supplier name.
     * Jackson uses this constructor for deserialization.
     */
    @JsonCreator
    public Product(
            @JsonProperty("productId") String productId,
            @JsonProperty("productName") String productName,
            @JsonProperty("category") String category,
            @JsonProperty("quantity") Integer quantity,
            @JsonProperty("unitPrice") BigDecimal unitPrice,
            @JsonProperty("supplierName") String supplierName,
            @JsonProperty("expiryDate") LocalDate expiryDate) {
        if (quantity == null) {
            // Jackson maps a missing `quantity` to null here; reject invalid record
            // rather than silently treating it as zero.
            throw new IllegalArgumentException("quantity must not be null");
        }
        this.productId = productId;
        this.productName = productName;
        this.category = category;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.supplierName = supplierName;
        this.expiryDate = expiryDate;
    }

    /**
     * Convenience constructor when no supplier name is available.
     */
    public Product(
            String productId,
            String productName,
            String category,
            int quantity,
            BigDecimal unitPrice,
            LocalDate expiryDate) {
        this(productId, productName, category, quantity, unitPrice, null, expiryDate);
    }

    /**
     * Copy constructor used to prevent callers from sharing mutable Product
     * instances with inventory or with returned snapshots. BigDecimal and
     * LocalDate values are immutable and can safely share references.
     */
    public Product(Product source) {
        if (source == null) {
            throw new IllegalArgumentException("source product must not be null");
        }
        this.productId = source.productId;
        this.productName = source.productName;
        this.category = source.category;
        this.quantity = source.quantity;
        this.unitPrice = source.unitPrice;
        this.supplierName = source.supplierName;
        this.expiryDate = source.expiryDate;
    }

    public String getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }
}
