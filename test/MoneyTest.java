package com.ahmed.invoicegenerator;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

/**
 * JVM unit checks for the invoice maths (Money has no Android imports).
 * Run: javac -d /tmp/mt src/.../Money.java test/MoneyTest.java && java -cp /tmp/mt com.ahmed.invoicegenerator.MoneyTest
 */
public class MoneyTest {

    private static int passed = 0;

    private static void check(String name, Object actual, Object expected) {
        String a = String.valueOf(actual);
        String e = String.valueOf(expected);
        if (!a.equals(e)) {
            throw new AssertionError(name + ": expected <" + e + "> but got <" + a + ">");
        }
        passed++;
        System.out.println("PASS " + name + " = " + a);
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    public static void main(String[] args) {
        // Line totals, decimal-safe
        check("line 2 x 1500", Money.lineTotal(bd("2"), bd("1500")), "3000.00");
        check("line 0.1 x 0.3 (float trap)", Money.lineTotal(bd("0.1"), bd("0.3")), "0.03");
        check("line 3 x 33.335 rounds half up", Money.lineTotal(bd("3"), bd("33.335")), "100.01");
        check("line blank qty", Money.lineTotal(Money.parse(""), bd("500")), "0.00");

        // Subtotal + 10% discount + 5% tax
        Money.Totals t = Money.calculate(
                Arrays.asList(bd("3000.00"), bd("2000.00")), bd("10"), true, bd("5"));
        check("subtotal", t.subtotal, "5000.00");
        check("10% discount", t.discountAmount, "500.00");
        check("5% tax after discount", t.taxAmount, "225.00");
        check("grand total", t.grandTotal, "4725.00");

        // Fixed discount capped at subtotal
        Money.Totals capped = Money.calculate(
                Collections.singletonList(bd("1000.00")), bd("5000"), false, bd("0"));
        check("fixed discount capped", capped.discountAmount, "1000.00");
        check("total never negative", capped.grandTotal, "0.00");

        // Percent discount over 100 capped
        Money.Totals over = Money.calculate(
                Collections.singletonList(bd("800.00")), bd("150"), true, bd("10"));
        check("percent capped at 100", over.discountAmount, "800.00");
        check("tax on zero is zero", over.taxAmount, "0.00");

        // No discount, no tax
        Money.Totals plain = Money.calculate(
                Arrays.asList(bd("1234.56"), bd("0.44")), bd("0"), true, bd("0"));
        check("plain total", plain.grandTotal, "1235.00");

        // Negative inputs are ignored, not subtracted
        Money.Totals neg = Money.calculate(
                Collections.singletonList(bd("500.00")), bd("-20"), true, bd("-5"));
        check("negative discount ignored", neg.discountAmount, "0.00");
        check("negative tax ignored", neg.taxAmount, "0.00");
        check("negative-input total", neg.grandTotal, "500.00");

        // Parsing
        check("parse commas", Money.parse("1,234.50"), "1234.50");
        check("parse junk", Money.parse("abc"), "0");
        check("parse blank", Money.parse("  "), "0");

        // Formatting
        check("format PKR", Money.format(bd("1234567.5"), "PKR"), "PKR 1,234,567.50");
        check("format USD", Money.format(bd("99.9"), "USD"), "$99.90");
        check("format EUR", Money.format(bd("10"), "EUR"), "\u20AC10.00");
        check("format AED", Money.format(bd("250"), "AED"), "AED 250.00");
        check("format qty whole", Money.formatQty(bd("2.00")), "2");
        check("format qty decimal", Money.formatQty(bd("2.50")), "2.5");

        System.out.println("ALL " + passed + " CHECKS PASSED");
    }
}
