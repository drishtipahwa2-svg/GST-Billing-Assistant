package com.gstbilling.util;

import com.gstbilling.model.GstType;

/**
 * Core GST logic (educational, uses the rates configured in the app).
 *
 *   Intrastate : CGST = SGST = taxable * rate / 2 / 100
 *   Interstate : IGST = taxable * rate / 100
 */
public final class GstCalculator {

    private GstCalculator() { }

    /** Decides CGST+SGST vs IGST by comparing seller state and customer state. */
    public static GstType determineType(String sellerState, String customerState) {
        boolean sameState = sellerState.trim().equalsIgnoreCase(customerState.trim());
        return sameState ? GstType.INTRASTATE : GstType.INTERSTATE;
    }

    public static TaxBreakup calculate(double taxableValue, double ratePercent, GstType type) {
        if (type == GstType.INTRASTATE) {
            double half = Money.round2(taxableValue * ratePercent / 100.0 / 2.0);
            return new TaxBreakup(half, half, 0.0);
        }
        double igst = Money.round2(taxableValue * ratePercent / 100.0);
        return new TaxBreakup(0.0, 0.0, igst);
    }

    /** Result holder: the three GST components of one line. */
    public static class TaxBreakup {
        private final double cgst;
        private final double sgst;
        private final double igst;

        public TaxBreakup(double cgst, double sgst, double igst) {
            this.cgst = cgst;
            this.sgst = sgst;
            this.igst = igst;
        }

        public double getCgst() { return cgst; }
        public double getSgst() { return sgst; }
        public double getIgst() { return igst; }

        public double getTotal() {
            return Money.round2(cgst + sgst + igst);
        }
    }
}
