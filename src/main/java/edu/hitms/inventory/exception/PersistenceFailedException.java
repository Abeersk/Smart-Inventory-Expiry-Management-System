package edu.hitms.inventory.exception;

/**
 * Persistence failure on a mutation. The previous valid in-memory state has
 * been restored; the previously persisted file was not replaced unless the
 * failure occurred in a non-atomic fallback after replacement had already
 * started. The operation must not be reported as successful.
 */
public class PersistenceFailedException extends RuntimeException {

    public PersistenceFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}