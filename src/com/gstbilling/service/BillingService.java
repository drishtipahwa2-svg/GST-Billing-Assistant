package com.gstbilling.service;

import com.gstbilling.exception.BillingException;
import com.gstbilling.exception.CustomerNotFoundException;
import com.gstbilling.exception.InvalidInvoiceStateException;
import com.gstbilling.exception.InvoiceNotFoundException;
import com.gstbilling.exception.ProductNotFoundException;
import com.gstbilling.exception.ValidationException;
import com.gstbilling.model.Customer;
import com.gstbilling.model.GstType;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.InvoiceItem;
import com.gstbilling.model.InvoiceStatus;
import com.gstbilling.model.Product;
import com.gstbilling.storage.DataStore;
import com.gstbilling.util.FileExporter;
import com.gstbilling.util.GstCalculator;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The brain of the application: customers, products, invoices, cancellation and correction.
 * Data is kept in HashMaps for fast lookup by id and saved through the DataStore (JDBC).
 */
public class BillingService {

    private static final Pattern GSTIN_PATTERN =
            Pattern.compile("[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]");
    private static final Pattern PHONE_PATTERN = Pattern.compile("[0-9]{10}");

    private final String businessName;
    private final String businessState;
    private final GstRateConfig rateConfig;
    private final DataStore store;

    private final Map<String, Customer> customers = new HashMap<>();
    private final Map<String, Product> products = new HashMap<>();
    private final Map<String, Invoice> invoices = new LinkedHashMap<>();
    private int invoiceCounter = 0;

    public BillingService(String businessName, String businessState,
                          GstRateConfig rateConfig, DataStore store) throws BillingException {
        this.businessName = businessName;
        this.businessState = businessState;
        this.rateConfig = rateConfig;
        this.store = store;
        loadFromStore();
    }

    private void loadFromStore() throws BillingException {
        for (Customer c : store.loadCustomers()) {
            customers.put(c.getId(), c);
        }
        for (Product p : store.loadProducts()) {
            products.put(p.getId(), p);
        }
        for (Invoice inv : store.loadInvoices(customers)) {
            invoices.put(inv.getInvoiceNo(), inv);
            // "INV-0007" -> 7 ; keep the highest number so new invoices continue the series
            int number = Integer.parseInt(inv.getInvoiceNo().substring(4));
            invoiceCounter = Math.max(invoiceCounter, number);
        }
    }

    // ------------------------------------------------------------ customers

    public Customer registerCustomer(String name, String gstin, String state, String phone)
            throws BillingException {
        if (isBlank(name)) {
            throw new ValidationException("Customer name cannot be empty.");
        }
        if (isBlank(state)) {
            throw new ValidationException("Customer state cannot be empty.");
        }
        String cleanGstin = gstin == null ? "" : gstin.trim().toUpperCase();
        if (!cleanGstin.isEmpty() && !GSTIN_PATTERN.matcher(cleanGstin).matches()) {
            throw new ValidationException("Invalid GSTIN format: " + gstin + " (example: 03ABCDE1234F1Z5)");
        }
        String cleanPhone = phone == null ? "" : phone.trim();
        if (!cleanPhone.isEmpty() && !PHONE_PATTERN.matcher(cleanPhone).matches()) {
            throw new ValidationException("Phone must be 10 digits.");
        }
        String id = String.format("C%03d", customers.size() + 1);
        Customer customer = new Customer(id, name.trim(), cleanGstin, state.trim(), cleanPhone);
        store.saveCustomer(customer);
        customers.put(id, customer);
        return customer;
    }

    public Customer getCustomer(String id) throws CustomerNotFoundException {
        Customer c = customers.get(id.trim().toUpperCase());
        if (c == null) {
            throw new CustomerNotFoundException(id);
        }
        return c;
    }

    // ------------------------------------------------------------- products

    /** Registers a product using the GST rate configured for its category. */
    public Product registerProduct(String name, String hsn, String category, double price)
            throws BillingException {
        validateProductFields(name, category, price);
        return saveNewProduct(name, hsn, category, price, rateConfig.getRate(category));
    }

    /** Registers a product with an explicit GST rate (must be an allowed slab). */
    public Product registerProduct(String name, String hsn, String category, double price, double rate)
            throws BillingException {
        validateProductFields(name, category, price);
        rateConfig.validateRate(rate);
        return saveNewProduct(name, hsn, category, price, rate);
    }

    private void validateProductFields(String name, String category, double price) throws ValidationException {
        if (isBlank(name)) {
            throw new ValidationException("Product name cannot be empty.");
        }
        if (isBlank(category)) {
            throw new ValidationException("Product category cannot be empty.");
        }
        if (price <= 0) {
            throw new ValidationException("Unit price must be greater than 0.");
        }
    }

    private Product saveNewProduct(String name, String hsn, String category, double price, double rate)
            throws BillingException {
        String id = String.format("P%03d", products.size() + 1);
        Product product = new Product(id, name.trim(), hsn == null ? "" : hsn.trim(),
                category.trim().toUpperCase(), price, rate);
        store.saveProduct(product);
        products.put(id, product);
        return product;
    }

    public Product getProduct(String id) throws ProductNotFoundException {
        Product p = products.get(id.trim().toUpperCase());
        if (p == null) {
            throw new ProductNotFoundException(id);
        }
        return p;
    }

    /**
     * Reads products from a CSV file (File Handling). Format per line:
     * name,hsn,category,price      (first line is a header and is skipped)
     * Bad lines are skipped and described in 'errors'. Returns how many were imported.
     */
    public int importProductsFromCsv(Path file, List<String> errors) throws BillingException {
        List<String> lines = FileExporter.readLines(file);
        int imported = 0;
        for (int i = 1; i < lines.size(); i++) {           // i = 1 skips the header
            String line = lines.get(i).trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split(",");
            try {
                if (parts.length < 4) {
                    throw new ValidationException("expected 4 columns");
                }
                registerProduct(parts[0], parts[1], parts[2], Double.parseDouble(parts[3].trim()));
                imported++;
            } catch (NumberFormatException e) {
                errors.add("Line " + (i + 1) + ": price is not a number");
            } catch (BillingException e) {
                errors.add("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        return imported;
    }

    // ------------------------------------------------------------- invoices

    /** lines = productId -> quantity (LinkedHashMap keeps the order the user entered). */
    public Invoice createInvoice(String customerId, Map<String, Integer> lines) throws BillingException {
        Customer customer = getCustomer(customerId);
        Invoice invoice = buildInvoice(customer, lines, null);
        store.saveInvoice(invoice);
        invoices.put(invoice.getInvoiceNo(), invoice);
        invoiceCounter++;
        return invoice;
    }

    /**
     * Cancels an ACTIVE invoice. The record stays in the system with status CANCELLED
     * and is excluded from sales summaries.
     */
    public Invoice cancelInvoice(String invoiceNo, String reason) throws BillingException {
        Invoice invoice = getInvoice(invoiceNo);
        if (isBlank(reason)) {
            throw new ValidationException("A reason is required to cancel an invoice.");
        }
        invoice.cancel(reason.trim());
        store.updateInvoiceStatus(invoice.getInvoiceNo(), InvoiceStatus.CANCELLED, invoice.getCancelReason());
        return invoice;
    }

    /**
     * Correction entry: creates a NEW invoice with the corrected lines and cancels the old one,
     * linking the two (new.correctedFrom = old number). Nothing is ever deleted.
     */
    public Invoice correctInvoice(String oldInvoiceNo, Map<String, Integer> newLines, String reason)
            throws BillingException {
        Invoice old = getInvoice(oldInvoiceNo);
        if (!old.isActive()) {
            throw new InvalidInvoiceStateException("Only an ACTIVE invoice can be corrected; "
                    + old.getInvoiceNo() + " is " + old.getStatus() + ".");
        }
        if (isBlank(reason)) {
            throw new ValidationException("A reason is required for a correction.");
        }
        // build first: if the new lines are invalid, the old invoice stays untouched
        Invoice replacement = buildInvoice(old.getCustomer(), newLines, old.getInvoiceNo());
        store.saveInvoice(replacement);
        invoices.put(replacement.getInvoiceNo(), replacement);
        invoiceCounter++;

        old.cancel("Corrected by " + replacement.getInvoiceNo() + ": " + reason.trim());
        store.updateInvoiceStatus(old.getInvoiceNo(), InvoiceStatus.CANCELLED, old.getCancelReason());
        return replacement;
    }

    private Invoice buildInvoice(Customer customer, Map<String, Integer> lines, String correctedFrom)
            throws BillingException {
        if (lines == null || lines.isEmpty()) {
            throw new ValidationException("An invoice needs at least one item.");
        }
        GstType type = GstCalculator.determineType(businessState, customer.getState());
        String invoiceNo = String.format("INV-%04d", invoiceCounter + 1);
        Invoice invoice = new Invoice(invoiceNo, LocalDate.now(), customer, type, correctedFrom);

        for (Map.Entry<String, Integer> line : lines.entrySet()) {
            int quantity = line.getValue();
            if (quantity <= 0) {
                throw new ValidationException("Quantity must be greater than 0 for " + line.getKey());
            }
            Product product = getProduct(line.getKey());
            invoice.addItem(InvoiceItem.create(product, quantity, type));
        }
        return invoice;
    }

    public Invoice getInvoice(String invoiceNo) throws InvoiceNotFoundException {
        Invoice inv = invoices.get(invoiceNo.trim().toUpperCase());
        if (inv == null) {
            throw new InvoiceNotFoundException(invoiceNo);
        }
        return inv;
    }

    // -------------------------------------------------------------- queries

    public List<Customer> listCustomers() {
        List<Customer> list = new ArrayList<>(customers.values());
        list.sort((a, b) -> a.getId().compareTo(b.getId()));
        return list;
    }

    public List<Product> listProducts() {
        List<Product> list = new ArrayList<>(products.values());
        list.sort((a, b) -> a.getId().compareTo(b.getId()));
        return list;
    }

    public List<Invoice> listInvoices() {
        return Collections.unmodifiableList(new ArrayList<>(invoices.values()));
    }

    public String getBusinessName() { return businessName; }
    public String getBusinessState() { return businessState; }
    public GstRateConfig getRateConfig() { return rateConfig; }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
