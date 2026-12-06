package com.gstbilling.storage;

import com.gstbilling.exception.StorageException;
import com.gstbilling.model.Customer;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.InvoiceStatus;
import com.gstbilling.model.Product;

import java.util.List;
import java.util.Map;

/**
 * Persistence contract. BillingService only talks to this interface, so the
 * storage can be JDBC today and something else tomorrow (polymorphism).
 */
public interface DataStore extends AutoCloseable {

    void saveCustomer(Customer customer) throws StorageException;

    void saveProduct(Product product) throws StorageException;

    /** Inserts a NEW invoice together with all its items. */
    void saveInvoice(Invoice invoice) throws StorageException;

    void updateInvoiceStatus(String invoiceNo, InvoiceStatus status, String reason) throws StorageException;

    List<Customer> loadCustomers() throws StorageException;

    List<Product> loadProducts() throws StorageException;

    /** customersById is needed to re-attach the Customer object to each loaded invoice. */
    List<Invoice> loadInvoices(Map<String, Customer> customersById) throws StorageException;

    @Override
    void close();
}
