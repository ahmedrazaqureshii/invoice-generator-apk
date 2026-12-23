package com.ahmed.invoicegenerator;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Date helpers with no Android imports, so drawing code is JVM-testable. */
public final class Dates {

    private Dates() {}

    public static String todayYmd() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String plusDaysYmd(int days) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, days);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    /** yyyy-MM-dd -> 23 Dec 2026 */
    public static String prettyDate(String ymd) {
        if (ymd == null || ymd.isEmpty()) return "";
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd);
            return new SimpleDateFormat("d MMM yyyy", Locale.US).format(d);
        } catch (Exception e) {
            return ymd;
        }
    }
}
