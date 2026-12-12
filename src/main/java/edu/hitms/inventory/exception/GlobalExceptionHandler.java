package edu.hitms.inventory.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import edu.hitms.inventory.dto.ErrorResponse;

/**
 * Central REST error mapping. Meaningful messages are preserved; no stack
 * traces, internals, placeholders, or fake success responses are returned.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Missing product checks + not-yet-restocked product + processing check. */
    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleProductNotFound(ProductNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, meaningful(exception, "Product not found"), exception);
    }

    /** Duplicate productId on creation. */
    @ExceptionHandler(DuplicateProductException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateProduct(DuplicateProductException exception) {
        return error(HttpStatus.CONFLICT, meaningful(exception, "Product ID already exists"), exception);
    }

    /** Service validation + invalid field conversion preconditions. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInput(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, meaningful(exception, "Invalid input"), exception);
    }

    /**
     * Malformed JSON, invalid LocalDate, invalid BigDecimal, fractional or
     * non-numeric integer, null body shape rejected by Jackson, wrong body
     * type, etc. HTTP 400, not 500.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableJson(HttpMessageNotReadableException exception) {
        String message = "Malformed or invalid JSON request";
        Throwable cause = exception.getCause();
        if (cause != null && cause.getMessage() != null && !cause.getMessage().isBlank()) {
            message += ": " + cause.getMessage();
        } else if (exception.getMessage() != null && !exception.getMessage().isBlank()) {
            message += ": " + exception.getMessage();
        }
        return ResponseEntity.badRequest().body(
                new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), message));
    }

    /** Wrong path/query type, e.g. non-integer restock quantity conversion. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        String name = exception.getName() == null ? "parameter" : exception.getName();
        String value = exception.getValue() == null ? "" : " value '" + exception.getValue() + "'";
        String message = name + value + " has invalid type; required=" + exception.getRequiredType();
        return ResponseEntity.badRequest().body(
                new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), message));
    }

    /** Required query parameter missing, e.g. GET /api/products/search without name. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException exception) {
        return ResponseEntity.badRequest().body(new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                meaningful(exception, "Required request parameter is missing")));
    }

    /**
     * Unknown endpoint or missing static resource. Without this explicit
     * handler the catch-all {@link Exception} handler would report HTTP 500;
     * correct outcome is HTTP 404 Not Found. (My @ExceptionHandler(Exception)
     * registration otherwise shadows Spring's built-in NoResourceFound
     * handling.)
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(NoResourceFoundException exception) {
        return error(HttpStatus.NOT_FOUND, meaningful(exception, "No such endpoint or resource"), exception);
    }

    /** Wrong HTTP method for an existing endpoint. HTTP 405 Method Not Allowed. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception) {
        return error(HttpStatus.METHOD_NOT_ALLOWED,
                meaningful(exception, "HTTP method not supported for this endpoint"), exception);
    }

    /** Body Content-Type not supported (e.g. text/plain instead of application/json). HTTP 415. */
    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(
            org.springframework.web.HttpMediaTypeNotSupportedException exception) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                meaningful(exception, "Content type not supported; application/json required"), exception);
    }

    /**
     * Business-state conflicts, especially restock overflow / blocked oldest
     * request. HTTP 409 Conflict. Invalid request data is normally rejected
     * earlier as IllegalArgumentException -> 400. Empty restock queue is not
     * an error because InventoryService returns null.
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleConflict(IllegalStateException exception) {
        return error(HttpStatus.CONFLICT, meaningful(exception, "Operation conflicts with current inventory state"), exception);
    }

    /**
     * Persistence could not be saved. Operation was not applied; previous
     * valid in-memory state restored; not reported as success. HTTP 500.
     */
    @ExceptionHandler(PersistenceFailedException.class)
    public ResponseEntity<ErrorResponse> handlePersistenceFailure(PersistenceFailedException exception) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR,
                meaningful(exception, "Could not persist inventory state; operation not applied"), exception);
    }

    /** Unexpected server failures; no false success. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, meaningful(exception, "Unexpected server error"), exception);
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String message, Exception exception) {
        // exception retained for handler readability; response intentionally has no stack trace.
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), status.getReasonPhrase(), message));
    }

    private static String meaningful(Exception exception, String fallback) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? fallback : message;
    }
}
