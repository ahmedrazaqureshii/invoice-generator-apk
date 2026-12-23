package android.graphics;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final int FILTER_BITMAP_FLAG = 2;
    int color = Color.BLACK;
    float textSize = 12f;
    Typeface typeface = Typeface.SANS_SERIF;
    int alpha = 255;
    float letterSpacing = 0f;
    private static final Graphics2D G =
        new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB).createGraphics();
    public Paint() {}
    public Paint(int flags) {}
    public void setColor(int c) { color = c; }
    public int getColor() { return color; }
    public void setTextSize(float s) { textSize = s; }
    public float getTextSize() { return textSize; }
    public void setTypeface(Typeface t) { if (t != null) typeface = t; }
    public void setAlpha(int a) { alpha = a; }
    public void setLetterSpacing(float s) { letterSpacing = s; }
    Font font() {
        return new Font(typeface.family, typeface.bold ? Font.BOLD : Font.PLAIN, 12)
            .deriveFont(textSize);
    }
    public float measureText(String text) {
        if (text == null) return 0;
        FontMetrics fm = G.getFontMetrics(font());
        return fm.stringWidth(text) + letterSpacing * textSize * Math.max(0, text.length() - 1);
    }
}
