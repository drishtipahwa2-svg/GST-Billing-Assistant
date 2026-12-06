package com.gstbilling.test;

import com.gstbilling.exception.BillingException;
import com.gstbilling.exception.InvalidGstRateException;
import com.gstbilling.exception.InvalidInvoiceStateException;
import com.gstbilling.exception.ValidationException;
import com.gstbilling.model.Customer;
import com.gstbilling.model.GstType;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.Product;
import com.gstbilling.service.BillingService;
import com.gstbilling.service.GstRateConfig;
import com.gstbilling.service.ReportService;
import com.gstbilling.service.TaxSummaryRow;
import com.gstbilling.storage.InMemoryDataStore;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tiny test runner (no JUnit needed). Run:  java -cp out com.gstbilling.test.SelfTest
 */
public class SelfTest {

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testIntrastateSplitsCgstSgst();
        testInterstateUsesIgst();
        testCancelRemovesFromSummary();
        testCorrectionReplacesInvoice();
        testValidationErrors();
        testRateConfig();
        System.out.println("\nAll " + passed + " checks passed.");
    }

    private static BillingService newService() throws BillingException {
        return new BillingService("Test Shop", "Punjab", new GstRateConfig(), new InMemoryDataStore());
    }

    private static Map<String, Integer> lines(String productId, int qty) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put(productId, qty);
        return m;
    }

    private static void testIntrastateSplitsCgstSgst() throws BillingException {
        BillingService s = newService();
        Customer c = s.registerCustomer("Local", "", "Punjab", "");
        Product p = s.registerProduct("Bulb", "8539", "ELECTRONICS", 100);   // 18%
        Invoice inv = s.createInvoice(c.getId(), lines(p.getId(), 2));       // taxable 200
        check("intrastate type", inv.getGstType() == GstType.INTRASTATE);
        check("taxable 200", inv.getTaxableTotal() == 200.00);
        check("cgst 18", inv.getCgstTotal() == 18.00);
        check("sgst 18", inv.getSgstTotal() == 18.00);
        check("igst 0", inv.getIgstTotal() == 0.00);
        check("grand total 236", inv.getGrandTotal() == 236.00);
    }

    private static void testInterstateUsesIgst() throws BillingException {
        BillingService s = newService();
        Customer c = s.registerCustomer("Far", "", "Delhi", "");
        Product p = s.registerProduct("Bulb", "8539", "ELECTRONICS", 100);
        Invoice inv = s.createInvoice(c.getId(), lines(p.getId(), 2));
        check("interstate type", inv.getGstType() == GstType.INTERSTATE);
        check("igst 36", inv.getIgstTotal() == 36.00);
        check("cgst 0 / sgst 0", inv.getCgstTotal() == 0.0 && inv.getSgstTotal() == 0.0);
        check("grand total 236", inv.getGrandTotal() == 236.00);
    }

    private static void testCancelRemovesFromSummary() throws BillingException {
        BillingService s = newService();
        ReportService r = new ReportService(s);
        Customer c = s.registerCustomer("Local", "", "Punjab", "");
        Product rice = s.registerProduct("Rice", "1006", "GROCERY", 100);      // 5%
        Product bulb = s.registerProduct("Bulb", "8539", "ELECTRONICS", 100);  // 18%
        Invoice a = s.createInvoice(c.getId(), lines(rice.getId(), 1));
        s.createInvoice(c.getId(), lines(bulb.getId(), 1));
        check("two rate rows before cancel", r.taxWiseSummary().size() == 2);

        s.cancelInvoice(a.getInvoiceNo(), "wrong customer");
        List<TaxSummaryRow> rows = r.taxWiseSummary();
        check("one rate row after cancel", rows.size() == 1 && rows.get(0).getGstRate() == 18.0);
        check("record still exists", s.listInvoices().size() == 2);
        check("sales total 118", r.totalSales() == 118.00);

        try {
            s.cancelInvoice(a.getInvoiceNo(), "again");
            check("double cancel rejected", false);
        } catch (InvalidInvoiceStateException e) {
            check("double cancel rejected", true);
        }
    }

    private static void testCorrectionReplacesInvoice() throws BillingException {
        BillingService s = newService();
        Customer c = s.registerCustomer("Local", "", "Punjab", "");
        Product p = s.registerProduct("Bulb", "8539", "ELECTRONICS", 100);
        Invoice old = s.createInvoice(c.getId(), lines(p.getId(), 1));
        Invoice fresh = s.correctInvoice(old.getInvoiceNo(), lines(p.getId(), 3), "qty was wrong");
        check("old cancelled", !old.isActive());
        check("new linked to old", old.getInvoiceNo().equals(fresh.getCorrectedFrom()));
        check("new total 354", fresh.getGrandTotal() == 354.00);

        try {
            s.correctInvoice(old.getInvoiceNo(), lines(p.getId(), 1), "again");
            check("cannot correct cancelled", false);
        } catch (InvalidInvoiceStateException e) {
            check("cannot correct cancelled", true);
        }
    }

    private static void testValidationErrors() throws BillingException {
        BillingService s = newService();
        Customer c = s.registerCustomer("Local", "", "Punjab", "");
        Product p = s.registerProduct("Bulb", "8539", "ELECTRONICS", 100);
        expectFailure("bad GSTIN", () -> s.registerCustomer("X", "BADGSTIN", "Punjab", ""));
        expectFailure("zero quantity", () -> s.createInvoice(c.getId(), lines(p.getId(), 0)));
        expectFailure("unknown product", () -> s.createInvoice(c.getId(), lines("P999", 1)));
        expectFailure("empty invoice", () -> s.createInvoice(c.getId(), new LinkedHashMap<>()));
        expectFailure("negative price", () -> s.registerProduct("Y", "1", "GROCERY", -5));
    }

    private static void testRateConfig() throws BillingException {
        GstRateConfig cfg = new GstRateConfig();
        check("grocery default 5", cfg.getRate("grocery") == 5.0);
        cfg.addSlab(12.0);
        cfg.setCategoryRate("GROCERY", 12.0);
        check("grocery changed to 12", cfg.getRate("GROCERY") == 12.0);
        try {
            cfg.setCategoryRate("GROCERY", 7.0);
            check("rejects non-slab 7", false);
        } catch (InvalidGstRateException e) {
            check("rejects non-slab 7", true);
        }
    }

    // ---- tiny helpers ----

    private interface Action {
        void run() throws BillingException;
    }

    private static void expectFailure(String name, Action action) {
        try {
            action.run();
            check(name + " rejected", false);
        } catch (ValidationException | com.gstbilling.exception.CustomerNotFoundException
                 | com.gstbilling.exception.ProductNotFoundException e) {
            check(name + " rejected", true);
        } catch (BillingException e) {
            check(name + " rejected", true);
        }
    }

    private static void check(String name, boolean condition) {
        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }
        passed++;
        System.out.println("  ok  " + name);
    }
}
