package com.ahmed.invoicegenerator;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The business logo: one image kept in app-private storage (filesDir),
 * always stored as PNG so transparency survives. Picked through the
 * system document/photo picker, so no storage permission is needed.
 * It is a business-profile asset: it shows on new and existing invoices
 * until removed.
 */
public class LogoStore {

    private static final String FILE_NAME = "business_logo.png";
    private final Context ctx;
    private Bitmap cached;

    public LogoStore(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    private File file() {
        return new File(ctx.getFilesDir(), FILE_NAME);
    }

    public boolean hasLogo() {
        return file().exists() && file().length() > 0;
    }

    /** Decoded logo, or null if none / unreadable. Cached after first load. */
    public Bitmap load() {
        if (cached != null && !cached.isRecycled()) return cached;
        if (!hasLogo()) return null;
        try {
            cached = BitmapFactory.decodeFile(file().getAbsolutePath());
        } catch (Throwable t) {
            cached = null;
        }
        return cached;
    }

    /**
     * Copy a picked image into private storage, downscaled to at most
     * ImageMath.MAX_LOGO_PX on the longest side. Returns null on success,
     * or a user-friendly error message. Never throws.
     */
    public String saveFromUri(Uri uri) {
        if (uri == null) return "No image was selected.";
        Bitmap decoded = null;
        Bitmap scaled = null;
        try {
            // 1) Read dimensions only, so a huge photo cannot OOM the app.
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                if (in == null) return "Could not open that image. Please try another.";
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (!ImageMath.usable(bounds.outWidth, bounds.outHeight)) {
                return "That file is not a usable image. Please pick a PNG, JPG or WebP logo.";
            }

            // 2) Decode sampled, then exact-scale.
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = ImageMath.sampleSize(
                    bounds.outWidth, bounds.outHeight, ImageMath.MAX_LOGO_PX);
            try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                if (in == null) return "Could not open that image. Please try another.";
                decoded = BitmapFactory.decodeStream(in, null, opts);
            }
            if (decoded == null) {
                return "Could not read that image. Please pick a PNG, JPG or WebP logo.";
            }
            int[] target = ImageMath.scaledSize(
                    decoded.getWidth(), decoded.getHeight(), ImageMath.MAX_LOGO_PX);
            if (target[0] != decoded.getWidth() || target[1] != decoded.getHeight()) {
                scaled = Bitmap.createScaledBitmap(decoded, target[0], target[1], true);
            } else {
                scaled = decoded;
            }

            // 3) Write via a temp file so a failure never corrupts the old logo.
            File tmp = new File(ctx.getFilesDir(), FILE_NAME + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    tmp.delete();
                    return "Could not save that logo. Please try another image.";
                }
            }
            File dest = file();
            if (dest.exists() && !dest.delete()) {
                tmp.delete();
                return "Could not save that logo. Please try again.";
            }
            if (!tmp.renameTo(dest)) {
                tmp.delete();
                return "Could not save that logo. Please try again.";
            }
            cached = scaled == decoded ? decoded : scaled;
            if (scaled != decoded && decoded != null) decoded.recycle();
            return null;
        } catch (OutOfMemoryError e) {
            return "That image is too large. Please pick a smaller logo image.";
        } catch (IOException | SecurityException e) {
            return "Could not open that image. Please try another.";
        } catch (Throwable t) {
            return "Could not use that image. Please pick a PNG, JPG or WebP logo.";
        }
    }

    public void remove() {
        cached = null;
        File f = file();
        if (f.exists()) f.delete();
    }
}
