package com.gstbilling.model;

import com.gstbilling.util.GstCalculator;
import com.gstbilling.util.Money;

/**
 * One line of an invoice. It stores a SNAPSHOT of the product (name, price, rate)
 * so changing the product later never changes an old invoice.
 */
public class InvoiceItem {

    private final String productId;
    private final String productName;
    private final String hsnCode;
    private final double unitPrice;
    private final double gstRate;
    private final int quantity;
    private final double taxableValue;
    private final double cgst;
    private final double sgst;
    private final double igst;

    /** Full constructor - used when loading an item back from the database. */
    public InvoiceItem(String productId, String productName, String hsnCode,
                       double unitPrice, double gstRate, int quantity,
                       double taxableValue, double cgst, double sgst, double igst) {
        this.productId = productId;
        this.productName = productName;
        this.hsnCode = hsnCode;
        this.unitPrice = unitPrice;
        this.gstRate = gstRate;
        this.quantity = quantity;
        this.taxableValue = taxableValue;
        this.cgst = cgst;
        this.sgst = sgst;
        this.igst = igst;
    }

    /** Factory used when creating a new invoice: calculates taxable value and GST. */
    public static InvoiceItem create(Product product, int quantity, GstType type) {
        double taxable = Money.round2(product.getUnitPrice() * quantity);
        GstCalculator.TaxBreakup tax = GstCalculator.calculate(taxable, product.getGstRate(), type);
        return new InvoiceItem(product.getId(), product.getName(), product.getHsnCode(),
                product.getUnitPrice(), product.getGstRate(), quantity,
                taxable, tax.getCgst(), tax.getSgst(), tax.getIgst());
    }

    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getHsnCode() { return hsnCode; }
    public double getUnitPrice() { return unitPrice; }
    public double getGstRate() { return gstRate; }
    public int getQuantity() { return quantity; }
    public double getTaxableValue() { return taxableValue; }
    public double getCgst() { return cgst; }
    public double getSgst() { return sgst; }
    public double getIgst() { return igst; }

    public double getTotalTax() {
        return Money.round2(cgst + sgst + igst);
    }

    public double getLineTotal() {
        return Money.round2(taxableValue + getTotalTax());
    }
}
