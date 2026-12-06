package com.gstbilling.storage;

import com.gstbilling.exception.StorageException;
import com.gstbilling.model.Customer;
import com.gstbilling.model.GstType;
import com.gstbilling.model.Invoice;
import com.gstbilling.model.InvoiceItem;
import com.gstbilling.model.InvoiceStatus;
import com.gstbilling.model.Product;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC implementation (written for SQLite, a single-file database).
 * Needs the sqlite-jdbc driver jar on the classpath at run time.
 * Every SQL statement uses PreparedStatement (safe against SQL injection).
 */
public class JdbcDataStore implements DataStore {

    private Connection conn;

    public JdbcDataStore(String jdbcUrl) throws StorageException {
        try {
            conn = DriverManager.getConnection(jdbcUrl);
            createTables();
        } catch (SQLException e) {
            throw new StorageException("Could not open database (" + e.getMessage()
                    + "). Is the sqlite-jdbc jar on the classpath?", e);
        }
    }

    private void createTables() throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS customers ("
                    + "id TEXT PRIMARY KEY, name TEXT NOT NULL, gstin TEXT, state TEXT NOT NULL, phone TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS products ("
                    + "id TEXT PRIMARY KEY, name TEXT NOT NULL, hsn TEXT, category TEXT, "
                    + "unit_price REAL NOT NULL, gst_rate REAL NOT NULL)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS invoices ("
                    + "invoice_no TEXT PRIMARY KEY, invoice_date TEXT NOT NULL, customer_id TEXT NOT NULL, "
                    + "gst_type TEXT NOT NULL, status TEXT NOT NULL, cancel_reason TEXT, corrected_from TEXT)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS invoice_items ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, invoice_no TEXT NOT NULL, product_id TEXT, "
                    + "product_name TEXT, hsn TEXT, unit_price REAL, gst_rate REAL, quantity INTEGER, "
                    + "taxable REAL, cgst REAL, sgst REAL, igst REAL)");
        }
    }

    // ------------------------------------------------------------------ save

    @Override
    public void saveCustomer(Customer c) throws StorageException {
        String sql = "INSERT INTO customers (id, name, gstin, state, phone) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getId());
            ps.setString(2, c.getName());
            ps.setString(3, c.getGstin());
            ps.setString(4, c.getState());
            ps.setString(5, c.getPhone());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Could not save customer " + c.getId(), e);
        }
    }

    @Override
    public void saveProduct(Product p) throws StorageException {
        String sql = "INSERT INTO products (id, name, hsn, category, unit_price, gst_rate) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getId());
            ps.setString(2, p.getName());
            ps.setString(3, p.getHsnCode());
            ps.setString(4, p.getCategory());
            ps.setDouble(5, p.getUnitPrice());
            ps.setDouble(6, p.getGstRate());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Could not save product " + p.getId(), e);
        }
    }

    /** Header + all items are written in ONE transaction: either everything or nothing. */
    @Override
    public void saveInvoice(Invoice inv) throws StorageException {
        String headerSql = "INSERT INTO invoices (invoice_no, invoice_date, customer_id, gst_type, status, "
                + "cancel_reason, corrected_from) VALUES (?, ?, ?, ?, ?, ?, ?)";
        String itemSql = "INSERT INTO invoice_items (invoice_no, product_id, product_name, hsn, unit_price, "
                + "gst_rate, quantity, taxable, cgst, sgst, igst) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement head = conn.prepareStatement(headerSql);
                 PreparedStatement item = conn.prepareStatement(itemSql)) {

                head.setString(1, inv.getInvoiceNo());
                head.setString(2, inv.getDate().toString());
                head.setString(3, inv.getCustomer().getId());
                head.setString(4, inv.getGstType().name());
                head.setString(5, inv.getStatus().name());
                head.setString(6, inv.getCancelReason());
                head.setString(7, inv.getCorrectedFrom());
                head.executeUpdate();

                for (InvoiceItem it : inv.getItems()) {
                    item.setString(1, inv.getInvoiceNo());
                    item.setString(2, it.getProductId());
                    item.setString(3, it.getProductName());
                    item.setString(4, it.getHsnCode());
                    item.setDouble(5, it.getUnitPrice());
                    item.setDouble(6, it.getGstRate());
                    item.setInt(7, it.getQuantity());
                    item.setDouble(8, it.getTaxableValue());
                    item.setDouble(9, it.getCgst());
                    item.setDouble(10, it.getSgst());
                    item.setDouble(11, it.getIgst());
                    item.addBatch();
                }
                item.executeBatch();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new StorageException("Could not save invoice " + inv.getInvoiceNo(), e);
        }
    }

    @Override
    public void updateInvoiceStatus(String invoiceNo, InvoiceStatus status, String reason)
            throws StorageException {
        String sql = "UPDATE invoices SET status = ?, cancel_reason = ? WHERE invoice_no = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, reason);
            ps.setString(3, invoiceNo);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Could not update invoice " + invoiceNo, e);
        }
    }

    // ------------------------------------------------------------------ load

    @Override
    public List<Customer> loadCustomers() throws StorageException {
        List<Customer> list = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, gstin, state, phone FROM customers ORDER BY id")) {
            while (rs.next()) {
                list.add(new Customer(rs.getString("id"), rs.getString("name"), rs.getString("gstin"),
                        rs.getString("state"), rs.getString("phone")));
            }
        } catch (SQLException e) {
            throw new StorageException("Could not load customers", e);
        }
        return list;
    }

    @Override
    public List<Product> loadProducts() throws StorageException {
        List<Product> list = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id, name, hsn, category, unit_price, gst_rate FROM products ORDER BY id")) {
            while (rs.next()) {
                list.add(new Product(rs.getString("id"), rs.getString("name"), rs.getString("hsn"),
                        rs.getString("category"), rs.getDouble("unit_price"), rs.getDouble("gst_rate")));
            }
        } catch (SQLException e) {
            throw new StorageException("Could not load products", e);
        }
        return list;
    }

    @Override
    public List<Invoice> loadInvoices(Map<String, Customer> customersById) throws StorageException {
        Map<String, Invoice> byNo = new LinkedHashMap<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM invoices ORDER BY invoice_no")) {
            while (rs.next()) {
                Customer customer = customersById.get(rs.getString("customer_id"));
                if (customer == null) {
                    continue; // orphan row, ignore
                }
                String no = rs.getString("invoice_no");
                byNo.put(no, new Invoice(no,
                        LocalDate.parse(rs.getString("invoice_date")),
                        customer,
                        GstType.valueOf(rs.getString("gst_type")),
                        InvoiceStatus.valueOf(rs.getString("status")),
                        rs.getString("cancel_reason"),
                        rs.getString("corrected_from")));
            }
        } catch (SQLException e) {
            throw new StorageException("Could not load invoices", e);
        }

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM invoice_items ORDER BY id")) {
            while (rs.next()) {
                Invoice inv = byNo.get(rs.getString("invoice_no"));
                if (inv == null) {
                    continue;
                }
                inv.addItem(new InvoiceItem(rs.getString("product_id"), rs.getString("product_name"),
                        rs.getString("hsn"), rs.getDouble("unit_price"), rs.getDouble("gst_rate"),
                        rs.getInt("quantity"), rs.getDouble("taxable"), rs.getDouble("cgst"),
                        rs.getDouble("sgst"), rs.getDouble("igst")));
            }
        } catch (SQLException e) {
            throw new StorageException("Could not load invoice items", e);
        }
        return new ArrayList<>(byNo.values());
    }

    @Override
    public void close() {
        try {
            if (conn != null && !conn.isClosed()) {
                conn.close();
            }
        } catch (SQLException ignored) {
            // nothing sensible to do while shutting down
        }
    }
}
