package com.gstbilling;

import com.gstbilling.exception.BillingException;
import com.gstbilling.service.BillingService;

/** Fills the system with a few customers and products so the demo works instantly. */
public final class SampleData {

    private SampleData() { }

    public static void load(BillingService billing) throws BillingException {
        // same state as the seller (Punjab) -> CGST + SGST
        billing.registerCustomer("Sharma General Store", "03ABCDE1234F1Z5", "Punjab", "9876543210");
        // other state -> IGST
        billing.registerCustomer("Delhi Gift House", "07PQRST5678K1Z2", "Delhi", "9811122233");
        // unregistered customer
        billing.registerCustomer("Walk-in Customer", "", "Punjab", "");

        billing.registerProduct("Basmati Rice 5kg", "1006", "GROCERY", 450);
        billing.registerProduct("Notebook A4", "4820", "ESSENTIALS", 60);
        billing.registerProduct("LED Bulb 9W", "8539", "ELECTRONICS", 120);
        billing.registerProduct("Wireless Mouse", "8471", "ELECTRONICS", 799);
        billing.registerProduct("Premium Perfume", "3303", "LUXURY", 2500);
    }
}
