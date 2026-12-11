package com.roomies.wallet;

import java.util.Locale;

public class Money {

    public static final long START_BALANCE = 2000L; // GH₵ 20.00 in pesewas

    public static String format(long pesewas) {
        long cedis = pesewas / 100;
        long rem = Math.abs(pesewas % 100);
        return String.format(Locale.US, "GH₵ %,d.%02d", cedis, rem);
    }

    // Turns text like "12.50" into 1250 pesewas. Returns -1 if invalid.
    public static long parse(String text) {
        try {
            text = text.trim().replace(",", "");
            java.math.BigDecimal bd = new java.math.BigDecimal(text);
            if (bd.signum() <= 0 || bd.scale() > 2) return -1;
            return bd.movePointRight(2).longValueExact();
        } catch (Exception e) {
            return -1;
        }
    }
}
