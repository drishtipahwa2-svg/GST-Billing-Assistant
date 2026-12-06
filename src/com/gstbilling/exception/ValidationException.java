package com.gstbilling.exception;

/** Thrown when user input is invalid (blank name, negative price, bad GSTIN ...). */
public class ValidationException extends BillingException {

    public ValidationException(String message) {
        super(message);
    }
}
