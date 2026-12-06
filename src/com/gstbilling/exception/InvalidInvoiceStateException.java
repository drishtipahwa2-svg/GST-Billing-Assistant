package com.gstbilling.exception;

/** Thrown when an operation is not allowed for the invoice's current status (e.g. cancelling twice). */
public class InvalidInvoiceStateException extends BillingException {

    public InvalidInvoiceStateException(String message) {
        super(message);
    }
}
