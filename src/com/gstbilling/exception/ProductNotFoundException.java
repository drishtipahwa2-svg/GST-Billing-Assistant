package com.gstbilling.exception;

public class ProductNotFoundException extends BillingException {

    public ProductNotFoundException(String productId) {
        super("Product not found: " + productId);
    }
}
