package com.gstbilling.service;

import com.gstbilling.exception.StorageException;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.InvoiceItem;
import com.gstbilling.util.FileExporter;
import com.gstbilling.util.InvoicePrinter;
import com.gstbilling.util.Money;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Reports built with Java Streams, plus CSV / text export (File Handling). */
public class ReportService {

    private final BillingService billing;

    public ReportService(BillingService billing) {
        this.billing = billing;
    }

    /** Cancelled invoices are excluded from every sales figure. */
    private List<Invoice> activeInvoices() {
        return billing.listInvoices().stream()
                .filter(Invoice::isActive)
                .collect(Collectors.toList());
    }

    /** Tax-wise summary: group every sold item by GST rate (sorted by rate). */
    public List<TaxSummaryRow> taxWiseSummary() {
        Map<Double, List<InvoiceItem>> byRate = activeInvoices().stream()
                .flatMap(inv -> inv.getItems().stream())
                .collect(Collectors.groupingBy(InvoiceItem::getGstRate, TreeMap::new, Collectors.toList()));

        return byRate.entrySet().stream()
                .map(e -> new TaxSummaryRow(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    public double totalSales() {
        return Money.round2(activeInvoices().stream().mapToDouble(Invoice::getGrandTotal).sum());
    }

    public double totalTaxCollected() {
        return Money.round2(activeInvoices().stream().mapToDouble(Invoice::getTotalTax).sum());
    }

    /** Customer name -> total billed (active invoices only). */
    public Map<String, Double> salesByCustomer() {
        return activeInvoices().stream()
                .collect(Collectors.groupingBy(inv -> inv.getCustomer().getName(), TreeMap::new,
                        Collectors.summingDouble(Invoice::getGrandTotal)));
    }

    /** Best-selling products by quantity: [(name, qty), ...] highest first. */
    public List<Map.Entry<String, Integer>> topProducts(int limit) {
        return activeInvoices().stream()
                .flatMap(inv -> inv.getItems().stream())
                .collect(Collectors.groupingBy(InvoiceItem::getProductName,
                        Collectors.summingInt(InvoiceItem::getQuantity)))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------ text view

    public String formatTaxSummary() {
        List<TaxSummaryRow> rows = taxWiseSummary();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-8s %12s %10s %10s %10s %10s %12s%n",
                "GST %", "Taxable", "CGST", "SGST", "IGST", "Tax", "Total"));
        sb.append("-".repeat(78)).append('\n');
        for (TaxSummaryRow r : rows) {
            sb.append(String.format("%-8.1f %12.2f %10.2f %10.2f %10.2f %10.2f %12.2f%n",
                    r.getGstRate(), r.getTaxableValue(), r.getCgst(), r.getSgst(), r.getIgst(),
                    r.getTotalTax(), r.getInvoiceValue()));
        }
        sb.append("-".repeat(78)).append('\n');
        sb.append(String.format("Total tax collected: Rs %.2f | Total sales: Rs %.2f%n",
                totalTaxCollected(), totalSales()));
        return sb.toString();
    }

    // -------------------------------------------------------------- exports

    /** One row per invoice (cancelled ones included, with their status). */
    public void exportInvoicesCsv(Path file) throws StorageException {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"InvoiceNo", "Date", "Customer", "CustomerGSTIN", "SupplyType", "Status",
                "TaxableValue", "CGST", "SGST", "IGST", "TotalTax", "GrandTotal"});
        for (Invoice inv : billing.listInvoices()) {
            rows.add(new String[]{inv.getInvoiceNo(), inv.getDate().toString(), inv.getCustomer().getName(),
                    inv.getCustomer().getGstin(), inv.getGstType().name(), inv.getStatus().name(),
                    money(inv.getTaxableTotal()), money(inv.getCgstTotal()), money(inv.getSgstTotal()),
                    money(inv.getIgstTotal()), money(inv.getTotalTax()), money(inv.getGrandTotal())});
        }
        FileExporter.writeCsv(file, rows);
    }

    /** Tax-wise summary with a TOTAL row. */
    public void exportTaxSummaryCsv(Path file) throws StorageException {
        List<TaxSummaryRow> summary = taxWiseSummary();
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"GSTRate", "TaxableValue", "CGST", "SGST", "IGST", "TotalTax", "InvoiceValue"});
        for (TaxSummaryRow r : summary) {
            rows.add(new String[]{String.valueOf(r.getGstRate()), money(r.getTaxableValue()), money(r.getCgst()),
                    money(r.getSgst()), money(r.getIgst()), money(r.getTotalTax()), money(r.getInvoiceValue())});
        }
        rows.add(new String[]{"TOTAL",
                money(summary.stream().mapToDouble(TaxSummaryRow::getTaxableValue).sum()),
                money(summary.stream().mapToDouble(TaxSummaryRow::getCgst).sum()),
                money(summary.stream().mapToDouble(TaxSummaryRow::getSgst).sum()),
                money(summary.stream().mapToDouble(TaxSummaryRow::getIgst).sum()),
                money(summary.stream().mapToDouble(TaxSummaryRow::getTotalTax).sum()),
                money(summary.stream().mapToDouble(TaxSummaryRow::getInvoiceValue).sum())});
        FileExporter.writeCsv(file, rows);
    }

    /** Saves the printable invoice as a .txt file. */
    public void exportInvoiceText(Invoice invoice, Path file) throws StorageException {
        FileExporter.writeText(file,
                InvoicePrinter.format(invoice, billing.getBusinessName(), billing.getBusinessState()));
    }

    private static String money(double value) {
        return String.format("%.2f", value);
    }
}
