package com.storyhelper.exception;

public class LocationCycleException extends RuntimeException {

    public LocationCycleException(String message) {
        super(message);
    }

    public LocationCycleException(String message, Throwable cause) {
        super(message, cause);
    }
}
