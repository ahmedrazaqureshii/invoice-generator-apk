package com.ahmed.invoicegenerator;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Invoice Generator: create, save, preview and share professional invoices.
 * Fully offline, no login, no permissions. Single activity, programmatic UI.
 * Screens: Home (summary + saved invoices), Editor, Preview, Business profile.
 */
public class MainActivity extends Activity {

    private InvoiceStore store;
    private LogoStore logoStore;
    private String logoReturnScreen = "profile";
    private EditText pName, pEmail, pPhone, pAddress, pPayment;
    private String[] profileDraft;
    private String screen = "home";

    // Preview state
    private Invoice previewInvoice;
    private int previewPage = 0;
    private boolean previewSaved = true;
    private boolean previewReturnsToEditor = false;

    // Editor state
    private Invoice editing;
    private final List<ItemRow> itemRows = new ArrayList<>();
    private EditText fBusinessName, fBusinessEmail, fBusinessPhone, fBusinessAddress;
    private EditText fClientName, fClientEmail, fClientPhone, fClientAddress;
    private EditText fNumber, fIssueDate, fDueDate, fDiscount, fTax, fNotes, fPayment;
    private Spinner spCurrency, spStatus, spTemplate, spDiscountType;
    private LinearLayout itemsContainer;
    private TextView totalsView;

    private static class ItemRow {
        LinearLayout root;
        EditText name, qty, price;
        TextView lineTotal;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new InvoiceStore(this);
        logoStore = new LogoStore(this);
        showHome();
    }

    @Override
    public void onBackPressed() {
        if ("preview".equals(screen) && previewReturnsToEditor) {
            showEditor(previewInvoice);
        } else if (!"home".equals(screen)) {
            showHome();
        } else {
            super.onBackPressed();
        }
    }

    // ================= Screen scaffold =================

    /** Returns the scrolling content column; header is fixed at the top. */
    private LinearLayout scaffold(String title, String subtitle, boolean showBack) {
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout header = Ui.row(this);
        header.setBackgroundColor(Ui.ACCENT);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18));
        if (showBack) {
            Button back = Ui.smallButton(this, "\u2190", Color.WHITE);
            back.setBackground(Ui.rounded(Color.parseColor("#2563EB"), 0, 10, this));
            back.setTextSize(18);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46));
            blp.rightMargin = Ui.dp(this, 12);
            back.setLayoutParams(blp);
            back.setOnClickListener(v -> onBackPressed());
            header.addView(back);
        }
        LinearLayout titles = Ui.column(this);
        titles.addView(Ui.text(this, title, 22, Color.WHITE, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            titles.addView(Ui.text(this, subtitle, 13.5f, Color.parseColor("#BFDBFE"), false));
        }
        header.addView(titles, Ui.weight(1));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = Ui.column(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        return content;
    }

    // ================= Home =================

    private void showHome() {
        screen = "home";
        List<Invoice> invoices = store.loadAll();
        LinearLayout content = scaffold("Invoice Generator", "Create and share invoices. Works offline.", false);

        content.addView(summaryCard(invoices));

        Button newBtn = Ui.primaryButton(this, "+  New Invoice");
        newBtn.setOnClickListener(v -> showEditor(newInvoice()));
        content.addView(newBtn);

        Button profileBtn = Ui.secondaryButton(this, logoStore.hasLogo() ? "My Business Profile + Logo" : "My Business Profile + Upload Logo");
        profileBtn.setOnClickListener(v -> showProfile());
        content.addView(profileBtn);

        content.addView(Ui.spacer(this, 6));
        TextView heading = Ui.text(this, "Saved invoices (" + invoices.size() + ")", 17, Ui.TEXT, true);
        LinearLayout.LayoutParams hlp = Ui.matchWrap();
        hlp.bottomMargin = Ui.dp(this, 10);
        heading.setLayoutParams(hlp);
        content.addView(heading);

        if (invoices.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.addView(Ui.text(this, "No invoices yet", 17, Ui.TEXT, true));
            TextView hint = Ui.text(this,
                    "Tap New Invoice, add your client and items,\nthen share the PDF on WhatsApp or email.",
                    14, Ui.MUTED, false);
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = Ui.matchWrap();
            lp.topMargin = Ui.dp(this, 6);
            hint.setLayoutParams(lp);
            empty.addView(hint);
            content.addView(empty);
            return;
        }

        EditText search = Ui.field(this, "Search client or invoice number", "",
                InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams slp = Ui.matchWrap();
        slp.bottomMargin = Ui.dp(this, 12);
        search.setLayoutParams(slp);
        content.addView(search);

        LinearLayout list = Ui.column(this);
        content.addView(list);
        renderInvoiceList(list, invoices, "");

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                renderInvoiceList(list, invoices, s.toString());
            }
            public void afterTextChanged(Editable s) {}
        });
    }

    private LinearLayout summaryCard(List<Invoice> invoices) {
        // Totals per currency: [invoiced, paid, unpaid]. Drafts are not counted.
        Map<String, BigDecimal[]> byCurrency = new HashMap<>();
        for (Invoice inv : invoices) {
            if ("Draft".equals(inv.status)) continue;
            BigDecimal[] sums = byCurrency.get(inv.currency);
            if (sums == null) {
                sums = new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
                byCurrency.put(inv.currency, sums);
            }
            BigDecimal total = inv.totals().grandTotal;
            sums[0] = sums[0].add(total);
            if ("Paid".equals(inv.status)) sums[1] = sums[1].add(total);
            else sums[2] = sums[2].add(total);
        }
        String mainCurrency = "PKR";
        BigDecimal best = null;
        for (Map.Entry<String, BigDecimal[]> e : byCurrency.entrySet()) {
            if (best == null || e.getValue()[0].compareTo(best) > 0) {
                best = e.getValue()[0];
                mainCurrency = e.getKey();
            }
        }
        BigDecimal[] sums = byCurrency.get(mainCurrency);
        if (sums == null) sums = new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        boolean mixed = byCurrency.size() > 1;

        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        row.addView(summaryCell("Total invoiced", Money.format(sums[0], mainCurrency), Ui.TEXT), Ui.weight(1));
        row.addView(summaryCell("Paid", Money.format(sums[1], mainCurrency), Ui.GREEN), Ui.weight(1));
        row.addView(summaryCell("Unpaid", Money.format(sums[2], mainCurrency), Ui.AMBER), Ui.weight(1));
        card.addView(row);
        if (mixed) {
            TextView note = Ui.text(this, "Showing " + mainCurrency + ". Other currencies are in the list below.",
                    12, Ui.MUTED, false);
            LinearLayout.LayoutParams lp = Ui.matchWrap();
            lp.topMargin = Ui.dp(this, 8);
            note.setLayoutParams(lp);
            card.addView(note);
        }
        return card;
    }

    private LinearLayout summaryCell(String label, String amount, int amountColor) {
        LinearLayout cell = Ui.column(this);
        cell.addView(Ui.text(this, label, 12, Ui.MUTED, true));
        TextView amt = Ui.text(this, amount, 16.5f, amountColor, true);
        amt.setSingleLine(true);
        cell.addView(amt);
        return cell;
    }

    private void renderInvoiceList(LinearLayout list, List<Invoice> invoices, String query) {
        list.removeAllViews();
        String q = query == null ? "" : query.trim().toLowerCase();
        String today = InvoiceStore.todayYmd();
        int shown = 0;
        for (Invoice inv : invoices) {
            if (!q.isEmpty()
                    && !inv.clientName.toLowerCase().contains(q)
                    && !inv.number.toLowerCase().contains(q)) {
                continue;
            }
            shown++;
            list.addView(invoiceCard(inv, today));
        }
        if (shown == 0) {
            list.addView(Ui.text(this, "No invoices match your search.", 14, Ui.MUTED, false));
        }
    }

    private LinearLayout invoiceCard(Invoice inv, String today) {
        LinearLayout card = Ui.card(this);
        String display = inv.displayStatus(today);

        LinearLayout top = Ui.row(this);
        LinearLayout leftCol = Ui.column(this);
        leftCol.addView(Ui.text(this,
                inv.clientName.trim().isEmpty() ? "Client" : inv.clientName.trim(), 16.5f, Ui.TEXT, true));
        leftCol.addView(Ui.text(this,
                inv.number + "  \u00B7  " + InvoiceStore.prettyDate(inv.issueDate), 13, Ui.MUTED, false));
        top.addView(leftCol, Ui.weight(1));
        top.addView(Ui.chip(this, display, Ui.statusBg(display), Ui.statusColor(display)));
        card.addView(top);

        LinearLayout bottom = Ui.row(this);
        LinearLayout.LayoutParams blp = Ui.matchWrap();
        blp.topMargin = Ui.dp(this, 10);
        bottom.setLayoutParams(blp);
        TextView amount = Ui.text(this, Money.format(inv.totals().grandTotal, inv.currency), 17, Ui.ACCENT_DARK, true);
        bottom.addView(amount, Ui.weight(1));

        Button share = Ui.smallButton(this, "Share PDF", Ui.ACCENT);
        share.setOnClickListener(v -> sharePdf(inv));
        bottom.addView(share);

        Button toggle = Ui.smallButton(this, "Paid".equals(inv.status) ? "Mark unpaid" : "Mark paid",
                "Paid".equals(inv.status) ? Ui.AMBER : Ui.GREEN);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 8);
        toggle.setLayoutParams(tlp);
        toggle.setOnClickListener(v -> {
            togglePaid(inv);
            showHome();
        });
        bottom.addView(toggle);
        card.addView(bottom);

        card.setOnClickListener(v -> showPreview(inv, true, false));
        return card;
    }

    private Invoice newInvoice() {
        Invoice inv = new Invoice();
        inv.number = store.nextInvoiceNumber();
        inv.issueDate = InvoiceStore.todayYmd();
        inv.dueDate = InvoiceStore.plusDaysYmd(14);
        inv.businessName = store.profile("name");
        inv.businessEmail = store.profile("email");
        inv.businessPhone = store.profile("phone");
        inv.businessAddress = store.profile("address");
        inv.paymentDetails = store.profile("payment");
        inv.items.add(new Invoice.Item("", "1", ""));
        return inv;
    }

    // ================= Editor =================

    private void showEditor(Invoice inv) {
        screen = "editor";
        editing = inv;
        itemRows.clear();
        boolean isNew = !existsInStore(inv.id);
        LinearLayout content = scaffold(isNew ? "New Invoice" : "Edit Invoice",
                inv.number, true);

        // Business
        LinearLayout biz = Ui.card(this);
        biz.addView(Ui.sectionTitle(this, "Your business"));
        biz.addView(logoRow("editor"));
        fBusinessName = addField(biz, "Business name", "e.g. Ahmed SEO Services", inv.businessName,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        fBusinessEmail = addField(biz, "Email", "you@example.com", inv.businessEmail,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        fBusinessPhone = addField(biz, "Phone", "+92 3xx xxxxxxx", inv.businessPhone,
                InputType.TYPE_CLASS_PHONE);
        fBusinessAddress = addField(biz, "Address", "City, Country", inv.businessAddress,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        content.addView(biz);

        // Client
        LinearLayout client = Ui.card(this);
        client.addView(Ui.sectionTitle(this, "Client"));
        fClientName = addField(client, "Client name *", "Who is this invoice for?", inv.clientName,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        fClientEmail = addField(client, "Client email", "client@example.com", inv.clientEmail,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        fClientPhone = addField(client, "Client phone", "Phone number", inv.clientPhone,
                InputType.TYPE_CLASS_PHONE);
        fClientAddress = addField(client, "Client address", "City, Country", inv.clientAddress,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        content.addView(client);

        // Invoice details
        LinearLayout details = Ui.card(this);
        details.addView(Ui.sectionTitle(this, "Invoice details"));
        fNumber = addField(details, "Invoice number", "INV-2026-0001", inv.number,
                InputType.TYPE_CLASS_TEXT);
        LinearLayout dateRow = Ui.row(this);
        LinearLayout issueCol = Ui.column(this);
        issueCol.addView(Ui.label(this, "Issue date"));
        fIssueDate = dateField(inv.issueDate);
        issueCol.addView(fIssueDate);
        LinearLayout dueCol = Ui.column(this);
        dueCol.addView(Ui.label(this, "Due date"));
        fDueDate = dateField(inv.dueDate);
        dueCol.addView(fDueDate);
        dateRow.addView(issueCol, Ui.weight(1));
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        dateRow.addView(gap);
        dateRow.addView(dueCol, Ui.weight(1));
        details.addView(dateRow);

        LinearLayout pickRow = Ui.row(this);
        LinearLayout curCol = Ui.column(this);
        curCol.addView(Ui.label(this, "Currency"));
        spCurrency = spinner(Money.CURRENCIES, indexOf(Money.CURRENCIES, inv.currency));
        curCol.addView(spCurrency);
        LinearLayout statusCol = Ui.column(this);
        statusCol.addView(Ui.label(this, "Status"));
        spStatus = spinner(Invoice.STATUSES, indexOf(Invoice.STATUSES, inv.status));
        statusCol.addView(spStatus);
        pickRow.addView(curCol, Ui.weight(1));
        View gap2 = new View(this);
        gap2.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        pickRow.addView(gap2);
        pickRow.addView(statusCol, Ui.weight(1));
        details.addView(pickRow);

        details.addView(Ui.label(this, "Template"));
        String[] templateNames = new String[Templates.ALL.length];
        for (int i = 0; i < templateNames.length; i++) templateNames[i] = Templates.ALL[i].name;
        spTemplate = spinner(templateNames, inv.template);
        details.addView(spTemplate);
        content.addView(details);

        // Items
        LinearLayout itemsCard = Ui.card(this);
        itemsCard.addView(Ui.sectionTitle(this, "Items"));
        itemsContainer = Ui.column(this);
        itemsCard.addView(itemsContainer);
        if (inv.items.isEmpty()) inv.items.add(new Invoice.Item("", "1", ""));
        for (Invoice.Item item : inv.items) addItemRow(item);
        Button addItem = Ui.secondaryButton(this, "+  Add item");
        addItem.setOnClickListener(v -> {
            addItemRow(new Invoice.Item("", "1", ""));
            updateTotals();
        });
        itemsCard.addView(addItem);
        content.addView(itemsCard);

        // Discount, tax, totals
        LinearLayout totalsCard = Ui.card(this);
        totalsCard.addView(Ui.sectionTitle(this, "Discount and tax"));
        LinearLayout discRow = Ui.row(this);
        LinearLayout discCol = Ui.column(this);
        discCol.addView(Ui.label(this, "Discount"));
        fDiscount = Ui.field(this, "0", inv.discountValue,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        discCol.addView(fDiscount);
        LinearLayout discTypeCol = Ui.column(this);
        discTypeCol.addView(Ui.label(this, "Type"));
        spDiscountType = spinner(new String[]{"Percent %", "Fixed amount"}, inv.discountIsPercent ? 0 : 1);
        discTypeCol.addView(spDiscountType);
        discRow.addView(discCol, Ui.weight(1));
        View gap3 = new View(this);
        gap3.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        discRow.addView(gap3);
        discRow.addView(discTypeCol, Ui.weight(1));
        totalsCard.addView(discRow);

        fTax = addField(totalsCard, "Tax %", "0", inv.taxPercent,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        totalsView = Ui.text(this, "", 15.5f, Ui.TEXT, false);
        totalsView.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams tlp = Ui.matchWrap();
        tlp.topMargin = Ui.dp(this, 14);
        totalsView.setLayoutParams(tlp);
        totalsCard.addView(totalsView);
        content.addView(totalsCard);

        // Notes
        LinearLayout notesCard = Ui.card(this);
        notesCard.addView(Ui.sectionTitle(this, "Notes / payment terms"));
        fNotes = Ui.field(this, "e.g. Payment within 14 days. Bank: ...", inv.notes,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        fNotes.setMinLines(3);
        fNotes.setGravity(Gravity.TOP);
        notesCard.addView(fNotes);
        notesCard.addView(Ui.label(this, "Payment details (bank, JazzCash, EasyPaisa)"));
        fPayment = Ui.field(this, "e.g. Meezan Bank\nAccount title: ...\nIBAN: PK..",
                effectivePayment(inv),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        fPayment.setMinLines(3);
        fPayment.setGravity(Gravity.TOP);
        notesCard.addView(fPayment);
        content.addView(notesCard);

        Button save = Ui.primaryButton(this, "Save Invoice");
        save.setOnClickListener(v -> saveFromEditor());
        content.addView(save);

        Button preview = Ui.secondaryButton(this, "Preview");
        preview.setOnClickListener(v -> {
            collectFromEditor();
            showPreview(editing, existsInStore(editing.id), true);
        });
        content.addView(preview);

        // Live totals
        TextWatcher watcher = simpleWatcher(this::updateTotals);
        fDiscount.addTextChangedListener(watcher);
        fTax.addTextChangedListener(watcher);
        spCurrency.setOnItemSelectedListener(selectionListener(this::updateTotals));
        spDiscountType.setOnItemSelectedListener(selectionListener(this::updateTotals));
        updateTotals();
    }

    private boolean existsInStore(String id) {
        for (Invoice inv : store.loadAll()) {
            if (inv.id.equals(id)) return true;
        }
        return false;
    }

    private EditText addField(LinearLayout parent, String label, String hint, String value, int type) {
        parent.addView(Ui.label(this, label));
        EditText e = Ui.field(this, hint, value, type);
        parent.addView(e);
        return e;
    }

    private EditText dateField(String ymd) {
        EditText e = Ui.field(this, "Select date", InvoiceStore.prettyDate(ymd), InputType.TYPE_NULL);
        e.setFocusable(false);
        e.setClickable(true);
        e.setTag(ymd == null || ymd.isEmpty() ? InvoiceStore.todayYmd() : ymd);
        e.setOnClickListener(v -> {
            String current = (String) e.getTag();
            String[] parts = current.split("-");
            int year = Integer.parseInt(parts[0]);
            int month = Integer.parseInt(parts[1]) - 1;
            int day = Integer.parseInt(parts[2]);
            new DatePickerDialog(this, (view, y, m, d) -> {
                String picked = String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m + 1, d);
                e.setTag(picked);
                e.setText(InvoiceStore.prettyDate(picked));
            }, year, month, day).show();
        });
        return e;
    }

    private Spinner spinner(String[] options, int selected) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(adapter);
        if (selected >= 0 && selected < options.length) sp.setSelection(selected);
        sp.setBackground(Ui.rounded(Color.parseColor("#F8FAFC"), Ui.BORDER, 10, this));
        sp.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        sp.setMinimumHeight(Ui.dp(this, 50));
        sp.setLayoutParams(Ui.matchWrap());
        return sp;
    }

    private int indexOf(String[] arr, String value) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equals(value)) return i;
        }
        return 0;
    }

    private void addItemRow(Invoice.Item item) {
        ItemRow row = new ItemRow();
        LinearLayout root = Ui.column(this);
        root.setBackground(Ui.rounded(Color.parseColor("#F8FAFC"), Ui.BORDER, 12, this));
        int pad = Ui.dp(this, 12);
        root.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams rlp = Ui.matchWrap();
        rlp.bottomMargin = Ui.dp(this, 10);
        root.setLayoutParams(rlp);

        row.name = Ui.field(this, "Item or service name", item.name,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        root.addView(row.name);

        LinearLayout nums = Ui.row(this);
        LinearLayout.LayoutParams nlp = Ui.matchWrap();
        nlp.topMargin = Ui.dp(this, 8);
        nums.setLayoutParams(nlp);
        LinearLayout qtyCol = Ui.column(this);
        qtyCol.addView(Ui.label(this, "Qty"));
        row.qty = Ui.field(this, "1", item.qty,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        qtyCol.addView(row.qty);
        LinearLayout priceCol = Ui.column(this);
        priceCol.addView(Ui.label(this, "Unit price"));
        row.price = Ui.field(this, "0", item.price,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        priceCol.addView(row.price);
        nums.addView(qtyCol, Ui.weight(1));
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 8), 1));
        nums.addView(gap);
        nums.addView(priceCol, Ui.weight(1.4f));
        root.addView(nums);

        LinearLayout foot = Ui.row(this);
        LinearLayout.LayoutParams flp = Ui.matchWrap();
        flp.topMargin = Ui.dp(this, 8);
        foot.setLayoutParams(flp);
        row.lineTotal = Ui.text(this, "", 15, Ui.ACCENT_DARK, true);
        foot.addView(row.lineTotal, Ui.weight(1));
        Button remove = Ui.smallButton(this, "Remove", Ui.RED);
        remove.setBackground(Ui.rounded(Color.parseColor("#FEF2F2"), 0, 10, this));
        remove.setOnClickListener(v -> {
            if (itemRows.size() <= 1) {
                toast("An invoice needs at least one item.");
                return;
            }
            itemsContainer.removeView(root);
            itemRows.remove(row);
            updateTotals();
        });
        foot.addView(remove);
        root.addView(foot);

        row.root = root;
        itemRows.add(row);
        itemsContainer.addView(root);

        TextWatcher w = simpleWatcher(this::updateTotals);
        row.qty.addTextChangedListener(w);
        row.price.addTextChangedListener(w);
    }

    private TextWatcher simpleWatcher(Runnable action) {
        return new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { action.run(); }
            public void afterTextChanged(Editable s) {}
        };
    }

    private android.widget.AdapterView.OnItemSelectedListener selectionListener(Runnable action) {
        return new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                action.run();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        };
    }

    private void updateTotals() {
        if (totalsView == null || spCurrency == null) return;
        String currency = (String) spCurrency.getSelectedItem();
        List<BigDecimal> lines = new ArrayList<>();
        for (ItemRow row : itemRows) {
            BigDecimal lt = Money.lineTotal(Money.parse(row.qty.getText().toString()),
                    Money.parse(row.price.getText().toString()));
            lines.add(lt);
            row.lineTotal.setText(Money.format(lt, currency));
        }
        boolean percent = spDiscountType.getSelectedItemPosition() == 0;
        Money.Totals t = Money.calculate(lines, Money.parse(fDiscount.getText().toString()),
                percent, Money.parse(fTax.getText().toString()));
        StringBuilder sb = new StringBuilder();
        sb.append("Subtotal:  ").append(Money.format(t.subtotal, currency));
        if (t.discountAmount.signum() > 0) {
            sb.append("\nDiscount:  -").append(Money.format(t.discountAmount, currency));
        }
        if (t.taxAmount.signum() > 0) {
            sb.append("\nTax:  ").append(Money.format(t.taxAmount, currency));
        }
        sb.append("\nTotal due:  ").append(Money.format(t.grandTotal, currency));
        totalsView.setText(sb.toString());
    }

    private void collectFromEditor() {
        editing.businessName = text(fBusinessName);
        editing.businessEmail = text(fBusinessEmail);
        editing.businessPhone = text(fBusinessPhone);
        editing.businessAddress = text(fBusinessAddress);
        editing.clientName = text(fClientName);
        editing.clientEmail = text(fClientEmail);
        editing.clientPhone = text(fClientPhone);
        editing.clientAddress = text(fClientAddress);
        editing.number = text(fNumber);
        editing.issueDate = (String) fIssueDate.getTag();
        editing.dueDate = (String) fDueDate.getTag();
        editing.currency = (String) spCurrency.getSelectedItem();
        editing.status = (String) spStatus.getSelectedItem();
        editing.template = spTemplate.getSelectedItemPosition();
        editing.discountValue = text(fDiscount);
        editing.discountIsPercent = spDiscountType.getSelectedItemPosition() == 0;
        editing.taxPercent = text(fTax);
        editing.notes = text(fNotes);
        editing.paymentDetails = text(fPayment);
        editing.items.clear();
        for (ItemRow row : itemRows) {
            String name = text(row.name);
            String qty = text(row.qty);
            String price = text(row.price);
            if (name.isEmpty() && price.isEmpty()) continue;
            editing.items.add(new Invoice.Item(name, qty.isEmpty() ? "1" : qty, price));
        }
        if (editing.items.isEmpty()) editing.items.add(new Invoice.Item("", "1", ""));
    }

    private String text(EditText e) {
        return e.getText().toString().trim();
    }

    private void saveFromEditor() {
        collectFromEditor();
        if (editing.clientName.isEmpty()) {
            toast("Please add the client name.");
            fClientName.requestFocus();
            return;
        }
        boolean hasPricedItem = false;
        for (Invoice.Item item : editing.items) {
            if (!item.name.trim().isEmpty() && Money.parse(item.price).signum() > 0) {
                hasPricedItem = true;
                break;
            }
        }
        if (!hasPricedItem) {
            toast("Add at least one item with a price.");
            return;
        }
        if (editing.number.isEmpty()) editing.number = store.nextInvoiceNumber();
        store.upsert(editing);
        // Remember the business details for next time.
        store.saveProfile(editing.businessName, editing.businessEmail,
                editing.businessPhone, editing.businessAddress, editing.paymentDetails);
        toast("Invoice saved.");
        showPreview(editing, true, false);
    }

    // ================= Preview =================

    private void showPreview(Invoice inv, boolean saved, boolean returnsToEditor) {
        screen = "preview";
        previewInvoice = inv;
        previewSaved = saved;
        previewReturnsToEditor = returnsToEditor;
        if (previewPage >= InvoicePdf.pageCount(inv, effectivePayment(inv))) previewPage = 0;

        String display = inv.displayStatus(InvoiceStore.todayYmd());
        LinearLayout content = scaffold(inv.number,
                (inv.clientName.trim().isEmpty() ? "Client" : inv.clientName.trim())
                        + "  \u00B7  " + display + "  \u00B7  "
                        + Money.format(inv.totals().grandTotal, inv.currency), true);

        LinearLayout logoCard = Ui.card(this);
        logoCard.addView(logoRow("preview"));
        content.addView(logoCard);

        content.addView(Ui.label(this, "Template"));
        HorizontalScrollView hscroll = new HorizontalScrollView(this);
        hscroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(this);
        for (int i = 0; i < Templates.ALL.length; i++) {
            final int index = i;
            Templates.Template t = Templates.ALL[i];
            Button chip = Ui.smallButton(this, t.name,
                    index == inv.template ? Color.WHITE : t.accentDark);
            chip.setBackground(Ui.rounded(index == inv.template ? t.accent : t.soft, 0, 20, this));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
            clp.rightMargin = Ui.dp(this, 8);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(v -> {
                inv.template = index;
                if (previewSaved) store.upsert(inv);
                showPreview(inv, previewSaved, previewReturnsToEditor);
            });
            chips.addView(chip);
        }
        hscroll.addView(chips);
        LinearLayout.LayoutParams hlp = Ui.matchWrap();
        hlp.bottomMargin = Ui.dp(this, 12);
        hscroll.setLayoutParams(hlp);
        content.addView(hscroll);

        // Page image
        LinearLayout pageCard = Ui.card(this);
        pageCard.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        ImageView image = new ImageView(this);
        Bitmap bmp = InvoicePdf.renderBitmap(inv, previewPage, logoStore.load(), effectivePayment(inv));
        image.setImageBitmap(bmp);
        image.setAdjustViewBounds(true);
        image.setLayoutParams(Ui.matchWrap());
        pageCard.addView(image);
        content.addView(pageCard);

        int pages = InvoicePdf.pageCount(inv, effectivePayment(inv));
        if (pages > 1) {
            LinearLayout pager = Ui.row(this);
            pager.setGravity(Gravity.CENTER);
            Button prev = Ui.smallButton(this, "\u2190 Prev", Ui.ACCENT);
            prev.setEnabled(previewPage > 0);
            prev.setOnClickListener(v -> {
                previewPage--;
                showPreview(inv, previewSaved, previewReturnsToEditor);
            });
            TextView pageLabel = Ui.text(this, "  Page " + (previewPage + 1) + " of " + pages + "  ",
                    14, Ui.MUTED, true);
            Button next = Ui.smallButton(this, "Next \u2192", Ui.ACCENT);
            next.setEnabled(previewPage < pages - 1);
            next.setOnClickListener(v -> {
                previewPage++;
                showPreview(inv, previewSaved, previewReturnsToEditor);
            });
            pager.addView(prev);
            pager.addView(pageLabel);
            pager.addView(next);
            LinearLayout.LayoutParams plp = Ui.matchWrap();
            plp.bottomMargin = Ui.dp(this, 12);
            pager.setLayoutParams(plp);
            content.addView(pager);
        }

        Button share = Ui.primaryButton(this, "Share PDF");
        share.setOnClickListener(v -> sharePdf(inv));
        content.addView(share);

        LinearLayout row1 = Ui.row(this);
        Button savePdf = Ui.secondaryButton(this, "Save to Downloads");
        savePdf.setOnClickListener(v -> savePdfToDownloads(inv));
        Button print = Ui.secondaryButton(this, "Print");
        print.setOnClickListener(v -> printInvoice(inv));
        row1.addView(savePdf, Ui.weight(1));
        View g1 = new View(this);
        g1.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        row1.addView(g1);
        row1.addView(print, Ui.weight(1));
        content.addView(row1);

        LinearLayout row2 = Ui.row(this);
        Button edit = Ui.secondaryButton(this, "Edit");
        edit.setOnClickListener(v -> showEditor(inv));
        Button duplicate = Ui.secondaryButton(this, "Duplicate");
        duplicate.setOnClickListener(v -> duplicateInvoice(inv));
        row2.addView(edit, Ui.weight(1));
        View g2 = new View(this);
        g2.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        row2.addView(g2);
        row2.addView(duplicate, Ui.weight(1));
        content.addView(row2);

        if (previewSaved) {
            Button toggle = Ui.secondaryButton(this,
                    "Paid".equals(inv.status) ? "Mark as Unpaid" : "Mark as Paid");
            toggle.setOnClickListener(v -> {
                togglePaid(inv);
                showPreview(inv, true, previewReturnsToEditor);
            });
            content.addView(toggle);

            Button delete = Ui.secondaryButton(this, "Delete Invoice");
            delete.setTextColor(Ui.RED);
            delete.setBackground(Ui.rounded(Color.WHITE, Ui.RED, 14, this));
            delete.setOnClickListener(v -> confirmDelete(inv));
            content.addView(delete);
        }
    }

    private void togglePaid(Invoice inv) {
        inv.status = "Paid".equals(inv.status) ? "Unpaid" : "Paid";
        store.upsert(inv);
        toast("Paid".equals(inv.status) ? "Marked as paid." : "Marked as unpaid.");
    }

    private void duplicateInvoice(Invoice inv) {
        Invoice copy = inv.copy();
        copy.id = java.util.UUID.randomUUID().toString();
        copy.number = store.nextInvoiceNumber();
        copy.status = "Draft";
        copy.issueDate = InvoiceStore.todayYmd();
        copy.dueDate = InvoiceStore.plusDaysYmd(14);
        copy.createdAt = System.currentTimeMillis();
        store.upsert(copy);
        toast("Duplicated as " + copy.number + ".");
        previewPage = 0;
        showPreview(copy, true, false);
    }

    private void confirmDelete(Invoice inv) {
        new AlertDialog.Builder(this)
                .setTitle("Delete invoice?")
                .setMessage(inv.number + " for " + inv.clientName + " will be deleted from this phone.")
                .setPositiveButton("Delete", (d, w) -> {
                    store.delete(inv.id);
                    toast("Invoice deleted.");
                    showHome();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ================= Business profile =================

    private void showProfile() {
        screen = "profile";
        LinearLayout content = scaffold("My Business", "Saved on this phone. Filled in on every new invoice.", true);
        LinearLayout logoCard = Ui.card(this);
        logoCard.addView(Ui.sectionTitle(this, "Business logo"));
        logoCard.addView(logoRow("profile"));
        content.addView(logoCard);

        String[] draft = profileDraft;
        profileDraft = null;
        LinearLayout card = Ui.card(this);
        pName = addField(card, "Business name", "e.g. Ahmed SEO Services",
                draft != null ? draft[0] : store.profile("name"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        pEmail = addField(card, "Email", "you@example.com",
                draft != null ? draft[1] : store.profile("email"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        pPhone = addField(card, "Phone", "+92 3xx xxxxxxx",
                draft != null ? draft[2] : store.profile("phone"),
                InputType.TYPE_CLASS_PHONE);
        pAddress = addField(card, "Address", "City, Country",
                draft != null ? draft[3] : store.profile("address"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        card.addView(Ui.label(this, "Payment details (bank, JazzCash, EasyPaisa)"));
        pPayment = Ui.field(this, "e.g. Meezan Bank\nAccount title: ...\nIBAN: PK..",
                draft != null ? draft[4] : store.profile("payment"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        pPayment.setMinLines(3);
        pPayment.setGravity(Gravity.TOP);
        card.addView(pPayment);
        content.addView(card);

        Button save = Ui.primaryButton(this, "Save Profile");
        save.setOnClickListener(v -> {
            store.saveProfile(text(pName), text(pEmail), text(pPhone), text(pAddress), text(pPayment));
            toast("Business profile saved.");
            showHome();
        });
        content.addView(save);
    }

    // ================= Logo =================

    /** Payment text to print: the invoice's own, else the saved profile one. */
    private String effectivePayment(Invoice inv) {
        if (inv.paymentDetails != null && !inv.paymentDetails.trim().isEmpty()) {
            return inv.paymentDetails;
        }
        return store.profile("payment");
    }

    /** Thumbnail + Upload/Change/Remove row, reused on profile, editor, preview. */
    private LinearLayout logoRow(String returnScreen) {
        LinearLayout row = Ui.row(this);
        Bitmap logo = logoStore.load();
        ImageView thumb = new ImageView(this);
        thumb.setBackground(Ui.rounded(Color.WHITE, Ui.BORDER, 12, this));
        thumb.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        thumb.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        if (logo != null) thumb.setImageBitmap(logo);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(Ui.dp(this, 92), Ui.dp(this, 64));
        tlp.rightMargin = Ui.dp(this, 12);
        thumb.setLayoutParams(tlp);
        row.addView(thumb);

        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, logo != null ? "Your logo" : "No logo yet", 15, Ui.TEXT, true));
        col.addView(Ui.text(this, logo != null
                ? "Shown on every invoice design."
                : "Add your logo. It will show on every invoice.", 13, Ui.MUTED, false));
        LinearLayout buttons = Ui.row(this);
        LinearLayout.LayoutParams blp = Ui.matchWrap();
        blp.topMargin = Ui.dp(this, 8);
        buttons.setLayoutParams(blp);
        Button upload = Ui.smallButton(this, logo != null ? "Change Logo" : "Upload Logo", Color.WHITE);
        upload.setBackground(Ui.rounded(Ui.ACCENT, 0, 10, this));
        upload.setOnClickListener(v -> pickLogo(returnScreen));
        buttons.addView(upload);
        if (logo != null) {
            Button remove = Ui.smallButton(this, "Remove", Ui.RED);
            remove.setBackground(Ui.rounded(Color.parseColor("#FEF2F2"), 0, 10, this));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.leftMargin = Ui.dp(this, 8);
            remove.setLayoutParams(rlp);
            remove.setOnClickListener(v -> {
                logoStore.remove();
                toast("Logo removed.");
                refreshAfterLogo(returnScreen);
            });
            buttons.addView(remove);
        }
        col.addView(buttons);
        row.addView(col, Ui.weight(1));
        return row;
    }

    private void pickLogo(String returnScreen) {
        logoReturnScreen = returnScreen;
        if ("editor".equals(returnScreen) && editing != null && fBusinessName != null) {
            collectFromEditor();
        } else if ("profile".equals(returnScreen) && pName != null) {
            profileDraft = new String[]{text(pName), text(pEmail), text(pPhone),
                    text(pAddress), text(pPayment)};
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"image/png", "image/jpeg", "image/webp"});
        try {
            startActivityForResult(intent, 7001);
        } catch (Exception e) {
            toast("No image picker found on this phone.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 7001) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        String error = logoStore.saveFromUri(data.getData());
        if (error != null) {
            toast(error);
            return;
        }
        toast("Logo saved. It now shows on your invoices.");
        refreshAfterLogo(logoReturnScreen);
    }

    private void refreshAfterLogo(String returnScreen) {
        if ("editor".equals(returnScreen) && editing != null) {
            showEditor(editing);
        } else if ("preview".equals(returnScreen) && previewInvoice != null) {
            showPreview(previewInvoice, previewSaved, previewReturnsToEditor);
        } else {
            showProfile();
        }
    }

    // ================= PDF actions =================

    private String pdfFileName(Invoice inv) {
        String base = inv.number == null || inv.number.trim().isEmpty() ? "invoice" : inv.number.trim();
        return base.replaceAll("[^A-Za-z0-9._-]", "-") + ".pdf";
    }

    private void sharePdf(Invoice inv) {
        try {
            File dir = new File(getCacheDir(), "shared");
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, pdfFileName(inv));
            try (OutputStream out = new FileOutputStream(file)) {
                InvoicePdf.writePdf(inv, logoStore.load(), effectivePayment(inv), out);
            }
            Uri uri = PdfFileProvider.uriFor(file.getName());
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("application/pdf");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.putExtra(Intent.EXTRA_SUBJECT, "Invoice " + inv.number);
            intent.putExtra(Intent.EXTRA_TEXT,
                    "Invoice " + inv.number + " for " + Money.format(inv.totals().grandTotal, inv.currency)
                            + ", due " + InvoiceStore.prettyDate(inv.dueDate) + ".");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Share invoice PDF"));
        } catch (IOException e) {
            toast("Could not create the PDF. Please try again.");
        }
    }

    private void savePdfToDownloads(Invoice inv) {
        String fileName = pdfFileName(inv);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                // MediaStore Downloads: no storage permission needed.
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new IOException("MediaStore insert failed");
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IOException("No output stream");
                    InvoicePdf.writePdf(inv, logoStore.load(), effectivePayment(inv), out);
                }
                values.clear();
                values.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(uri, values, null, null);
                toast("Saved to Downloads: " + fileName);
            } else {
                File dir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
                if (dir == null) dir = getFilesDir();
                File file = new File(dir, fileName);
                try (OutputStream out = new FileOutputStream(file)) {
                    InvoicePdf.writePdf(inv, logoStore.load(), effectivePayment(inv), out);
                }
                toast("Saved: " + file.getAbsolutePath());
            }
        } catch (IOException e) {
            toast("Could not save the PDF. Please try Share PDF instead.");
        }
    }

    private void printInvoice(final Invoice inv) {
        PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
        if (pm == null) {
            toast("Printing is not available on this phone.");
            return;
        }
        pm.print("Invoice " + inv.number, new PrintDocumentAdapter() {
            @Override
            public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                 CancellationSignal cancellationSignal,
                                 LayoutResultCallback callback, Bundle extras) {
                if (cancellationSignal.isCanceled()) {
                    callback.onLayoutCancelled();
                    return;
                }
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(pdfFileName(inv))
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(InvoicePdf.pageCount(inv, effectivePayment(inv)))
                        .build();
                callback.onLayoutFinished(info, true);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                CancellationSignal cancellationSignal,
                                WriteResultCallback callback) {
                try (OutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                    InvoicePdf.writePdf(inv, logoStore.load(), effectivePayment(inv), out);
                    callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (IOException e) {
                    callback.onWriteFailed(e.getMessage());
                }
            }
        }, null);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
