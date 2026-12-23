package com.ahmed.invoicegenerator;

import android.graphics.Bitmap;
import android.graphics.Canvas;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Off-device visual check: renders every template with a sample invoice
 * (logo, long names, long address, discount, tax, payment details, notes)
 * to PNGs using AWT stubs for the Android graphics classes.
 * Run via test/render/run.sh. Output: /tmp/invoice-previews/
 */
public class RenderTemplates {

    static Bitmap sampleLogo() {
        BufferedImage img = new BufferedImage(480, 240, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x1D, 0x4E, 0xD8));
        g.fillOval(10, 30, 180, 180);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 84));
        g.drawString("AB", 42, 150);
        g.setColor(new Color(0x11, 0x18, 0x27));
        g.setFont(new Font("SansSerif", Font.BOLD, 52));
        g.drawString("ACME", 215, 112);
        g.setFont(new Font("SansSerif", Font.PLAIN, 40));
        g.drawString("DIGITAL STUDIO", 215, 162);
        g.dispose();
        return new Bitmap(img);
    }

    static Invoice sample(int template, int itemCount) {
        Invoice inv = new Invoice();
        inv.template = template;
        inv.number = "INV-2026-0007";
        inv.status = "Unpaid";
        inv.currency = "PKR";
        inv.issueDate = "2026-12-23";
        inv.dueDate = "2027-01-06";
        inv.businessName = "Acme Digital Studio International";
        inv.businessEmail = "hello@example.com";
        inv.businessPhone = "+92 300 0000000";
        inv.businessAddress = "123 Main Street, Karachi, Pakistan";
        inv.clientName = "Example Client Company";
        inv.clientEmail = "client@example.com";
        inv.clientPhone = "+61 400 000 000";
        inv.clientAddress = "123 Long Street Name, Pakenham, Victoria 3810, Australia";
        String[][] items = {
                {"Local SEO monthly retainer, Google Business Profile optimisation", "1", "85000"},
                {"Keyword research and content plan", "2", "25000"},
                {"Website audit", "1", "40000"},
                {"Blog writing, 1500 words each with internal linking and images", "4", "12000"},
                {"Backlink outreach", "10", "3500"},
                {"Monthly reporting", "1", "15000"},
        };
        for (int i = 0; i < itemCount; i++) {
            String[] it = items[i % items.length];
            inv.items.add(new Invoice.Item(it[0], it[1], it[2]));
        }
        inv.discountValue = "10";
        inv.discountIsPercent = true;
        inv.taxPercent = "5";
        inv.notes = "Payment within 14 days. Thank you for your business, "
                + "please quote the invoice number with your payment.";
        inv.paymentDetails = "Example Bank\nAccount title: Acme Digital Studio\n"
                + "IBAN: PK00EXAM0000000000000000\nJazzCash: 0300 0000000";
        return inv;
    }

    static void render(Invoice inv, Bitmap logo, int page, File out) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(InvoicePdf.PAGE_W * 2, InvoicePdf.PAGE_H * 2,
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.scale(2f, 2f);
        InvoicePdf.drawPage(canvas, inv, page, logo, inv.paymentDetails);
        ImageIO.write(bmp.image, "png", out);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "/tmp/invoice-previews");
        dir.mkdirs();
        Bitmap logo = sampleLogo();
        for (int i = 0; i < Templates.ALL.length; i++) {
            Invoice inv = sample(i, 6);
            render(inv, logo, 0, new File(dir, String.format("%02d-%s.png", i,
                    Templates.ALL[i].name.replace(' ', '-'))));
            render(inv, null, 0, new File(dir, String.format("%02d-%s-nologo.png", i,
                    Templates.ALL[i].name.replace(' ', '-'))));
            System.out.println(i + " " + Templates.ALL[i].name
                    + " pages=" + InvoicePdf.pageCount(inv, inv.paymentDetails));
        }
        // Multi-page checks: 30 items on a few layout families.
        for (int t : new int[]{0, 3, 4, 6, 7}) {
            Invoice inv = sample(t, 30);
            int pages = InvoicePdf.pageCount(inv, inv.paymentDetails);
            System.out.println("multipage template " + t + " " + Templates.ALL[t].name
                    + " pages=" + pages);
            render(inv, logo, 1, new File(dir, "multi-" + t + "-p2.png"));
            render(inv, logo, pages - 1, new File(dir, "multi-" + t + "-last.png"));
        }
        // Empty-ish invoice: one item, no notes/payment/logo.
        Invoice bare = sample(0, 1);
        bare.notes = "";
        bare.paymentDetails = "";
        bare.discountValue = "";
        bare.taxPercent = "";
        render(bare, null, 0, new File(dir, "bare-blue-wave.png"));
        System.out.println("DONE " + dir.getAbsolutePath());
    }
}
