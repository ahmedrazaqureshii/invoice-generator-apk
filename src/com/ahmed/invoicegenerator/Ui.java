package com.ahmed.invoicegenerator;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small programmatic-UI helpers: cards, buttons, fields. Light theme, one accent. */
public final class Ui {

    public static final int ACCENT = Color.parseColor("#1D4ED8");
    public static final int ACCENT_DARK = Color.parseColor("#1E3A8A");
    public static final int BG = Color.parseColor("#F4F7FC");
    public static final int CARD = Color.WHITE;
    public static final int TEXT = Color.parseColor("#111827");
    public static final int MUTED = Color.parseColor("#6B7280");
    public static final int BORDER = Color.parseColor("#E2E8F0");
    public static final int GREEN = Color.parseColor("#047857");
    public static final int RED = Color.parseColor("#B91C1C");
    public static final int AMBER = Color.parseColor("#B45309");

    private Ui() {}

    public static int dp(Context ctx, float value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable rounded(int fill, int stroke, float radiusDp, Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (stroke != 0) d.setStroke(Math.max(1, dp(ctx, 1)), stroke);
        return d;
    }

    public static LinearLayout column(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static LinearLayout card(Context ctx) {
        LinearLayout c = column(ctx);
        c.setBackground(rounded(CARD, BORDER, 16, ctx));
        int pad = dp(ctx, 16);
        c.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = dp(ctx, 14);
        c.setLayoutParams(lp);
        c.setElevation(dp(ctx, 1));
        return c;
    }

    public static TextView text(Context ctx, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        return t;
    }

    public static TextView sectionTitle(Context ctx, String s) {
        TextView t = text(ctx, s, 13, ACCENT, true);
        t.setAllCaps(true);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = dp(ctx, 10);
        t.setLayoutParams(lp);
        return t;
    }

    public static TextView label(Context ctx, String s) {
        TextView t = text(ctx, s, 12.5f, MUTED, true);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(ctx, 8);
        lp.bottomMargin = dp(ctx, 4);
        t.setLayoutParams(lp);
        return t;
    }

    public static EditText field(Context ctx, String hint, String value, int inputType) {
        EditText e = new EditText(ctx);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(16);
        e.setTextColor(TEXT);
        e.setHintTextColor(Color.parseColor("#9CA3AF"));
        e.setInputType(inputType);
        e.setSingleLine(inputType != InputType.TYPE_CLASS_TEXT
                || (inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0);
        e.setBackground(rounded(Color.parseColor("#F8FAFC"), BORDER, 10, ctx));
        int padH = dp(ctx, 12);
        int padV = dp(ctx, 11);
        e.setPadding(padH, padV, padH, padV);
        e.setMinHeight(dp(ctx, 50));
        e.setLayoutParams(matchWrap());
        return e;
    }

    public static Button primaryButton(Context ctx, String s) {
        Button b = new Button(ctx);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setBackground(rounded(ACCENT, 0, 14, ctx));
        b.setMinHeight(dp(ctx, 54));
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = dp(ctx, 10);
        b.setLayoutParams(lp);
        return b;
    }

    public static Button secondaryButton(Context ctx, String s) {
        Button b = new Button(ctx);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(ACCENT);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setBackground(rounded(Color.WHITE, ACCENT, 14, ctx));
        b.setMinHeight(dp(ctx, 50));
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = dp(ctx, 10);
        b.setLayoutParams(lp);
        return b;
    }

    public static Button smallButton(Context ctx, String s, int textColor) {
        Button b = new Button(ctx);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(13.5f);
        b.setTextColor(textColor);
        b.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        b.setBackground(rounded(Color.parseColor("#EFF6FF"), 0, 10, ctx));
        b.setMinHeight(dp(ctx, 42));
        b.setPadding(dp(ctx, 10), 0, dp(ctx, 10), 0);
        b.setStateListAnimator(null);
        return b;
    }

    public static TextView chip(Context ctx, String s, int bg, int fg) {
        TextView t = text(ctx, s, 12, fg, true);
        t.setBackground(rounded(bg, 0, 20, ctx));
        t.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static View spacer(Context ctx, int heightDp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(ctx, heightDp)));
        return v;
    }

    public static int statusColor(String displayStatus) {
        if ("Paid".equals(displayStatus)) return GREEN;
        if ("Overdue".equals(displayStatus)) return RED;
        if ("Sent".equals(displayStatus)) return ACCENT;
        if ("Unpaid".equals(displayStatus)) return AMBER;
        return MUTED;
    }

    public static int statusBg(String displayStatus) {
        if ("Paid".equals(displayStatus)) return Color.parseColor("#D1FAE5");
        if ("Overdue".equals(displayStatus)) return Color.parseColor("#FEE2E2");
        if ("Sent".equals(displayStatus)) return Color.parseColor("#DBEAFE");
        if ("Unpaid".equals(displayStatus)) return Color.parseColor("#FEF3C7");
        return Color.parseColor("#F3F4F6");
    }
}
