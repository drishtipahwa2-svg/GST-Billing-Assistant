package com.gstbilling.exception;

/** Thrown when a GST rate or category is not configured / not an allowed slab. */
public class InvalidGstRateException extends BillingException {

    public InvalidGstRateException(String message) {
        super(message);
    }
}
