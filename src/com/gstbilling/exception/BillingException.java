package com.gstbilling.exception;

/**
 * Base class of all application-specific (checked) exceptions.
 * Catching BillingException in Main handles every business error in one place.
 */
public class BillingException extends Exception {

    public BillingException(String message) {
        super(message);
    }

    public BillingException(String message, Throwable cause) {
        super(message, cause);
    }
}
