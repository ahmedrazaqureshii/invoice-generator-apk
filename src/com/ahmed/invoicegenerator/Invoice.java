package com.ahmed.invoicegenerator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One invoice. Serialised to JSON for local storage (SharedPreferences). */
public class Invoice {

    public static final String[] STATUSES = {"Draft", "Sent", "Unpaid", "Paid"};

    public String id = UUID.randomUUID().toString();
    public String number = "";
    public String status = "Draft";
    public String currency = "PKR";
    public String issueDate = ""; // yyyy-MM-dd
    public String dueDate = "";   // yyyy-MM-dd
    public int template = 0;

    // Business (from)
    public String businessName = "";
    public String businessEmail = "";
    public String businessPhone = "";
    public String businessAddress = "";

    // Client (to)
    public String clientName = "";
    public String clientEmail = "";
    public String clientPhone = "";
    public String clientAddress = "";

    public List<Item> items = new ArrayList<>();
    public String discountValue = "";      // as typed
    public boolean discountIsPercent = true;
    public String taxPercent = "";         // as typed
    public String notes = "";
    public String paymentDetails = ""; // bank / JazzCash / EasyPaisa text, optional

    public long createdAt = System.currentTimeMillis();
    public long updatedAt = System.currentTimeMillis();

    public static class Item {
        public String name = "";
        public String qty = "1";
        public String price = "";

        public Item() {}

        public Item(String name, String qty, String price) {
            this.name = name;
            this.qty = qty;
            this.price = price;
        }

        public BigDecimal total() {
            return Money.lineTotal(Money.parse(qty), Money.parse(price));
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("name", name);
            o.put("qty", qty);
            o.put("price", price);
            return o;
        }

        static Item fromJson(JSONObject o) {
            Item it = new Item();
            it.name = o.optString("name", "");
            it.qty = o.optString("qty", "1");
            it.price = o.optString("price", "");
            return it;
        }
    }

    public Money.Totals totals() {
        List<BigDecimal> lines = new ArrayList<>();
        for (Item it : items) lines.add(it.total());
        return Money.calculate(lines, Money.parse(discountValue), discountIsPercent, Money.parse(taxPercent));
    }

    /** True when unpaid/sent and the due date has passed. */
    public boolean isOverdue(String todayYmd) {
        if ("Paid".equals(status) || "Draft".equals(status)) return false;
        return dueDate != null && !dueDate.isEmpty() && dueDate.compareTo(todayYmd) < 0;
    }

    public String displayStatus(String todayYmd) {
        return isOverdue(todayYmd) ? "Overdue" : status;
    }

    public Invoice copy() {
        try {
            return fromJson(toJson());
        } catch (JSONException e) {
            return new Invoice();
        }
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("number", number);
        o.put("status", status);
        o.put("currency", currency);
        o.put("issueDate", issueDate);
        o.put("dueDate", dueDate);
        o.put("template", template);
        o.put("businessName", businessName);
        o.put("businessEmail", businessEmail);
        o.put("businessPhone", businessPhone);
        o.put("businessAddress", businessAddress);
        o.put("clientName", clientName);
        o.put("clientEmail", clientEmail);
        o.put("clientPhone", clientPhone);
        o.put("clientAddress", clientAddress);
        JSONArray arr = new JSONArray();
        for (Item it : items) arr.put(it.toJson());
        o.put("items", arr);
        o.put("discountValue", discountValue);
        o.put("discountIsPercent", discountIsPercent);
        o.put("taxPercent", taxPercent);
        o.put("notes", notes);
        o.put("paymentDetails", paymentDetails);
        o.put("createdAt", createdAt);
        o.put("updatedAt", updatedAt);
        return o;
    }

    public static Invoice fromJson(JSONObject o) {
        Invoice inv = new Invoice();
        inv.id = o.optString("id", inv.id);
        inv.number = o.optString("number", "");
        inv.status = o.optString("status", "Draft");
        inv.currency = o.optString("currency", "PKR");
        inv.issueDate = o.optString("issueDate", "");
        inv.dueDate = o.optString("dueDate", "");
        inv.template = o.optInt("template", 0);
        inv.businessName = o.optString("businessName", "");
        inv.businessEmail = o.optString("businessEmail", "");
        inv.businessPhone = o.optString("businessPhone", "");
        inv.businessAddress = o.optString("businessAddress", "");
        inv.clientName = o.optString("clientName", "");
        inv.clientEmail = o.optString("clientEmail", "");
        inv.clientPhone = o.optString("clientPhone", "");
        inv.clientAddress = o.optString("clientAddress", "");
        JSONArray arr = o.optJSONArray("items");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject io = arr.optJSONObject(i);
                if (io != null) inv.items.add(Item.fromJson(io));
            }
        }
        inv.discountValue = o.optString("discountValue", "");
        inv.discountIsPercent = o.optBoolean("discountIsPercent", true);
        inv.taxPercent = o.optString("taxPercent", "");
        inv.notes = o.optString("notes", "");
        inv.paymentDetails = o.optString("paymentDetails", "");
        inv.createdAt = o.optLong("createdAt", inv.createdAt);
        inv.updatedAt = o.optLong("updatedAt", inv.updatedAt);
        return inv;
    }
}
