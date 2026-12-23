package com.ahmed.invoicegenerator;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Local storage only. Invoices and the business profile live in
 * SharedPreferences as JSON on this phone. No cloud, no account.
 */
public class InvoiceStore {

    private static final String PREFS = "invoice_generator";
    private static final String KEY_INVOICES = "invoices_json";
    private final SharedPreferences prefs;

    public InvoiceStore(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------- Invoices ----------

    public List<Invoice> loadAll() {
        List<Invoice> out = new ArrayList<>();
        String json = prefs.getString(KEY_INVOICES, "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                out.add(Invoice.fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
            // Corrupt data should never crash the app; start clean.
        }
        Collections.sort(out, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return out;
    }

    private void saveAll(List<Invoice> invoices) {
        JSONArray arr = new JSONArray();
        try {
            for (Invoice inv : invoices) arr.put(inv.toJson());
        } catch (JSONException ignored) {
        }
        prefs.edit().putString(KEY_INVOICES, arr.toString()).apply();
    }

    /** Insert or update by id. */
    public void upsert(Invoice invoice) {
        invoice.updatedAt = System.currentTimeMillis();
        List<Invoice> all = loadAll();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(invoice.id)) {
                all.set(i, invoice);
                replaced = true;
                break;
            }
        }
        if (!replaced) all.add(0, invoice);
        saveAll(all);
    }

    public void delete(String id) {
        List<Invoice> all = loadAll();
        List<Invoice> keep = new ArrayList<>();
        for (Invoice inv : all) {
            if (!inv.id.equals(id)) keep.add(inv);
        }
        saveAll(keep);
    }

    /** Next auto number, e.g. INV-2026-0007, based on existing invoices. */
    public String nextInvoiceNumber() {
        String year = new SimpleDateFormat("yyyy", Locale.US).format(new Date());
        int max = 0;
        for (Invoice inv : loadAll()) {
            String n = inv.number == null ? "" : inv.number.trim();
            int dash = n.lastIndexOf('-');
            if (dash >= 0 && dash < n.length() - 1) {
                try {
                    int v = Integer.parseInt(n.substring(dash + 1));
                    if (v > max) max = v;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return String.format(Locale.US, "INV-%s-%04d", year, max + 1);
    }

    // ---------- Business profile ----------

    public String profile(String key) {
        return prefs.getString("profile_" + key, "");
    }

    public void saveProfile(String name, String email, String phone, String address) {
        saveProfile(name, email, phone, address, profile("payment"));
    }

    public void saveProfile(String name, String email, String phone, String address,
                            String paymentDetails) {
        prefs.edit()
                .putString("profile_name", name)
                .putString("profile_email", email)
                .putString("profile_phone", phone)
                .putString("profile_address", address)
                .putString("profile_payment", paymentDetails == null ? "" : paymentDetails)
                .apply();
    }

    // ---------- Date helpers ----------

    public static String todayYmd() { return Dates.todayYmd(); }

    public static String plusDaysYmd(int days) { return Dates.plusDaysYmd(days); }

    public static String prettyDate(String ymd) { return Dates.prettyDate(ymd); }
}
