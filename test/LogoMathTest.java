package com.ahmed.invoicegenerator;

import java.util.Arrays;

/**
 * JVM checks for logo sizing maths (ImageMath has no Android imports).
 * Run: javac -d /tmp/lt src/.../ImageMath.java test/LogoMathTest.java
 *      java -cp /tmp/lt com.ahmed.invoicegenerator.LogoMathTest
 */
public class LogoMathTest {

    private static int passed = 0;

    private static void check(String name, Object actual, Object expected) {
        String a = String.valueOf(actual);
        String e = String.valueOf(expected);
        if (!a.equals(e)) {
            throw new AssertionError(name + ": expected <" + e + "> but got <" + a + ">");
        }
        passed++;
        System.out.println("PASS " + name + " = " + a);
    }

    private static String size(int w, int h, int max) {
        return Arrays.toString(ImageMath.scaledSize(w, h, max));
    }

    public static void main(String[] args) {
        // Exact scaling, aspect preserved, never upscaled
        check("small logo unchanged", size(400, 200, 1024), "[400, 200]");
        check("wide logo scaled", size(4000, 1000, 1024), "[1024, 256]");
        check("tall logo scaled", size(500, 3000, 1024), "[171, 1024]");
        check("square scaled", size(2048, 2048, 1024), "[1024, 1024]");
        check("extreme strip", size(10000, 10, 1024), "[1024, 1]");
        check("bad size", size(0, 100, 1024), "[0, 0]");

        // Sample sizes keep decode memory sane
        check("sample small", ImageMath.sampleSize(800, 600, 1024), 1);
        check("sample 4000x3000", ImageMath.sampleSize(4000, 3000, 1024), 2);
        check("sample 8000x6000", ImageMath.sampleSize(8000, 6000, 1024), 4);
        check("sample very wide", ImageMath.sampleSize(12000, 300, 1024), 4);
        check("sample bad", ImageMath.sampleSize(0, 0, 1024), 1);

        // Usability guard
        check("usable normal", ImageMath.usable(512, 512), true);
        check("usable tiny rejected", ImageMath.usable(4, 400), false);
        check("usable zero rejected", ImageMath.usable(0, 0), false);
        check("usable huge rejected", ImageMath.usable(40000, 100), false);

        System.out.println("ALL " + passed + " CHECKS PASSED");
    }
}
