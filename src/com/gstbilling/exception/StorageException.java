package com.gstbilling.exception;

/** Wraps SQLException / IOException so the rest of the app never depends on JDBC or file APIs. */
public class StorageException extends BillingException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
