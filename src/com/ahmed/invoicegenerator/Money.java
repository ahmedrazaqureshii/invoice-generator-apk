package com.ahmed.invoicegenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * Decimal-safe invoice maths and currency formatting.
 * Pure Java (no Android imports) so it can be unit-tested on the JVM.
 * All money values are BigDecimal scaled to 2 places, HALF_UP.
 */
public final class Money {

    private Money() {}

    public static final String[] CURRENCIES = {"PKR", "USD", "EUR", "GBP", "AED", "SAR", "INR"};

    /** Parse user input safely. Blank or invalid text becomes zero. */
    public static BigDecimal parse(String text) {
        if (text == null) return BigDecimal.ZERO;
        String t = text.trim().replace(",", "");
        if (t.isEmpty() || t.equals(".") || t.equals("-")) return BigDecimal.ZERO;
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    public static BigDecimal round2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    /** One line: quantity x unit price, rounded to 2 places. */
    public static BigDecimal lineTotal(BigDecimal qty, BigDecimal unitPrice) {
        if (qty == null) qty = BigDecimal.ZERO;
        if (unitPrice == null) unitPrice = BigDecimal.ZERO;
        return round2(qty.multiply(unitPrice));
    }

    public static final class Totals {
        public BigDecimal subtotal = BigDecimal.ZERO;
        public BigDecimal discountAmount = BigDecimal.ZERO;
        public BigDecimal taxAmount = BigDecimal.ZERO;
        public BigDecimal grandTotal = BigDecimal.ZERO;
    }

    /**
     * Full calculation.
     *
     * @param lineTotals   already-rounded line totals
     * @param discountValue percent (0-100) when discountIsPercent, else a fixed amount
     * @param taxPercent   tax percentage applied after discount
     */
    public static Totals calculate(List<BigDecimal> lineTotals,
                                   BigDecimal discountValue,
                                   boolean discountIsPercent,
                                   BigDecimal taxPercent) {
        Totals t = new Totals();
        BigDecimal subtotal = BigDecimal.ZERO;
        if (lineTotals != null) {
            for (BigDecimal lt : lineTotals) {
                if (lt != null) subtotal = subtotal.add(lt);
            }
        }
        t.subtotal = round2(subtotal);

        BigDecimal dv = discountValue == null ? BigDecimal.ZERO : discountValue;
        if (dv.signum() < 0) dv = BigDecimal.ZERO;
        BigDecimal discount;
        if (discountIsPercent) {
            BigDecimal pct = dv.min(new BigDecimal("100"));
            discount = round2(t.subtotal.multiply(pct).divide(new BigDecimal("100"), 10, RoundingMode.HALF_UP));
        } else {
            discount = round2(dv);
        }
        if (discount.compareTo(t.subtotal) > 0) discount = t.subtotal;
        t.discountAmount = discount;

        BigDecimal taxable = t.subtotal.subtract(t.discountAmount);
        BigDecimal tp = taxPercent == null ? BigDecimal.ZERO : taxPercent;
        if (tp.signum() < 0) tp = BigDecimal.ZERO;
        t.taxAmount = round2(taxable.multiply(tp).divide(new BigDecimal("100"), 10, RoundingMode.HALF_UP));
        t.grandTotal = round2(taxable.add(t.taxAmount));
        return t;
    }

    public static String symbol(String currency) {
        if (currency == null) return "PKR ";
        switch (currency) {
            case "USD": return "$";
            case "EUR": return "\u20AC";
            case "GBP": return "\u00A3";
            case "INR": return "\u20B9";
            default: return currency + " "; // PKR, AED, SAR read best as codes
        }
    }

    /** e.g. PKR 1,234.50 / $1,234.50 */
    public static String format(BigDecimal value, String currency) {
        if (value == null) value = BigDecimal.ZERO;
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        boolean negative = value.signum() < 0;
        String num = df.format(value.abs());
        return (negative ? "-" : "") + symbol(currency) + num;
    }

    /** Quantity display: 2 -> "2", 2.50 -> "2.5" */
    public static String formatQty(BigDecimal qty) {
        if (qty == null) return "0";
        BigDecimal q = qty.stripTrailingZeros();
        return q.toPlainString();
    }
}
