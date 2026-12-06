package com.gstbilling.service;

import com.gstbilling.exception.InvalidGstRateException;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Configurable GST rates.
 *  - allowedSlabs  : the set of rates the shop is allowed to use
 *  - categoryRates : HashMap  category -> rate  (predefined SAMPLE rates for learning)
 *
 * These are sample rates for educational use. Change them here (or from the menu)
 * if the government rates change - no other code needs to be touched.
 */
public class GstRateConfig {

    private final Set<Double> allowedSlabs = new TreeSet<>(Arrays.asList(0.0, 5.0, 18.0, 40.0));
    private final Map<String, Double> categoryRates = new HashMap<>();

    public GstRateConfig() {
        categoryRates.put("ESSENTIALS", 0.0);
        categoryRates.put("GROCERY", 5.0);
        categoryRates.put("CLOTHING", 5.0);
        categoryRates.put("ELECTRONICS", 18.0);
        categoryRates.put("SERVICES", 18.0);
        categoryRates.put("LUXURY", 40.0);
    }

    public double getRate(String category) throws InvalidGstRateException {
        Double rate = categoryRates.get(category.trim().toUpperCase());
        if (rate == null) {
            throw new InvalidGstRateException("No GST rate configured for category: " + category
                    + ". Known categories: " + new TreeSet<>(categoryRates.keySet()));
        }
        return rate;
    }

    /** Sets / changes the rate of a category. The rate must be one of the allowed slabs. */
    public void setCategoryRate(String category, double rate) throws InvalidGstRateException {
        validateRate(rate);
        categoryRates.put(category.trim().toUpperCase(), rate);
    }

    /** Adds a new allowed slab (for example 3.0 or 12.0). */
    public void addSlab(double rate) throws InvalidGstRateException {
        if (rate < 0 || rate > 100) {
            throw new InvalidGstRateException("GST rate must be between 0 and 100, got " + rate);
        }
        allowedSlabs.add(rate);
    }

    public void validateRate(double rate) throws InvalidGstRateException {
        if (!allowedSlabs.contains(rate)) {
            throw new InvalidGstRateException("GST rate " + rate + "% is not an allowed slab. Allowed: "
                    + allowedSlabs);
        }
    }

    public Set<Double> getAllowedSlabs() {
        return Collections.unmodifiableSet(allowedSlabs);
    }

    public Map<String, Double> getCategoryRates() {
        return Collections.unmodifiableMap(categoryRates);
    }
}
