package edu.hitms.inventory.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Configurable inventory rules shared by inventory status calculations.
 */
public class InventorySettings {

    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 10;
    public static final int DEFAULT_EXPIRY_WARNING_DAYS = 30;

    /** Quantity at or below this number is reported as low stock (unless zero). */
    private int lowStockThreshold = DEFAULT_LOW_STOCK_THRESHOLD;

    /** Number of days before expiry on which a product needs attention. */
    private int expiryWarningDays = DEFAULT_EXPIRY_WARNING_DAYS;

    public InventorySettings() {
    }

    /**
     * Creates settings with validation. Jackson uses this constructor for deserialization.
     * Both fields are required; missing/null values are rejected rather than
     * silently mapped to zero.
     */
    @JsonCreator
    public InventorySettings(
            @JsonProperty("lowStockThreshold") Integer lowStockThreshold,
            @JsonProperty("expiryWarningDays") Integer expiryWarningDays) {
        if (lowStockThreshold == null || expiryWarningDays == null) {
            throw new IllegalArgumentException(
                    "lowStockThreshold and expiryWarningDays are required non-negative integers");
        }
        setLowStockThreshold(lowStockThreshold);
        setExpiryWarningDays(expiryWarningDays);
    }

    /** Copy constructor; validation in the field mutators protects every path. */
    public InventorySettings(InventorySettings source) {
        if (source == null) {
            throw new IllegalArgumentException("source inventory settings must not be null");
        }
        setLowStockThreshold(source.lowStockThreshold);
        setExpiryWarningDays(source.expiryWarningDays);
    }

    public int getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(int lowStockThreshold) {
        if (lowStockThreshold < 0) {
            throw new IllegalArgumentException("lowStockThreshold must not be negative");
        }
        this.lowStockThreshold = lowStockThreshold;
    }

    public int getExpiryWarningDays() {
        return expiryWarningDays;
    }

    public void setExpiryWarningDays(int expiryWarningDays) {
        if (expiryWarningDays < 0) {
            throw new IllegalArgumentException("expiryWarningDays must not be negative");
        }
        this.expiryWarningDays = expiryWarningDays;
    }
}
