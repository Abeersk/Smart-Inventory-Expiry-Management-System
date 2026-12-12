package edu.hitms.inventory.exception;

/** Thrown when adding a productId that is already present in HashMap. */
public class DuplicateProductException extends IllegalArgumentException {

    public DuplicateProductException(String message) {
        super(message);
    }
}
