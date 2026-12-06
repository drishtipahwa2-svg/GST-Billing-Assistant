package com.gstbilling.exception;

public class CustomerNotFoundException extends BillingException {

    public CustomerNotFoundException(String customerId) {
        super("Customer not found: " + customerId);
    }
}
