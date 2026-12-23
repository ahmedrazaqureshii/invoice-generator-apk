package com.ahmed.invoicegenerator;

/**
 * Pure image sizing maths for the logo upload (no Android imports,
 * so it is unit-tested on the JVM in test/LogoMathTest.java).
 */
public final class ImageMath {

    /** Longest side we keep for a stored logo. Plenty for A4 print. */
    public static final int MAX_LOGO_PX = 1024;

    private ImageMath() {}

    /**
     * Power-of-two sample size for BitmapFactory so decoding a huge photo
     * never loads the full image into memory. Result keeps both sides
     * at or above maxPx where possible, then exact scaling finishes the job.
     */
    public static int sampleSize(int width, int height, int maxPx) {
        if (width <= 0 || height <= 0 || maxPx <= 0) return 1;
        int sample = 1;
        int w = width;
        int h = height;
        while (w / 2 >= maxPx && h / 2 >= maxPx) {
            w /= 2;
            h /= 2;
            sample *= 2;
            if (sample >= 64) break;
        }
        // Very wide/tall images: also sample down if one side is extreme.
        while (Math.max(width, height) / sample > maxPx * 4 && sample < 64) {
            sample *= 2;
        }
        return sample;
    }

    /** Exact target size fitting inside maxPx x maxPx, aspect preserved. */
    public static int[] scaledSize(int width, int height, int maxPx) {
        if (width <= 0 || height <= 0) return new int[]{0, 0};
        int longest = Math.max(width, height);
        if (longest <= maxPx) return new int[]{width, height};
        double scale = (double) maxPx / longest;
        int w = Math.max(1, (int) Math.round(width * scale));
        int h = Math.max(1, (int) Math.round(height * scale));
        return new int[]{w, h};
    }

    /** True if the image is usable at all (guards bad/empty picks). */
    public static boolean usable(int width, int height) {
        return width >= 8 && height >= 8 && width <= 30000 && height <= 30000;
    }
}
