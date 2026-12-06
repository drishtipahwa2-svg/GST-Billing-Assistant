package com.gstbilling.util;

/** Small helper for rounding currency values to 2 decimal places (paise). */
public final class Money {

    private Money() { }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
