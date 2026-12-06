package com.gstbilling;

import com.gstbilling.exception.BillingException;
import com.gstbilling.model.Customer;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.Product;
import com.gstbilling.service.BillingService;
import com.gstbilling.service.GstRateConfig;
import com.gstbilling.service.ReportService;
import com.gstbilling.storage.DataStore;
import com.gstbilling.storage.InMemoryDataStore;
import com.gstbilling.storage.JdbcDataStore;
import com.gstbilling.util.InvoicePrinter;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Console menu for the Small Business GST Billing Assistant.
 * Run with  --memory  to skip the database and keep data only while the program runs.
 */
public class Main {

    // ---- change these two lines for your own shop ----
    private static final String BUSINESS_NAME = "Sample Traders";
    private static final String BUSINESS_STATE = "Punjab";
    // --------------------------------------------------
    private static final String DB_URL = "jdbc:sqlite:gst_billing.db";
    private static final Path EXPORT_DIR = Paths.get("exports");

    private static final Scanner in = new Scanner(System.in);
    private static BillingService billing;
    private static ReportService reports;

    public static void main(String[] args) {
        try (DataStore store = openStore(args)) {
            billing = new BillingService(BUSINESS_NAME, BUSINESS_STATE, new GstRateConfig(), store);
            reports = new ReportService(billing);
            System.out.println("\n=== " + BUSINESS_NAME + " | Small Business GST Billing Assistant ===");
            runMenu();
        } catch (BillingException e) {
            System.out.println("Could not start: " + e.getMessage());
        } catch (NoSuchElementException e) {
            System.out.println("\nInput ended. Goodbye!");
        }
    }

    private static DataStore openStore(String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("--memory")) {
            System.out.println("Running in memory mode (nothing is saved).");
            return new InMemoryDataStore();
        }
        try {
            DataStore db = new JdbcDataStore(DB_URL);
            System.out.println("Connected to database: " + DB_URL);
            return db;
        } catch (BillingException e) {
            System.out.println("WARNING: " + e.getMessage());
            System.out.println("Continuing in memory mode (nothing will be saved).");
            return new InMemoryDataStore();
        }
    }

    private static void runMenu() {
        while (true) {
            printMenu();
            String choice = ask("Choose");
            if (choice.equals("0")) {
                System.out.println("Goodbye!");
                return;
            }
            try {
                handle(choice);
            } catch (BillingException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (NumberFormatException e) {
                System.out.println("Error: please enter a valid number.");
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n1  Register customer          7  List all invoices");
        System.out.println("2  Register product           8  Cancel invoice");
        System.out.println("3  Import products from CSV   9  Correct invoice");
        System.out.println("4  View customers & products  10 Tax-wise sales summary");
        System.out.println("5  Configure GST rates        11 Export CSV reports");
        System.out.println("6  Create invoice             12 View / save an invoice");
        System.out.println("13 Load sample data           0  Exit");
    }

    private static void handle(String choice) throws BillingException {
        switch (choice) {
            case "1": registerCustomer(); break;
            case "2": registerProduct(); break;
            case "3": importProducts(); break;
            case "4": viewMasterData(); break;
            case "5": configureRates(); break;
            case "6": createInvoice(); break;
            case "7": listInvoices(); break;
            case "8": cancelInvoice(); break;
            case "9": correctInvoice(); break;
            case "10": System.out.println("\n" + reports.formatTaxSummary()); break;
            case "11": exportReports(); break;
            case "12": viewInvoice(); break;
            case "13": SampleData.load(billing); System.out.println("Sample data loaded."); break;
            default: System.out.println("Invalid choice.");
        }
    }

    // ---------------------------------------------------------------- actions

    private static void registerCustomer() throws BillingException {
        String name = ask("Customer name");
        String gstin = ask("GSTIN (blank if unregistered)");
        String state = ask("State");
        String phone = ask("Phone (10 digits, optional)");
        Customer c = billing.registerCustomer(name, gstin, state, phone);
        System.out.println("Registered: " + c);
    }

    private static void registerProduct() throws BillingException {
        String name = ask("Product name");
        String hsn = ask("HSN code");
        System.out.println("Categories: " + new java.util.TreeMap<>(billing.getRateConfig().getCategoryRates()));
        String category = ask("Category");
        double price = Double.parseDouble(ask("Unit price (Rs)"));
        String rateText = ask("GST rate % (blank = use category rate)");
        Product p = rateText.isEmpty()
                ? billing.registerProduct(name, hsn, category, price)
                : billing.registerProduct(name, hsn, category, price, Double.parseDouble(rateText));
        System.out.println("Registered: " + p);
    }

    private static void importProducts() throws BillingException {
        String path = ask("CSV path [data/sample_products.csv]");
        if (path.isEmpty()) {
            path = "data/sample_products.csv";
        }
        List<String> errors = new ArrayList<>();
        int count = billing.importProductsFromCsv(Paths.get(path), errors);
        System.out.println("Imported " + count + " product(s).");
        errors.forEach(e -> System.out.println("  skipped - " + e));
    }

    private static void viewMasterData() {
        System.out.println("\n-- Customers --");
        billing.listCustomers().forEach(System.out::println);
        System.out.println("\n-- Products --");
        billing.listProducts().forEach(System.out::println);
    }

    private static void configureRates() throws BillingException {
        GstRateConfig cfg = billing.getRateConfig();
        System.out.println("Allowed slabs : " + cfg.getAllowedSlabs());
        System.out.println("Category rates: " + new java.util.TreeMap<>(cfg.getCategoryRates()));
        System.out.println("a) set category rate   b) add new slab   (anything else = back)");
        String opt = ask("Choose");
        if (opt.equalsIgnoreCase("a")) {
            String category = ask("Category");
            cfg.setCategoryRate(category, Double.parseDouble(ask("New rate %")));
            System.out.println("Updated. (Applies to products registered from now on.)");
        } else if (opt.equalsIgnoreCase("b")) {
            cfg.addSlab(Double.parseDouble(ask("New slab %")));
            System.out.println("Slab added.");
        }
    }

    private static void createInvoice() throws BillingException {
        viewMasterData();
        String customerId = ask("\nCustomer ID");
        Map<String, Integer> lines = askLines();
        Invoice inv = billing.createInvoice(customerId, lines);
        System.out.println("\n" + InvoicePrinter.format(inv, billing.getBusinessName(), billing.getBusinessState()));
    }

    private static Map<String, Integer> askLines() {
        Map<String, Integer> lines = new LinkedHashMap<>();
        while (true) {
            String productId = ask("Product ID (blank to finish)");
            if (productId.isEmpty()) {
                return lines;
            }
            int qty = Integer.parseInt(ask("Quantity"));
            lines.merge(productId.toUpperCase(), qty, Integer::sum);
        }
    }

    private static void listInvoices() {
        List<Invoice> all = billing.listInvoices();
        if (all.isEmpty()) {
            System.out.println("No invoices yet.");
            return;
        }
        System.out.printf("%-10s %-11s %-20s %-12s %-10s %12s%n",
                "Invoice", "Date", "Customer", "Supply", "Status", "Total");
        for (Invoice inv : all) {
            System.out.printf("%-10s %-11s %-20.20s %-12s %-10s %12.2f%n", inv.getInvoiceNo(), inv.getDate(),
                    inv.getCustomer().getName(), inv.getGstType(), inv.getStatus(), inv.getGrandTotal());
        }
    }

    private static void cancelInvoice() throws BillingException {
        String no = ask("Invoice number to cancel");
        String reason = ask("Reason");
        billing.cancelInvoice(no, reason);
        System.out.println(no.toUpperCase() + " cancelled.");
    }

    private static void correctInvoice() throws BillingException {
        String no = ask("Invoice number to correct");
        Invoice old = billing.getInvoice(no);
        System.out.println("Enter the CORRECT items for " + old.getInvoiceNo() + " (customer "
                + old.getCustomer().getName() + "):");
        Map<String, Integer> lines = askLines();
        String reason = ask("Reason for correction");
        Invoice fresh = billing.correctInvoice(no, lines, reason);
        System.out.println("\n" + old.getInvoiceNo() + " cancelled, replaced by " + fresh.getInvoiceNo() + ".\n");
        System.out.println(InvoicePrinter.format(fresh, billing.getBusinessName(), billing.getBusinessState()));
    }

    private static void viewInvoice() throws BillingException {
        Invoice inv = billing.getInvoice(ask("Invoice number"));
        System.out.println("\n" + InvoicePrinter.format(inv, billing.getBusinessName(), billing.getBusinessState()));
        if (ask("Save as text file? (y/n)").equalsIgnoreCase("y")) {
            Path file = EXPORT_DIR.resolve(inv.getInvoiceNo() + ".txt");
            reports.exportInvoiceText(inv, file);
            System.out.println("Saved: " + file.toAbsolutePath());
        }
    }

    private static void exportReports() throws BillingException {
        Path invoices = EXPORT_DIR.resolve("invoices.csv");
        Path summary = EXPORT_DIR.resolve("tax_summary.csv");
        reports.exportInvoicesCsv(invoices);
        reports.exportTaxSummaryCsv(summary);
        System.out.println("Saved: " + invoices.toAbsolutePath());
        System.out.println("Saved: " + summary.toAbsolutePath());
    }

    private static String ask(String prompt) {
        System.out.print(prompt + ": ");
        return in.nextLine().trim();
    }
}
