package com.gstbilling.model;

/** A product that can be sold. gstRate is a percentage, e.g. 18.0 means 18%. */
public class Product {

    private final String id;
    private final String name;
    private final String hsnCode;
    private final String category;
    private final double unitPrice;
    private final double gstRate;

    public Product(String id, String name, String hsnCode, String category,
                   double unitPrice, double gstRate) {
        this.id = id;
        this.name = name;
        this.hsnCode = hsnCode;
        this.category = category;
        this.unitPrice = unitPrice;
        this.gstRate = gstRate;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getHsnCode() { return hsnCode; }
    public String getCategory() { return category; }
    public double getUnitPrice() { return unitPrice; }
    public double getGstRate() { return gstRate; }

    @Override
    public String toString() {
        return String.format("%s | %s | HSN %s | %s | Rs %.2f | GST %.1f%%",
                id, name, hsnCode, category, unitPrice, gstRate);
    }
}
