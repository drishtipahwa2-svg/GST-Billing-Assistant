package com.gstbilling.util;

import com.gstbilling.model.GstType;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.InvoiceItem;

/** Builds the printable text version of an invoice. */
public final class InvoicePrinter {

    private static final String LINE = "-".repeat(86);

    private InvoicePrinter() { }

    public static String format(Invoice inv, String businessName, String businessState) {
        StringBuilder sb = new StringBuilder();
        sb.append("=".repeat(86)).append('\n');
        sb.append(String.format("TAX INVOICE%s%n", inv.isActive() ? "" : "   *** CANCELLED ***"));
        sb.append("=".repeat(86)).append('\n');
        sb.append(String.format("Seller   : %s (%s)%n", businessName, businessState));
        sb.append(String.format("Invoice  : %s        Date: %s%n", inv.getInvoiceNo(), inv.getDate()));
        sb.append(String.format("Customer : %s (%s)%n", inv.getCustomer().getName(), inv.getCustomer().getState()));
        sb.append(String.format("GSTIN    : %s%n",
                inv.getCustomer().isGstRegistered() ? inv.getCustomer().getGstin() : "Unregistered"));
        sb.append(String.format("Supply   : %s%n", inv.getGstType() == GstType.INTRASTATE
                ? "Intrastate (CGST + SGST)" : "Interstate (IGST)"));
        if (inv.getCorrectedFrom() != null) {
            sb.append(String.format("Replaces : %s%n", inv.getCorrectedFrom()));
        }
        if (!inv.isActive()) {
            sb.append(String.format("Reason   : %s%n", inv.getCancelReason()));
        }
        sb.append(LINE).append('\n');
        sb.append(String.format("%-4s %-18s %-8s %4s %10s %6s %10s %10s%n",
                "No", "Item", "HSN", "Qty", "Rate", "GST%", "Taxable", "Tax"));
        sb.append(LINE).append('\n');

        int n = 1;
        for (InvoiceItem it : inv.getItems()) {
            sb.append(String.format("%-4d %-18.18s %-8s %4d %10.2f %6.1f %10.2f %10.2f%n",
                    n++, it.getProductName(), it.getHsnCode(), it.getQuantity(), it.getUnitPrice(),
                    it.getGstRate(), it.getTaxableValue(), it.getTotalTax()));
        }
        sb.append(LINE).append('\n');
        sb.append(String.format("%-60s %10.2f%n", "Taxable value", inv.getTaxableTotal()));
        if (inv.getGstType() == GstType.INTRASTATE) {
            sb.append(String.format("%-60s %10.2f%n", "CGST", inv.getCgstTotal()));
            sb.append(String.format("%-60s %10.2f%n", "SGST", inv.getSgstTotal()));
        } else {
            sb.append(String.format("%-60s %10.2f%n", "IGST", inv.getIgstTotal()));
        }
        sb.append(String.format("%-60s %10.2f%n", "GRAND TOTAL (Rs)", inv.getGrandTotal()));
        sb.append("=".repeat(86)).append('\n');
        sb.append("Educational project - not for filing on the GST portal.\n");
        return sb.toString();
    }
}
