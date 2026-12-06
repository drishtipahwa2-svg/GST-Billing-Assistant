package com.gstbilling.model;

/**
 * Which GST applies to an invoice.
 * INTRASTATE  : seller and customer in the same state -> CGST + SGST
 * INTERSTATE  : different states                      -> IGST
 */
public enum GstType {
    INTRASTATE,
    INTERSTATE
}
