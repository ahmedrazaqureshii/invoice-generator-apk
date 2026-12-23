package com.ahmed.invoicegenerator;

import android.graphics.Color;

/**
 * Fourteen invoice designs, inspired by common professional invoice layouts.
 * Each template is colours plus layout choices; InvoicePdf does the drawing,
 * so the preview, the exported PDF and the printed page always match.
 *
 * Order matters for saved data: v1 template ids 0..5 keep pointing at the
 * closest v2 design (0 Classic Blue -> Blue Wave, 1 Emerald -> Green Modern,
 * 2 Minimal -> Minimal Grey, 3 Charcoal -> Black Wave, 4 Rose -> Freelance
 * Pink, 5 Amber -> Beige Vintage), so old invoices open safely.
 */
public final class Templates {

    // Header kinds
    public static final int H_WAVE = 0;       // deep colour wave band, big INVOICE
    public static final int H_BAND = 1;       // straight colour band
    public static final int H_TEAL = 2;       // band, company details right
    public static final int H_GREEN = 3;      // white top, logo left, title right
    public static final int H_DETAILED = 4;   // bright band, logo + business right
    public static final int H_FREELANCE = 5;  // pink band, centred title
    public static final int H_HUGE = 6;       // huge black title, logo top-left
    public static final int H_PURPLE = 7;     // purple band, company right
    public static final int H_VINTAGE = 8;    // cream page, huge thin title
    public static final int H_MINIMAL = 9;    // white, logo top-right, thin rule
    public static final int H_ELEGANT = 10;   // white, logo left, thin rules
    public static final int H_STRIPE = 11;    // left colour stripe, white header

    // Parties (billed-to / from / meta) arrangements
    public static final int P_BILL_FROM = 0;
    public static final int P_META_BILL = 1;
    public static final int P_BOXES = 2;
    public static final int P_CLIENT_INFO = 3;
    public static final int P_STANDARD = 4;

    // Table kinds
    public static final int T_STANDARD = 0;   // description, qty, price, amount
    public static final int T_DETAILED = 1;   // #, description, qty, rate, amount
    public static final int T_SERVICE = 2;    // description + detail line, amount
    public static final int T_RULED = 3;      // standard columns, ruled rows only

    // Totals kinds
    public static final int TOT_BAND = 0;     // colour band with TOTAL DUE
    public static final int TOT_BAR = 1;      // subtotal bar + plain total
    public static final int TOT_BIG_BOX = 2;  // big colour box, amount only
    public static final int TOT_PLAIN = 3;    // ruled rows, bold total
    public static final int TOT_GREEN = 4;    // soft box + big total line

    // Footer kinds
    public static final int F_NONE = 0;
    public static final int F_TEAL_BAND = 1;
    public static final int F_BLACK_WAVE = 2;
    public static final int F_THANK_YOU = 4;  // big Thank You bottom-right

    public static class Template {
        public final String name;
        public final int accent;
        public final int accentDark;
        public final int soft;
        public final int pageBg;
        public final int header;
        public final int parties;
        public final int table;
        public final int totals;
        public final int footer;
        public final boolean serif;
        /** Y where the items table starts on page 1 (fixed, for pagination). */
        public final float firstTableTop;
        /** Y limit for content above the footer decoration. */
        public final float contentBottom;

        Template(String name, String accent, String accentDark, String soft, String pageBg,
                 int header, int parties, int table, int totals, int footer,
                 boolean serif, float firstTableTop, float contentBottom) {
            this.name = name;
            this.accent = Color.parseColor(accent);
            this.accentDark = Color.parseColor(accentDark);
            this.soft = Color.parseColor(soft);
            this.pageBg = Color.parseColor(pageBg);
            this.header = header;
            this.parties = parties;
            this.table = table;
            this.totals = totals;
            this.footer = footer;
            this.serif = serif;
            this.firstTableTop = firstTableTop;
            this.contentBottom = contentBottom;
        }
    }

    public static final Template[] ALL = {
            // 0: was v1 Classic Blue
            new Template("Blue Wave", "#0B4F9E", "#063A75", "#DCEBFA", "#FFFFFF",
                    H_WAVE, P_BILL_FROM, T_STANDARD, TOT_BAR, F_THANK_YOU, false, 302, 764),
            // 1: was v1 Emerald
            new Template("Green Modern", "#12A150", "#0B7A3B", "#E2F4E8", "#FFFFFF",
                    H_GREEN, P_BOXES, T_STANDARD, TOT_GREEN, F_NONE, false, 292, 786),
            // 2: was v1 Minimal
            new Template("Minimal Grey", "#4B5563", "#111827", "#F3F4F6", "#FFFFFF",
                    H_MINIMAL, P_STANDARD, T_RULED, TOT_PLAIN, F_NONE, false, 268, 786),
            // 3: was v1 Charcoal
            new Template("Black Wave", "#111827", "#000000", "#E5E7EB", "#FFFFFF",
                    H_HUGE, P_BILL_FROM, T_RULED, TOT_PLAIN, F_BLACK_WAVE, false, 292, 738),
            // 4: was v1 Rose
            new Template("Freelance Pink", "#E6007E", "#B80063", "#FCE4F1", "#FFFFFF",
                    H_FREELANCE, P_CLIENT_INFO, T_SERVICE, TOT_PLAIN, F_NONE, false, 288, 786),
            // 5: was v1 Amber
            new Template("Beige Vintage", "#7A4A21", "#5C3717", "#EFE3D2", "#F3EAD9",
                    H_VINTAGE, P_STANDARD, T_RULED, TOT_PLAIN, F_NONE, true, 292, 786),
            // 6
            new Template("Teal Corporate", "#0E6E8C", "#0A546C", "#DDEEF3", "#FFFFFF",
                    H_TEAL, P_META_BILL, T_RULED, TOT_PLAIN, F_TEAL_BAND, false, 290, 756),
            // 7
            new Template("Blue Detailed", "#0B7BD4", "#075E9E", "#E1F0FB", "#FFFFFF",
                    H_DETAILED, P_BOXES, T_DETAILED, TOT_BAND, F_NONE, false, 292, 786),
            // 8
            new Template("Purple Bold", "#5B21B6", "#4C1D95", "#EDE9FE", "#FFFFFF",
                    H_PURPLE, P_STANDARD, T_RULED, TOT_BIG_BOX, F_NONE, false, 290, 786),
            // 9
            new Template("Purple Elegant", "#7E22CE", "#581C87", "#F3E8FF", "#FFFFFF",
                    H_ELEGANT, P_STANDARD, T_STANDARD, TOT_BAND, F_NONE, true, 274, 786),
            // 10
            new Template("Red Minimal", "#C81E1E", "#991B1B", "#FDECEC", "#FFFFFF",
                    H_MINIMAL, P_STANDARD, T_RULED, TOT_PLAIN, F_NONE, false, 268, 786),
            // 11
            new Template("Orange Minimal", "#EA580C", "#9A3412", "#FFEDD5", "#FFFFFF",
                    H_MINIMAL, P_STANDARD, T_STANDARD, TOT_PLAIN, F_NONE, false, 268, 786),
            // 12: v1 classic band layout kept
            new Template("Classic Blue", "#1D4ED8", "#1E3A8A", "#DBEAFE", "#FFFFFF",
                    H_BAND, P_STANDARD, T_STANDARD, TOT_BAND, F_NONE, false, 286, 786),
            // 13: v1 stripe layout kept
            new Template("Rose Stripe", "#BE123C", "#881337", "#FFE4E6", "#FFFFFF",
                    H_STRIPE, P_STANDARD, T_STANDARD, TOT_BAND, F_NONE, false, 274, 786),
    };

    public static Template get(int index) {
        if (index < 0 || index >= ALL.length) return ALL[0];
        return ALL[index];
    }

    private Templates() {}
}
