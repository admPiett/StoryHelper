package com.storyhelper.exception;

/**
 * Thrown when an operation violates contiguous ordering rules for books or chapters.
 */
public class ContiguousOrderingException extends RuntimeException {

    public ContiguousOrderingException(String message) {
        super(message);
    }

    public ContiguousOrderingException(String message, Throwable cause) {
        super(message, cause);
    }
}
