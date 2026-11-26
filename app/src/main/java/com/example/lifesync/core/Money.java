package com.example.lifesync.core;

import androidx.annotation.NonNull;

import java.text.NumberFormat;
import java.util.Locale;

/** PKR formatting: "Rs. 12,500". Amounts are whole rupees (v1 stores them as int). */
public final class Money {
    private static final NumberFormat GROUPED = NumberFormat.getIntegerInstance(Locale.US);

    private Money() {}

    @NonNull
    public static String format(long rupees) {
        String sign = rupees < 0 ? "−" : "";
        return sign + "Rs. " + GROUPED.format(Math.abs(rupees));
    }
}
