package com.ahmed.invoicegenerator;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws an invoice onto any Canvas at A4 size (595 x 842 pt).
 * The same drawing code powers the on-screen preview, the exported PDF
 * (android.graphics.pdf.PdfDocument) and printing, so they always match.
 *
 * The business logo and payment details are profile assets passed in by
 * the caller, so they appear on new and existing invoices alike.
 * Either may be null/empty; every template looks complete without them.
 */
public final class InvoicePdf {

    public static final int PAGE_W = 595;
    public static final int PAGE_H = 842;
    private static final float MARGIN = 48f;
    private static final float TABLE_HEAD_H = 30f;
    private static final float CONTINUATION_TOP = 96f;

    private static final int INK = Color.parseColor("#111827");
    private static final int BODY = Color.parseColor("#4B5563");
    private static final int MUTED = Color.parseColor("#6B7280");
    private static final int FAINT = Color.parseColor("#9CA3AF");
    private static final int LINE = Color.parseColor("#E5E7EB");
    private static final int ZEBRA = Color.parseColor("#F9FAFB");

    private InvoicePdf() {}

    // ---------- Pagination ----------

    private static float leftFor(Templates.Template t) {
        return t.header == Templates.H_STRIPE ? MARGIN + 12 : MARGIN;
    }

    private static float descWidth(Templates.Template t) {
        float left = leftFor(t);
        float right = PAGE_W - MARGIN;
        if (t.table == Templates.T_SERVICE) return right - left - 150;
        if (t.table == Templates.T_DETAILED) return (right - 180) - (left + 48) - 16;
        return (right - 190) - left - 70;
    }

    static float rowHeight(Invoice inv, Templates.Template t, Invoice.Item item) {
        Paint p = paint(t, INK, 11.5f, t.table == Templates.T_SERVICE);
        String name = empty(item.name) ? "Item" : item.name.trim();
        int lines = wrap(name, p, descWidth(t)).size();
        if (t.table == Templates.T_SERVICE) return lines > 1 ? 54f : 42f;
        return lines > 1 ? 42f : 28f;
    }

    /** Height the totals + payment/notes block needs below the table. */
    static float totalsHeight(Invoice inv, Templates.Template t, String payment) {
        Money.Totals totals = inv.totals();
        float right = 18 + 22; // padding + subtotal
        if (totals.discountAmount.signum() > 0) right += 22;
        if (totals.taxAmount.signum() > 0 || Money.parse(inv.taxPercent).signum() > 0) right += 22;
        right += t.totals == Templates.TOT_BIG_BOX ? 66
                : t.totals == Templates.TOT_GREEN ? 54
                : t.totals == Templates.TOT_PLAIN ? 36 : 48;

        Paint body = paint(t, BODY, 11, false);
        float left = 0;
        if (!empty(payment)) {
            left += 20 + Math.min(6, wrap(payment.trim(), body, 238).size()) * 15 + 8;
        }
        if (!empty(inv.notes)) {
            left += 20 + Math.min(6, wrap(inv.notes.trim(), body, 238).size()) * 15 + 8;
        }
        return Math.max(right, left) + 10;
    }

    /** Start item index for each page. A final entry == items.size() means a totals-only page. */
    static List<Integer> pageStarts(Invoice inv, String payment) {
        Templates.Template t = Templates.get(inv.template);
        List<Integer> starts = new ArrayList<>();
        int n = inv.items.size();
        float totalsH = totalsHeight(inv, t, payment);
        int index = 0;
        boolean first = true;
        while (true) {
            starts.add(index);
            float top = (first ? t.firstTableTop : CONTINUATION_TOP) + TABLE_HEAD_H;
            float y = top;
            int pageStart = index;
            while (index < n) {
                float rh = rowHeight(inv, t, inv.items.get(index));
                if (y + rh > t.contentBottom && index > pageStart) break;
                y += rh;
                index++;
            }
            first = false;
            if (index >= n) {
                if (y + totalsH <= t.contentBottom) break;
                // Totals do not fit after the last rows. If this page holds
                // several rows, move the last two to a fresh page with the
                // totals instead of orphaning the totals on their own page.
                int rowsHere = n - pageStart;
                if (rowsHere > 2) {
                    starts.add(n - 2);
                } else {
                    starts.add(n); // totals-only page
                }
                break;
            }
        }
        return starts;
    }

    public static int pageCount(Invoice inv, String payment) {
        return pageStarts(inv, payment).size();
    }

    public static int pageCount(Invoice inv) {
        return pageCount(inv, inv.paymentDetails);
    }

    // ---------- Outputs ----------

    public static void writePdf(Invoice inv, Bitmap logo, String payment, OutputStream out)
            throws IOException {
        PdfDocument doc = new PdfDocument();
        int pages = pageCount(inv, payment);
        for (int i = 0; i < pages; i++) {
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, i + 1).create();
            PdfDocument.Page page = doc.startPage(info);
            drawPage(page.getCanvas(), inv, i, logo, payment);
            doc.finishPage(page);
        }
        doc.writeTo(out);
        doc.close();
    }

    public static void writePdf(Invoice inv, OutputStream out) throws IOException {
        writePdf(inv, null, inv.paymentDetails, out);
    }

    /** High-resolution bitmap for the in-app preview. */
    public static Bitmap renderBitmap(Invoice inv, int pageIndex, Bitmap logo, String payment) {
        Bitmap bmp = Bitmap.createBitmap(PAGE_W * 2, PAGE_H * 2, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.scale(2f, 2f);
        drawPage(canvas, inv, pageIndex, logo, payment);
        return bmp;
    }

    public static Bitmap renderBitmap(Invoice inv, int pageIndex) {
        return renderBitmap(inv, pageIndex, null, inv.paymentDetails);
    }

    // ---------- Paint / text helpers ----------

    private static Paint paint(Templates.Template t, int color, float size, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTextSize(size);
        Typeface base = (t != null && t.serif) ? Typeface.SERIF : Typeface.SANS_SERIF;
        p.setTypeface(bold ? Typeface.create(base, Typeface.BOLD) : base);
        return p;
    }

    private static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        return p;
    }

    private static String fit(String text, Paint p, float maxWidth) {
        if (text == null) return "";
        if (p.measureText(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        int end = text.length();
        while (end > 0 && p.measureText(text.substring(0, end) + ellipsis) > maxWidth) end--;
        return text.substring(0, end) + ellipsis;
    }

    /** Paint shrunk (down to minSize) so text fits maxWidth, then ellipsised by fit(). */
    private static Paint fitPaint(Templates.Template t, int color, float size, boolean bold,
                                  String text, float maxWidth, float minSize) {
        Paint p = paint(t, color, size, bold);
        while (size > minSize && p.measureText(text) > maxWidth) {
            size -= 1f;
            p.setTextSize(size);
        }
        return p;
    }

    private static void drawRight(Canvas c, String text, float rightX, float y, Paint p) {
        c.drawText(text, rightX - p.measureText(text), y, p);
    }

    private static void drawCenter(Canvas c, String text, float centerX, float y, Paint p) {
        c.drawText(text, centerX - p.measureText(text) / 2f, y, p);
    }

    static List<String> wrap(String text, Paint p, float maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null) return lines;
        for (String paragraph : text.split("\n")) {
            String[] words = paragraph.trim().split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (word.isEmpty()) continue;
                // Break a single word that is wider than the column.
                while (p.measureText(word) > maxWidth && word.length() > 1) {
                    int cut = word.length() - 1;
                    while (cut > 1 && p.measureText(word.substring(0, cut)) > maxWidth) cut--;
                    if (current.length() > 0) {
                        lines.add(current.toString());
                        current = new StringBuilder();
                    }
                    lines.add(word.substring(0, cut));
                    word = word.substring(cut);
                }
                String trial = current.length() == 0 ? word : current + " " + word;
                if (p.measureText(trial) > maxWidth && current.length() > 0) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(trial);
                }
            }
            if (current.length() > 0) lines.add(current.toString());
        }
        return lines;
    }

    /** Wrap to at most maxLines, ellipsising the last kept line if truncated. */
    private static List<String> wrapCapped(String text, Paint p, float maxWidth, int maxLines) {
        List<String> lines = wrap(text, p, maxWidth);
        if (lines.size() <= maxLines) return lines;
        List<String> kept = new ArrayList<>(lines.subList(0, maxLines));
        String last = kept.get(maxLines - 1);
        kept.set(maxLines - 1, fit(last + " \u2026", p, maxWidth));
        return kept;
    }

    private static boolean empty(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String bizName(Invoice inv) {
        return empty(inv.businessName) ? "Your Business" : inv.businessName.trim();
    }

    private static String joinNonEmpty(String a, String b) {
        StringBuilder sb = new StringBuilder();
        if (!empty(a)) sb.append(a.trim());
        if (!empty(b)) {
            if (sb.length() > 0) sb.append("  |  ");
            sb.append(b.trim());
        }
        return sb.toString();
    }

    /**
     * Draw the logo inside a box, aspect preserved, never stretched.
     * align: 0 left, 1 centre, 2 right. backing puts a white rounded card
     * behind it so dark logos stay visible on colour bands.
     * Returns the drawn width, or 0 when there is no logo.
     */
    private static float drawLogo(Canvas c, Bitmap logo, float x, float y, float maxW, float maxH,
                                  int align, boolean backing) {
        if (logo == null || logo.getWidth() <= 0 || logo.getHeight() <= 0) return 0;
        float scale = Math.min(maxW / logo.getWidth(), maxH / logo.getHeight());
        float dw = logo.getWidth() * scale;
        float dh = logo.getHeight() * scale;
        float dx = align == 0 ? x : align == 2 ? x + maxW - dw : x + (maxW - dw) / 2f;
        float dy = y + (maxH - dh) / 2f;
        if (backing) {
            Paint card = fill(Color.WHITE);
            c.drawRoundRect(new RectF(dx - 7, dy - 7, dx + dw + 7, dy + dh + 7), 9, 9, card);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(logo, null, new RectF(dx, dy, dx + dw, dy + dh), p);
        return dw;
    }

    // ---------- Page ----------

    public static void drawPage(Canvas canvas, Invoice inv, int pageIndex, Bitmap logo, String payment) {
        Templates.Template t = Templates.get(inv.template);
        List<Integer> starts = pageStarts(inv, payment);
        int pages = starts.size();
        if (pageIndex < 0) pageIndex = 0;
        if (pageIndex >= pages) pageIndex = pages - 1;
        boolean firstPage = pageIndex == 0;
        boolean lastPage = pageIndex == pages - 1;
        int startItem = starts.get(pageIndex);
        int endItem = lastPage ? inv.items.size()
                : Math.min(starts.get(pageIndex + 1), inv.items.size());
        boolean totalsOnly = startItem >= inv.items.size() && inv.items.size() > 0;

        canvas.drawColor(t.pageBg);
        float left = leftFor(t);
        float right = PAGE_W - MARGIN;
        if (t.header == Templates.H_STRIPE) {
            canvas.drawRect(0, 0, 14, PAGE_H, fill(t.accent));
        }

        float y;
        if (firstPage) {
            drawHeader(canvas, inv, t, left, right, logo);
            drawParties(canvas, inv, t, left, right);
            y = t.firstTableTop;
        } else {
            drawContinuationHeader(canvas, inv, t, left, right, logo);
            y = CONTINUATION_TOP;
        }

        if (!totalsOnly) {
            y = drawTable(canvas, inv, t, left, right, y, startItem, endItem);
        } else {
            y = CONTINUATION_TOP;
        }

        if (lastPage) {
            drawTotalsAndNotes(canvas, inv, t, left, right, y + 18, payment);
        }

        drawFooter(canvas, inv, t, left, right, pageIndex, pages, lastPage);
    }

    private static void drawContinuationHeader(Canvas c, Invoice inv, Templates.Template t,
                                               float left, float right, Bitmap logo) {
        float x = left;
        float logoW = drawLogo(c, logo, left, 34, 84, 34, 0, false);
        if (logoW > 0) x = left + logoW + 14;
        Paint small = paint(t, t.accentDark, 13, true);
        c.drawText(fit("Invoice " + inv.number + "  (continued)", small, right - x - 196), x, 58, small);
        Paint biz = paint(t, MUTED, 10.5f, false);
        drawRight(c, fit(bizName(inv), biz, 186), right, 58, biz);
        c.drawRect(left, 72, right, 74, fill(t.accent));
    }

    private static void drawFooter(Canvas c, Invoice inv, Templates.Template t,
                                   float left, float right, int pageIndex, int pages, boolean lastPage) {
        String pageText = "Page " + (pageIndex + 1) + " of " + pages;
        if (t.footer == Templates.F_TEAL_BAND) {
            c.drawRect(0, PAGE_H - 50, PAGE_W, PAGE_H, fill(t.accent));
            Paint white = paint(t, Color.WHITE, 12, true);
            drawCenter(c, "Thank you for your business", PAGE_W / 2f, PAGE_H - 20, white);
            Paint small = paint(t, Color.parseColor("#DDEEF3"), 9, false);
            c.drawText(fit(bizName(inv), small, 128), MARGIN, PAGE_H - 20, small);
            drawRight(c, pageText, right, PAGE_H - 20, small);
            return;
        }
        if (t.footer == Templates.F_BLACK_WAVE) {
            Path wave = new Path();
            wave.moveTo(0, PAGE_H - 64);
            wave.quadTo(PAGE_W * 0.35f, PAGE_H - 108, PAGE_W * 0.62f, PAGE_H - 78);
            wave.quadTo(PAGE_W * 0.85f, PAGE_H - 54, PAGE_W, PAGE_H - 88);
            wave.lineTo(PAGE_W, PAGE_H);
            wave.lineTo(0, PAGE_H);
            wave.close();
            c.drawPath(wave, fill(Color.parseColor("#374151")));
            Path wave2 = new Path();
            wave2.moveTo(0, PAGE_H - 40);
            wave2.quadTo(PAGE_W * 0.4f, PAGE_H - 76, PAGE_W * 0.7f, PAGE_H - 52);
            wave2.quadTo(PAGE_W * 0.88f, PAGE_H - 36, PAGE_W, PAGE_H - 58);
            wave2.lineTo(PAGE_W, PAGE_H);
            wave2.lineTo(0, PAGE_H);
            wave2.close();
            c.drawPath(wave2, fill(Color.BLACK));
            Paint white = paint(t, Color.WHITE, 13, true);
            c.drawText("Thank you", left, PAGE_H - 24, white);
            Paint small = paint(t, Color.parseColor("#D1D5DB"), 9, false);
            drawRight(c, pageText, right, PAGE_H - 24, small);
            return;
        }
        if (t.footer == Templates.F_THANK_YOU && lastPage) {
            Paint thanks = paint(t, INK, 25, true);
            drawRight(c, "Thank You!", right, PAGE_H - 48, thanks);
        }
        Paint foot = paint(t, FAINT, 9, false);
        c.drawText(fit(bizName(inv), foot, 300), left, PAGE_H - 24, foot);
        drawRight(c, pageText, right, PAGE_H - 24, foot);
    }

    // ---------- Headers ----------

    private static void drawHeader(Canvas c, Invoice inv, Templates.Template t,
                                   float left, float right, Bitmap logo) {
        switch (t.header) {
            case Templates.H_WAVE: {
                Path wave = new Path();
                wave.moveTo(0, 0);
                wave.lineTo(PAGE_W, 0);
                wave.lineTo(PAGE_W, 92);
                wave.quadTo(PAGE_W * 0.66f, 140, PAGE_W * 0.40f, 114);
                wave.quadTo(PAGE_W * 0.18f, 92, 0, 126);
                wave.close();
                c.drawPath(wave, fill(t.accent));
                Path shade = new Path();
                shade.moveTo(0, 0);
                shade.lineTo(PAGE_W, 0);
                shade.lineTo(PAGE_W, 62);
                shade.quadTo(PAGE_W * 0.6f, 104, PAGE_W * 0.34f, 82);
                shade.quadTo(PAGE_W * 0.15f, 64, 0, 92);
                shade.close();
                Paint shadePaint = fill(t.accentDark);
                shadePaint.setAlpha(110);
                c.drawPath(shade, shadePaint);

                float logoW = drawLogo(c, logo, MARGIN, 20, 104, 54, 0, true);
                float titleX = logoW > 0 ? MARGIN + logoW + 24 : MARGIN;
                Paint title = paint(t, Color.WHITE, 33, true);
                c.drawText("INVOICE", titleX, 62, title);
                if (logoW == 0) {
                    Paint biz = paint(t, Color.parseColor("#BFDBFE"), 12, true);
                    c.drawText(fit(bizName(inv), biz, 300), MARGIN, 88, biz);
                }
                Paint num = paint(t, Color.WHITE, 12.5f, true);
                drawRight(c, "NO: " + inv.number, right, 56, num);
                Paint date = paint(t, Color.parseColor("#BFDBFE"), 11, false);
                drawRight(c, Dates.prettyDate(inv.issueDate), right, 76, date);
                break;
            }
            case Templates.H_TEAL: {
                c.drawRect(0, 0, PAGE_W, 104, fill(t.accent));
                c.drawRect(0, 98, PAGE_W, 104, fill(t.accentDark));
                Paint title = paint(t, Color.WHITE, 32, true);
                c.drawText("INVOICE", MARGIN, 66, title);
                float logoW = drawLogo(c, logo, right - 96, 16, 96, 50, 2, true);
                float textRight = logoW > 0 ? right - logoW - 24 : right;
                Paint name = fitPaint(t, Color.WHITE, 15, true, bizName(inv), 250, 10);
                drawRight(c, fit(bizName(inv), name, 250), textRight, 38, name);
                Paint contact = paint(t, Color.parseColor("#DDEEF3"), 10.5f, false);
                float cy = 56;
                if (!empty(inv.businessAddress)) {
                    drawRight(c, fit(inv.businessAddress.trim(), contact, 250), textRight, cy, contact);
                    cy += 15;
                }
                if (!empty(inv.businessPhone) && cy <= 92) {
                    drawRight(c, fit(inv.businessPhone.trim(), contact, 250), textRight, cy, contact);
                    cy += 15;
                }
                if (!empty(inv.businessEmail) && cy <= 94) {
                    drawRight(c, fit(inv.businessEmail.trim(), contact, 250), textRight, cy, contact);
                }
                break;
            }
            case Templates.H_GREEN: {
                float logoW = drawLogo(c, logo, left, 28, 150, 54, 0, false);
                Paint title = paint(t, t.accent, 30, true);
                drawRight(c, "INVOICE", right, 62, title);
                Paint num = paint(t, MUTED, 11.5f, false);
                drawRight(c, inv.number, right, 84, num);
                float nameY = logoW > 0 ? 104 : 60;
                Paint name = fitPaint(t, t.accentDark, 17, true, bizName(inv), 300, 12);
                c.drawText(fit(bizName(inv), name, 300), left, nameY, name);
                Paint contact = paint(t, MUTED, 10.5f, false);
                String line1 = joinNonEmpty(inv.businessEmail, inv.businessPhone);
                if (!empty(line1)) c.drawText(fit(line1, contact, 320), left, nameY + 17, contact);
                break;
            }
            case Templates.H_DETAILED: {
                c.drawRect(0, 0, PAGE_W, 104, fill(t.accent));
                c.drawRect(0, 98, PAGE_W, 104, fill(t.accentDark));
                float logoW = drawLogo(c, logo, MARGIN, 18, 104, 52, 0, true);
                float titleX = logoW > 0 ? MARGIN + logoW + 24 : MARGIN;
                Paint title = paint(t, Color.WHITE, 28, true);
                c.drawText("INVOICE", titleX, 60, title);
                Paint num = paint(t, Color.parseColor("#D6EAF8"), 11.5f, false);
                c.drawText(inv.number, titleX, 82, num);
                Paint name = fitPaint(t, Color.WHITE, 15, true, bizName(inv), 240, 10);
                drawRight(c, fit(bizName(inv), name, 240), right, 40, name);
                Paint contact = paint(t, Color.parseColor("#D6EAF8"), 10.5f, false);
                float cy = 58;
                if (!empty(inv.businessAddress)) {
                    drawRight(c, fit(inv.businessAddress.trim(), contact, 240), right, cy, contact);
                    cy += 15;
                }
                if (!empty(inv.businessPhone) && cy <= 94) {
                    drawRight(c, fit(inv.businessPhone.trim(), contact, 240), right, cy, contact);
                    cy += 15;
                }
                if (!empty(inv.businessEmail) && cy <= 96) {
                    drawRight(c, fit(inv.businessEmail.trim(), contact, 240), right, cy, contact);
                }
                break;
            }
            case Templates.H_FREELANCE: {
                c.drawRect(0, 0, PAGE_W, 62, fill(t.accent));
                drawLogo(c, logo, MARGIN, 9, 92, 44, 0, true);
                Paint title = paint(t, Color.WHITE, 20, true);
                title.setLetterSpacing(0.06f);
                drawCenter(c, "FREELANCE INVOICE", PAGE_W / 2f, 40, title);
                Paint num = paint(t, Color.WHITE, 11, true);
                drawRight(c, inv.number, right, 40, num);
                break;
            }
            case Templates.H_HUGE: {
                float logoW = drawLogo(c, logo, left, 26, 132, 46, 0, false);
                if (logoW == 0) {
                    Paint name = fitPaint(t, INK, 15, true, bizName(inv), 280, 11);
                    c.drawText(fit(bizName(inv), name, 280), left, 52, name);
                }
                Paint num = paint(t, MUTED, 11.5f, true);
                drawRight(c, "NO. " + inv.number, right, 48, num);
                Paint title = paint(t, Color.BLACK, 52, true);
                c.drawText("INVOICE", left, 122, title);
                Paint date = paint(t, MUTED, 11.5f, false);
                drawRight(c, "Date: " + Dates.prettyDate(inv.issueDate), right, 118, date);
                break;
            }
            case Templates.H_PURPLE: {
                c.drawRect(0, 0, PAGE_W, 104, fill(t.accent));
                float logoW = drawLogo(c, logo, MARGIN, 18, 96, 52, 0, true);
                float titleX = logoW > 0 ? MARGIN + logoW + 24 : MARGIN;
                Paint title = paint(t, Color.WHITE, 30, true);
                c.drawText("Invoice", titleX, 66, title);
                Paint name = fitPaint(t, Color.WHITE, 15, true, bizName(inv), 250, 10);
                drawRight(c, fit(bizName(inv), name, 250), right, 40, name);
                Paint contact = paint(t, Color.parseColor("#EDE9FE"), 10.5f, false);
                float cy = 58;
                if (!empty(inv.businessAddress)) {
                    drawRight(c, fit(inv.businessAddress.trim(), contact, 250), right, cy, contact);
                    cy += 15;
                }
                if (!empty(inv.businessPhone) && cy <= 94) {
                    drawRight(c, fit(inv.businessPhone.trim(), contact, 250), right, cy, contact);
                    cy += 15;
                }
                if (!empty(inv.businessEmail) && cy <= 96) {
                    drawRight(c, fit(inv.businessEmail.trim(), contact, 250), right, cy, contact);
                }
                break;
            }
            case Templates.H_VINTAGE: {
                drawLogo(c, logo, right - 124, 24, 124, 48, 2, false);
                Paint name = fitPaint(t, t.accentDark, 14, true, bizName(inv).toUpperCase(), 310, 9);
                name.setLetterSpacing(0.08f);
                c.drawText(fit(bizName(inv).toUpperCase(), name, 310), left, 46, name);
                Paint contact = paint(t, BODY, 10.5f, false);
                String line1 = joinNonEmpty(inv.businessEmail, inv.businessPhone);
                if (!empty(line1)) c.drawText(fit(line1, contact, 320), left, 64, contact);
                Paint title = paint(t, t.accentDark, 56, false);
                title.setLetterSpacing(0.10f);
                c.drawText("INVOICE", left, 130, title);
                c.drawRect(left, 146, right, 147.5f, fill(t.accent));
                break;
            }
            case Templates.H_ELEGANT: {
                float logoW = drawLogo(c, logo, left, 26, 144, 54, 0, false);
                if (logoW == 0) {
                    Paint name = fitPaint(t, t.accentDark, 21, true, bizName(inv), 280, 13);
                    c.drawText(fit(bizName(inv), name, 280), left, 58, name);
                }
                Paint title = paint(t, t.accent, 30, true);
                drawRight(c, "INVOICE", right, 60, title);
                Paint num = paint(t, MUTED, 11.5f, false);
                drawRight(c, inv.number, right, 82, num);
                Paint contact = paint(t, MUTED, 10.5f, false);
                String line1 = joinNonEmpty(inv.businessEmail, inv.businessPhone);
                float cy = logoW > 0 ? 102 : 82;
                if (!empty(line1)) { c.drawText(fit(line1, contact, 320), left, cy, contact); cy += 15; }
                if (!empty(inv.businessAddress)) {
                    c.drawText(fit(inv.businessAddress.trim(), contact, 320), left, cy, contact);
                }
                c.drawRect(left, 124, right, 126, fill(t.accent));
                c.drawRect(left, 130, right, 131, fill(t.soft));
                break;
            }
            case Templates.H_STRIPE: {
                drawLogo(c, logo, right - 124, 26, 124, 50, 2, false);
                Paint name = fitPaint(t, t.accentDark, 22, true, bizName(inv), 340, 11);
                c.drawText(fit(bizName(inv), name, 340), left, 58, name);
                Paint contact = paint(t, MUTED, 10.5f, false);
                float cy = 80;
                String line1 = joinNonEmpty(inv.businessEmail, inv.businessPhone);
                if (!empty(line1)) { c.drawText(fit(line1, contact, 320), left, cy, contact); cy += 16; }
                if (!empty(inv.businessAddress)) {
                    c.drawText(fit(inv.businessAddress.trim(), contact, 320), left, cy, contact);
                }
                Paint title = paint(t, t.accent, 26, true);
                drawRight(c, "INVOICE", right, 112, title);
                Paint num = paint(t, MUTED, 11.5f, false);
                drawRight(c, inv.number, right, 132, num);
                c.drawRect(left, 146, right, 149, fill(t.accent));
                break;
            }
            case Templates.H_MINIMAL:
            default: {
                c.drawRect(0, 0, PAGE_W, 6, fill(t.accent));
                drawLogo(c, logo, right - 130, 22, 130, 52, 2, false);
                Paint title = paint(t, INK, 22, true);
                c.drawText("Invoice", left, 54, title);
                Paint name = fitPaint(t, t.accentDark, 15, true, bizName(inv), 300, 11);
                c.drawText(fit(bizName(inv), name, 300), left, 82, name);
                Paint contact = paint(t, MUTED, 10.5f, false);
                float cy = 100;
                String line1 = joinNonEmpty(inv.businessEmail, inv.businessPhone);
                if (!empty(line1)) { c.drawText(fit(line1, contact, 320), left, cy, contact); cy += 15; }
                if (!empty(inv.businessAddress)) {
                    c.drawText(fit(inv.businessAddress.trim(), contact, 320), left, cy, contact);
                }
                Paint num = paint(t, MUTED, 11.5f, false);
                drawRight(c, inv.number, right, 96, num);
                c.drawRect(left, 130, right, 131.5f, fill(t.accent));
                break;
            }
            case Templates.H_BAND: {
                c.drawRect(0, 0, PAGE_W, 118, fill(t.accent));
                c.drawRect(0, 112, PAGE_W, 118, fill(t.accentDark));
                float logoW = drawLogo(c, logo, MARGIN, 22, 104, 56, 0, true);
                float textX = logoW > 0 ? MARGIN + logoW + 24 : MARGIN;
                float textW = 330 - (textX - MARGIN);
                Paint name = fitPaint(t, Color.WHITE, 23, true, bizName(inv), textW, 11);
                c.drawText(fit(bizName(inv), name, textW), textX, 54, name);
                Paint contact = paint(t, Color.parseColor("#E5E7EB"), 10.5f, false);
                float cy = 74;
                if (!empty(inv.businessEmail)) { c.drawText(fit(inv.businessEmail.trim(), contact, textW), textX, cy, contact); cy += 15; }
                if (!empty(inv.businessPhone)) { c.drawText(fit(inv.businessPhone.trim(), contact, textW), textX, cy, contact); cy += 15; }
                if (!empty(inv.businessAddress) && cy <= 108) {
                    c.drawText(fit(inv.businessAddress.trim(), contact, textW), textX, cy, contact);
                }
                Paint title = paint(t, Color.WHITE, 29, true);
                drawRight(c, "INVOICE", right, 58, title);
                Paint num = paint(t, Color.parseColor("#E5E7EB"), 12, false);
                drawRight(c, inv.number, right, 82, num);
                break;
            }
        }
    }

    // ---------- Parties ----------

    private static float partiesTop(Templates.Template t) {
        switch (t.header) {
            case Templates.H_WAVE: return 158;
            case Templates.H_TEAL: return 130;
            case Templates.H_GREEN:
            case Templates.H_DETAILED: return 138;
            case Templates.H_FREELANCE: return 84;
            case Templates.H_HUGE: return 152;
            case Templates.H_PURPLE: return 132;
            case Templates.H_VINTAGE: return 170;
            case Templates.H_ELEGANT: return 152;
            case Templates.H_STRIPE: return 170;
            case Templates.H_BAND: return 142;
            default: return 154; // minimal
        }
    }

    private static void drawParties(Canvas c, Invoice inv, Templates.Template t, float left, float right) {
        float y = partiesTop(t);
        switch (t.parties) {
            case Templates.P_BILL_FROM: {
                partyColumn(c, inv, t, "Bill To:", true, left, y, 248);
                partyColumn(c, inv, t, "From:", false, right - 228, y, 228);
                Paint date = paint(t, BODY, 11.5f, false);
                c.drawText("Date: " + Dates.prettyDate(inv.issueDate), left, y + 118, date);
                drawRight(c, "Due: " + Dates.prettyDate(inv.dueDate), right, y + 118, date);
                statusPill(c, inv, t, left, y + 126);
                break;
            }
            case Templates.P_META_BILL: {
                Paint label = paint(t, MUTED, 10.5f, true);
                Paint value = paint(t, INK, 12, true);
                float my = y + 6;
                my = metaStack(c, "Invoice No.", inv.number, left, my, label, value);
                my = metaStack(c, "Date of Issue", Dates.prettyDate(inv.issueDate), left, my, label, value);
                my = metaStack(c, "Due Date", Dates.prettyDate(inv.dueDate), left, my, label, value);
                statusPill(c, inv, t, left, my + 2);
                partyColumn(c, inv, t, "Bill To", true, right - 228, y, 228);
                break;
            }
            case Templates.P_BOXES: {
                float boxH = t.firstTableTop - y - 16;
                float boxW = (right - left - 16) / 2f;
                Paint box = fill(t.soft);
                c.drawRoundRect(new RectF(left, y, left + boxW, y + boxH), 10, 10, box);
                c.drawRoundRect(new RectF(right - boxW, y, right, y + boxH), 10, 10, box);
                partyColumn(c, inv, t, "BILLED TO", true, left + 16, y + 24, boxW - 32);
                float dx = right - boxW + 16;
                Paint label = paint(t, t.accentDark, 10, true);
                c.drawText("INVOICE DETAILS", dx, y + 24, label);
                Paint ml = paint(t, MUTED, 10.5f, false);
                Paint mv = paint(t, INK, 11.5f, true);
                float my = y + 48;
                my = metaRow(c, "Invoice no.", inv.number, dx, right - 16, my, ml, mv);
                my = metaRow(c, "Issued", Dates.prettyDate(inv.issueDate), dx, right - 16, my, ml, mv);
                my = metaRow(c, "Due", Dates.prettyDate(inv.dueDate), dx, right - 16, my, ml, mv);
                statusPill(c, inv, t, dx, my + 2);
                break;
            }
            case Templates.P_CLIENT_INFO: {
                infoColumn(c, inv, t, left, y, 238, true);
                infoColumn(c, inv, t, right - 228, y, 228, false);
                break;
            }
            case Templates.P_STANDARD:
            default: {
                partyColumn(c, inv, t, "BILLED TO", true, left, y, 252);
                Paint ml = paint(t, FAINT, 10.5f, false);
                Paint mv = paint(t, INK, 11.5f, true);
                float my = y + 4;
                my = metaRow(c, "Invoice no.", inv.number, right - 196, right, my, ml, mv);
                my = metaRow(c, "Issued", Dates.prettyDate(inv.issueDate), right - 196, right, my, ml, mv);
                my = metaRow(c, "Due", Dates.prettyDate(inv.dueDate), right - 196, right, my, ml, mv);
                statusPillRight(c, inv, t, right, my + 2);
                break;
            }
        }
    }

    /** Name + contact lines for the client (isClient) or the business. */
    private static void partyColumn(Canvas c, Invoice inv, Templates.Template t, String heading,
                                    boolean isClient, float x, float y, float width) {
        Paint label = paint(t, t.accent, 10.5f, true);
        c.drawText(heading, x, y, label);
        String name = isClient
                ? (empty(inv.clientName) ? "Client" : inv.clientName.trim())
                : bizName(inv);
        Paint strong = fitPaint(t, INK, 14.5f, true, name, width, 9.5f);
        c.drawText(fit(name, strong, width), x, y + 21, strong);
        Paint body = paint(t, BODY, 11, false);
        float cy = y + 39;
        String email = isClient ? inv.clientEmail : inv.businessEmail;
        String phone = isClient ? inv.clientPhone : inv.businessPhone;
        String address = isClient ? inv.clientAddress : inv.businessAddress;
        if (!empty(email)) { c.drawText(fit(email.trim(), body, width), x, cy, body); cy += 16; }
        if (!empty(phone)) { c.drawText(fit(phone.trim(), body, width), x, cy, body); cy += 16; }
        if (!empty(address)) {
            for (String line : wrapCapped(address.trim(), body, width, 3)) {
                c.drawText(line, x, cy, body);
                cy += 16;
            }
        }
    }

    private static void infoColumn(Canvas c, Invoice inv, Templates.Template t,
                                   float x, float y, float width, boolean clientSide) {
        Paint heading = paint(t, t.accentDark, 12, true);
        c.drawText(clientSide ? "Client Information" : "Invoice Information", x, y, heading);
        c.drawRect(x, y + 8, x + width, y + 9.5f, fill(t.accent));
        Paint label = paint(t, MUTED, 10.5f, true);
        Paint value = paint(t, INK, 12, false);
        Paint valueBold = paint(t, INK, 11.5f, true);
        float cy = y + 28;
        if (clientSide) {
            cy = infoRow(c, "Name", empty(inv.clientName) ? "Client" : inv.clientName.trim(),
                    x, width, cy, label, valueBold, 2);
            if (!empty(inv.clientEmail)) cy = infoRow(c, "Email", inv.clientEmail.trim(), x, width, cy, label, value, 1);
            if (!empty(inv.clientPhone)) cy = infoRow(c, "Phone", inv.clientPhone.trim(), x, width, cy, label, value, 1);
            if (!empty(inv.clientAddress)) cy = infoRow(c, "Address", inv.clientAddress.trim(), x, width, cy, label, value, 3);
        } else {
            cy = infoRow(c, "From", bizName(inv), x, width, cy, label, valueBold, 2);
            cy = infoRow(c, "Invoice Number", inv.number, x, width, cy, label, value, 1);
            cy = infoRow(c, "Invoice Date", Dates.prettyDate(inv.issueDate), x, width, cy, label, value, 1);
            cy = infoRow(c, "Due Date", Dates.prettyDate(inv.dueDate), x, width, cy, label, value, 1);
            statusPill(c, inv, t, x, cy + 2);
        }
    }

    private static float infoRow(Canvas c, String label, String value, float x, float width,
                                 float y, Paint labelPaint, Paint valuePaint, int maxLines) {
        c.drawText(label, x, y, labelPaint);
        float cy = y + 15;
        for (String line : wrapCapped(value, valuePaint, width, maxLines)) {
            c.drawText(line, x, cy, valuePaint);
            cy += 15;
        }
        return cy + 4;
    }

    private static float metaStack(Canvas c, String label, String value, float x, float y,
                                   Paint labelPaint, Paint valuePaint) {
        c.drawText(label, x, y, labelPaint);
        c.drawText(fit(value == null ? "" : value, valuePaint, 220), x, y + 17, valuePaint);
        return y + 38;
    }

    private static float metaRow(Canvas c, String label, String value, float labelX, float right,
                                 float y, Paint labelPaint, Paint valuePaint) {
        c.drawText(label, labelX, y, labelPaint);
        String v = value == null ? "" : value;
        drawRight(c, fit(v, valuePaint, right - labelX - 86), right, y, valuePaint);
        return y + 19;
    }

    private static int statusColor(Invoice inv, Templates.Template t) {
        String status = inv.displayStatus(Dates.todayYmd()).toUpperCase();
        if ("PAID".equals(status)) return Color.parseColor("#047857");
        if ("OVERDUE".equals(status)) return Color.parseColor("#B91C1C");
        return t.accent;
    }

    private static void statusPill(Canvas c, Invoice inv, Templates.Template t, float x, float y) {
        String status = inv.displayStatus(Dates.todayYmd()).toUpperCase();
        Paint p = paint(t, statusColor(inv, t), 10.5f, true);
        float w = p.measureText(status) + 22;
        c.drawRoundRect(new RectF(x, y, x + w, y + 22), 11, 11, fill(t.soft));
        c.drawText(status, x + 11, y + 15, p);
    }

    private static void statusPillRight(Canvas c, Invoice inv, Templates.Template t, float right, float y) {
        String status = inv.displayStatus(Dates.todayYmd()).toUpperCase();
        Paint p = paint(t, statusColor(inv, t), 10.5f, true);
        float w = p.measureText(status) + 22;
        c.drawRoundRect(new RectF(right - w, y, right, y + 22), 11, 11, fill(t.soft));
        drawRight(c, status, right - 11, y + 15, p);
    }

    // ---------- Table ----------

    private static float drawTable(Canvas c, Invoice inv, Templates.Template t,
                                   float left, float right, float y, int startItem, int endItem) {
        float qtyRight = right - 190;
        float priceRight = right - 105;
        if (t.table == Templates.T_DETAILED) {
            qtyRight = right - 180;
            priceRight = right - 95;
        }
        boolean ruled = t.table == Templates.T_RULED;
        boolean softHeader = ruled && (t.header == Templates.H_MINIMAL
                || t.header == Templates.H_HUGE || t.header == Templates.H_VINTAGE);
        int headBg = t.table == Templates.T_SERVICE ? Color.parseColor("#1FB6E0")
                : softHeader ? t.soft : t.accent;
        int headFg = softHeader ? INK : Color.WHITE;

        if (ruled && !softHeader) {
            c.drawRect(left, y, right, y + 1.5f, fill(t.accent));
            c.drawRect(left, y + TABLE_HEAD_H - 1.5f, right, y + TABLE_HEAD_H, fill(t.accent));
        } else {
            Paint bg = fill(headBg);
            c.drawRoundRect(new RectF(left, y, right, y + TABLE_HEAD_H), 6, 6, bg);
            c.drawRect(left, y + 16, right, y + TABLE_HEAD_H, bg);
        }
        Paint head = paint(t, headFg, 10.5f, true);
        float hy = y + 20;
        if (t.table == Templates.T_DETAILED) {
            c.drawText("#", left + 12, hy, head);
            c.drawText("DESCRIPTION", left + 48, hy, head);
            drawRight(c, "QTY", qtyRight, hy, head);
            drawRight(c, "RATE", priceRight, hy, head);
            drawRight(c, "AMOUNT", right - 12, hy, head);
        } else if (t.table == Templates.T_SERVICE) {
            c.drawText("Description", left + 12, hy, head);
            drawRight(c, "Amount", right - 12, hy, head);
        } else {
            c.drawText("DESCRIPTION", left + 12, hy, head);
            drawRight(c, "QTY", qtyRight, hy, head);
            drawRight(c, "UNIT PRICE", priceRight, hy, head);
            drawRight(c, "AMOUNT", right - 12, hy, head);
        }
        y += TABLE_HEAD_H;

        Paint desc = paint(t, INK, 11.5f, t.table == Templates.T_SERVICE);
        Paint detail = paint(t, MUTED, 10.5f, false);
        Paint num = paint(t, BODY, 11.5f, false);
        Paint numBold = paint(t, INK, 11.5f, true);

        for (int i = startItem; i < endItem; i++) {
            Invoice.Item item = inv.items.get(i);
            float rh = rowHeight(inv, t, item);
            if (!ruled && i % 2 == 1) {
                c.drawRect(left, y, right, y + rh,
                        fill(t.pageBg == Color.WHITE ? ZEBRA : t.soft));
            }
            String name = empty(item.name) ? "Item" : item.name.trim();
            List<String> nameLines = wrapCapped(name, desc, descWidth(t), 2);
            float descX = t.table == Templates.T_DETAILED ? left + 48 : left + 12;
            if (t.table == Templates.T_DETAILED) {
                c.drawText(String.valueOf(i + 1), left + 12, y + 19, num);
            }
            float ly = y + (t.table == Templates.T_SERVICE ? 18 : 19);
            for (String line : nameLines) {
                c.drawText(line, descX, ly, desc);
                ly += 15;
            }
            if (t.table == Templates.T_SERVICE) {
                String det = Money.formatQty(Money.parse(item.qty)) + " x "
                        + Money.format(Money.parse(item.price), inv.currency);
                c.drawText(det, descX, ly + 1, detail);
                drawRight(c, Money.format(item.total(), inv.currency), right - 12, y + 18, numBold);
            } else {
                float baseline = y + 19;
                drawRight(c, Money.formatQty(Money.parse(item.qty)), qtyRight, baseline, num);
                drawRight(c, Money.format(Money.parse(item.price), inv.currency), priceRight, baseline, num);
                drawRight(c, Money.format(item.total(), inv.currency), right - 12, baseline, numBold);
            }
            y += rh;
            c.drawRect(left, y - 0.5f, right, y + 0.5f, fill(LINE));
        }
        return y;
    }

    // ---------- Totals, payment, notes ----------

    private static void drawTotalsAndNotes(Canvas c, Invoice inv, Templates.Template t,
                                           float left, float right, float y, String payment) {
        Money.Totals totals = inv.totals();
        float boxW = 235;
        float boxLeft = right - boxW;

        // Left column: payment details, then notes.
        float ly = y;
        ly = drawTextBlock(c, inv, t, "PAYMENT INFORMATION", payment, left, ly, boxLeft - left - 24);
        ly = drawTextBlock(c, inv, t, "NOTES / PAYMENT TERMS", inv.notes, left, ly, boxLeft - left - 24);

        // Right column: totals.
        Paint label = paint(t, MUTED, 11.5f, false);
        Paint value = paint(t, INK, 11.5f, false);
        boolean greenBox = t.totals == Templates.TOT_GREEN;
        float ry = y + 14;
        if (greenBox) {
            float boxH = totalsHeight(inv, t, payment) - 28;
            c.drawRoundRect(new RectF(boxLeft, y, right, y + boxH), 10, 10, fill(t.soft));
        }
        ry = totalRow(c, "Subtotal", Money.format(totals.subtotal, inv.currency),
                boxLeft, right, ry, label, value);
        if (totals.discountAmount.signum() > 0) {
            String dLabel = inv.discountIsPercent
                    ? "Discount (" + trimNum(inv.discountValue) + "%)" : "Discount";
            ry = totalRow(c, dLabel, "-" + Money.format(totals.discountAmount, inv.currency),
                    boxLeft, right, ry, label, value);
        }
        if (totals.taxAmount.signum() > 0 || Money.parse(inv.taxPercent).signum() > 0) {
            ry = totalRow(c, "Tax (" + trimNum(inv.taxPercent) + "%)",
                    Money.format(totals.taxAmount, inv.currency), boxLeft, right, ry, label, value);
        }

        String totalLabel = t.header == Templates.H_MINIMAL ? "Balance Due" : "TOTAL DUE";
        String totalValue = Money.format(totals.grandTotal, inv.currency);
        switch (t.totals) {
            case Templates.TOT_BIG_BOX: {
                c.drawRoundRect(new RectF(boxLeft, ry + 4, right, ry + 62), 8, 8, fill(t.accent));
                Paint tl = paint(t, Color.parseColor("#EDE9FE"), 10.5f, true);
                c.drawText(totalLabel, boxLeft + 14, ry + 26, tl);
                Paint tv = fitPaint(t, Color.WHITE, 20, true, totalValue, boxW - 28, 13);
                drawRight(c, fit(totalValue, tv, boxW - 28), right - 14, ry + 50, tv);
                break;
            }
            case Templates.TOT_PLAIN: {
                c.drawRect(boxLeft, ry + 2, right, ry + 3.5f, fill(t.accent));
                Paint tl = paint(t, INK, 12.5f, true);
                c.drawText(totalLabel, boxLeft + 2, ry + 26, tl);
                Paint tv = fitPaint(t, INK, 15, true, totalValue, boxW - 110, 11);
                drawRight(c, fit(totalValue, tv, boxW - 110), right - 2, ry + 26, tv);
                break;
            }
            case Templates.TOT_GREEN: {
                c.drawRect(boxLeft + 14, ry + 2, right - 14, ry + 3.5f, fill(t.accent));
                Paint tl = paint(t, t.accentDark, 12, true);
                c.drawText("TOTAL", boxLeft + 14, ry + 28, tl);
                Paint tv = fitPaint(t, t.accentDark, 16, true, totalValue, boxW - 90, 11);
                drawRight(c, fit(totalValue, tv, boxW - 90), right - 14, ry + 28, tv);
                break;
            }
            case Templates.TOT_BAR: {
                c.drawRect(boxLeft, ry + 4, right, ry + 40, fill(t.accent));
                Paint tl = paint(t, Color.WHITE, 12, true);
                c.drawText(totalLabel, boxLeft + 14, ry + 28, tl);
                Paint tv = fitPaint(t, Color.WHITE, 15, true, totalValue, boxW - 110, 11);
                drawRight(c, fit(totalValue, tv, boxW - 110), right - 14, ry + 28, tv);
                break;
            }
            case Templates.TOT_BAND:
            default: {
                c.drawRoundRect(new RectF(boxLeft, ry + 2, right, ry + 42), 8, 8, fill(t.accent));
                Paint tl = paint(t, Color.WHITE, 12, true);
                c.drawText(totalLabel, boxLeft + 14, ry + 28, tl);
                Paint tv = fitPaint(t, Color.WHITE, 15, true, totalValue, boxW - 110, 11);
                drawRight(c, fit(totalValue, tv, boxW - 110), right - 14, ry + 28, tv);
                break;
            }
        }
    }

    /** Label + wrapped lines, capped so it never runs into the footer. Returns next y. */
    private static float drawTextBlock(Canvas c, Invoice inv, Templates.Template t, String heading,
                                       String text, float x, float y, float width) {
        if (empty(text)) return y;
        Paint label = paint(t, t.accent, 10, true);
        Paint body = paint(t, BODY, 11, false);
        List<String> lines = wrapCapped(text.trim(), body, width, 6);
        float maxY = t.contentBottom - 4;
        if (y + 20 > maxY) return y;
        c.drawText(heading, x, y + 12, label);
        float cy = y + 30;
        for (String line : lines) {
            if (cy > maxY) break;
            c.drawText(line, x, cy, body);
            cy += 15;
        }
        return cy + 10;
    }

    private static float totalRow(Canvas c, String label, String value,
                                  float boxLeft, float right, float y, Paint labelPaint, Paint valuePaint) {
        c.drawText(label, boxLeft + 14, y, labelPaint);
        drawRight(c, fit(value, valuePaint, 130), right - 14, y, valuePaint);
        return y + 22;
    }

    private static String trimNum(String s) {
        BigDecimal v = Money.parse(s);
        return Money.formatQty(v);
    }
}
