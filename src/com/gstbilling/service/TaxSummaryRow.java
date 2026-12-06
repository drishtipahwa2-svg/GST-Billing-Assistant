package com.gstbilling.service;

import com.gstbilling.model.InvoiceItem;
import com.gstbilling.util.Money;

import java.util.List;

/** One row of the tax-wise sales summary: all items sold at the same GST rate. */
public class TaxSummaryRow {

    private final double gstRate;
    private final double taxableValue;
    private final double cgst;
    private final double sgst;
    private final double igst;

    public TaxSummaryRow(double gstRate, List<InvoiceItem> items) {
        this.gstRate = gstRate;
        this.taxableValue = Money.round2(items.stream().mapToDouble(InvoiceItem::getTaxableValue).sum());
        this.cgst = Money.round2(items.stream().mapToDouble(InvoiceItem::getCgst).sum());
        this.sgst = Money.round2(items.stream().mapToDouble(InvoiceItem::getSgst).sum());
        this.igst = Money.round2(items.stream().mapToDouble(InvoiceItem::getIgst).sum());
    }

    public double getGstRate() { return gstRate; }
    public double getTaxableValue() { return taxableValue; }
    public double getCgst() { return cgst; }
    public double getSgst() { return sgst; }
    public double getIgst() { return igst; }

    public double getTotalTax() {
        return Money.round2(cgst + sgst + igst);
    }

    public double getInvoiceValue() {
        return Money.round2(taxableValue + getTotalTax());
    }
}
