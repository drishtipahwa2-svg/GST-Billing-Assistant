package com.gstbilling.model;

/** A business customer. GSTIN may be empty for an unregistered (B2C) customer. */
public class Customer {

    private final String id;
    private final String name;
    private final String gstin;
    private final String state;
    private final String phone;

    public Customer(String id, String name, String gstin, String state, String phone) {
        this.id = id;
        this.name = name;
        this.gstin = gstin == null ? "" : gstin;
        this.state = state;
        this.phone = phone == null ? "" : phone;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getGstin() { return gstin; }
    public String getState() { return state; }
    public String getPhone() { return phone; }

    public boolean isGstRegistered() {
        return !gstin.isEmpty();
    }

    @Override
    public String toString() {
        return id + " | " + name + " | " + state + " | " + (isGstRegistered() ? gstin : "Unregistered");
    }
}
