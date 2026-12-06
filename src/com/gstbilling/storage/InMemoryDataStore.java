package com.gstbilling.storage;

import com.gstbilling.model.Customer;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.InvoiceStatus;
import com.gstbilling.model.Product;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * "Do-nothing" store. All data lives only in BillingService's HashMaps and is lost
 * when the program exits. Used when no database is available (and for self-tests).
 */
public class InMemoryDataStore implements DataStore {

    @Override public void saveCustomer(Customer customer) { }
    @Override public void saveProduct(Product product) { }
    @Override public void saveInvoice(Invoice invoice) { }
    @Override public void updateInvoiceStatus(String invoiceNo, InvoiceStatus status, String reason) { }

    @Override public List<Customer> loadCustomers() { return new ArrayList<>(); }
    @Override public List<Product> loadProducts() { return new ArrayList<>(); }
    @Override public List<Invoice> loadInvoices(Map<String, Customer> customersById) { return new ArrayList<>(); }

    @Override public void close() { }
}
