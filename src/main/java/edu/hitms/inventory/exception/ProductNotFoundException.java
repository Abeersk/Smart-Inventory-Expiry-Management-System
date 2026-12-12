package edu.hitms.inventory.exception;

/** Thrown when an operation refers to a productId absent from inventory. */
public class ProductNotFoundException extends IllegalArgumentException {

    public ProductNotFoundException(String message) {
        super(message);
    }
}
