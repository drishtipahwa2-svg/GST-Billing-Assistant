package com.gstbilling.exception;

public class InvoiceNotFoundException extends BillingException {

    public InvoiceNotFoundException(String invoiceNo) {
        super("Invoice not found: " + invoiceNo);
    }
}
