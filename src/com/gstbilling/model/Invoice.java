package com.gstbilling.model;

import com.gstbilling.exception.InvalidInvoiceStateException;
import com.gstbilling.util.Money;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A sales invoice: header + list of items. Totals are always calculated from the items. */
public class Invoice {

    private final String invoiceNo;
    private final LocalDate date;
    private final Customer customer;
    private final GstType gstType;
    private final List<InvoiceItem> items = new ArrayList<>();

    private InvoiceStatus status;
    private String cancelReason;          // filled when cancelled / corrected
    private final String correctedFrom;   // invoice number this one replaces (or null)

    public Invoice(String invoiceNo, LocalDate date, Customer customer, GstType gstType,
                   InvoiceStatus status, String cancelReason, String correctedFrom) {
        this.invoiceNo = invoiceNo;
        this.date = date;
        this.customer = customer;
        this.gstType = gstType;
        this.status = status;
        this.cancelReason = cancelReason;
        this.correctedFrom = correctedFrom;
    }

    /** Convenience constructor for a brand-new ACTIVE invoice. */
    public Invoice(String invoiceNo, LocalDate date, Customer customer, GstType gstType,
                   String correctedFrom) {
        this(invoiceNo, date, customer, gstType, InvoiceStatus.ACTIVE, null, correctedFrom);
    }

    public void addItem(InvoiceItem item) {
        items.add(item);
    }

    /** Marks the invoice cancelled. The record is kept (never deleted) for audit. */
    public void cancel(String reason) throws InvalidInvoiceStateException {
        if (status == InvoiceStatus.CANCELLED) {
            throw new InvalidInvoiceStateException("Invoice " + invoiceNo + " is already cancelled.");
        }
        this.status = InvoiceStatus.CANCELLED;
        this.cancelReason = reason;
    }

    public boolean isActive() {
        return status == InvoiceStatus.ACTIVE;
    }

    public String getInvoiceNo() { return invoiceNo; }
    public LocalDate getDate() { return date; }
    public Customer getCustomer() { return customer; }
    public GstType getGstType() { return gstType; }
    public InvoiceStatus getStatus() { return status; }
    public String getCancelReason() { return cancelReason; }
    public String getCorrectedFrom() { return correctedFrom; }

    public List<InvoiceItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    // ---- totals (Java Streams) ----

    public double getTaxableTotal() {
        return Money.round2(items.stream().mapToDouble(InvoiceItem::getTaxableValue).sum());
    }

    public double getCgstTotal() {
        return Money.round2(items.stream().mapToDouble(InvoiceItem::getCgst).sum());
    }

    public double getSgstTotal() {
        return Money.round2(items.stream().mapToDouble(InvoiceItem::getSgst).sum());
    }

    public double getIgstTotal() {
        return Money.round2(items.stream().mapToDouble(InvoiceItem::getIgst).sum());
    }

    public double getTotalTax() {
        return Money.round2(getCgstTotal() + getSgstTotal() + getIgstTotal());
    }

    public double getGrandTotal() {
        return Money.round2(getTaxableTotal() + getTotalTax());
    }
}
