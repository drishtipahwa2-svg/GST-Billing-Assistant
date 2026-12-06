# Small Business GST Billing Assistant (JAVA-P049)

Console-based Java project for **Programming in Java (25CSE0202)**.
Register customers and products, create GST invoices (CGST+SGST or IGST), cancel or correct
invoices, and generate tax-wise sales summaries and CSV reports.
*Educational project - it does not file anything on the GST portal.*

## Course concepts used

| Concept | Where |
|---|---|
| OOP (classes, encapsulation, interface, polymorphism, enum, inheritance of exceptions) | `model/`, `storage/DataStore`, `exception/` |
| HashMap | `BillingService` (customers, products, invoices by id), `GstRateConfig` (category -> rate) |
| ArrayList | `Invoice.items`, listing methods |
| Exception handling | custom checked exceptions in `exception/`, handled in `Main` |
| JDBC | `storage/JdbcDataStore` (PreparedStatement, transaction in `saveInvoice`) |
| File handling | `util/FileExporter` (CSV/text export, CSV product import) |
| Streams | `Invoice` totals, `ReportService` (groupingBy, summingDouble, sorted, limit) |

## Project structure

```
src/com/gstbilling/
  Main.java                  console menu
  SampleData.java            demo customers/products
  model/       Customer, Product, Invoice, InvoiceItem, GstType, InvoiceStatus
  exception/   BillingException (base) + 7 specific exceptions
  service/     BillingService, ReportService, GstRateConfig, TaxSummaryRow
  storage/     DataStore (interface), JdbcDataStore, InMemoryDataStore
  util/        GstCalculator, Money, FileExporter, InvoicePrinter
  test/        SelfTest (27 checks, no JUnit needed)
data/sample_products.csv     example file for "Import products from CSV"
```

## How GST is calculated

* Seller state == customer state -> **intrastate**: `CGST = SGST = taxable x rate / 2 / 100`
* Different state -> **interstate**: `IGST = taxable x rate / 100`
* GST rates are *sample, configurable* rates (`GstRateConfig`). Check current official rates before real use.
* Cancelled invoices are kept (status `CANCELLED`) and excluded from summaries.
* Correction = new invoice + old one cancelled, linked by `correctedFrom`.

## Run it (JDK 11+)

```bash
# compile
mkdir out
javac -d out $(find src -name "*.java")      # Windows PowerShell: javac -d out (Get-ChildItem -Recurse src -Filter *.java).FullName

# run WITHOUT database (data lost on exit)
java -cp out com.gstbilling.Main --memory

# run self-tests
java -cp out com.gstbilling.test.SelfTest
```

### Run WITH the database (JDBC + SQLite)

1. Download `sqlite-jdbc-<version>.jar` from the Xerial sqlite-jdbc releases on GitHub / Maven Central
   (newer versions also need `slf4j-api` jar - put both in `lib/`).
2. Run (use `;` instead of `:` on Windows):
```bash
java -cp "out:lib/*" com.gstbilling.Main
```
A file `gst_billing.db` is created; customers, products and invoices are reloaded on the next run.

If the driver is missing, the app prints a warning and continues in memory mode.

## Menu quick demo

`13` load sample data -> `6` create invoice (C001, P001 x2, P003 x3) -> `6` invoice for C002 (interstate, IGST)
-> `9` correct an invoice -> `10` tax-wise summary -> `11` export CSV (`exports/` folder).
