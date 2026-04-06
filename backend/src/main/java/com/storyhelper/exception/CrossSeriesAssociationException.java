package com.storyhelper.exception;

/**
 * Thrown when an operation violates cross-series association rules.
 */
public class CrossSeriesAssociationException extends RuntimeException {

    public CrossSeriesAssociationException(String message) {
        super(message);
    }

    public CrossSeriesAssociationException(String message, Throwable cause) {
        super(message, cause);
    }
}
