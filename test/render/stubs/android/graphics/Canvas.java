package android.graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
public class Canvas {
    private final Graphics2D g;
    private final int w, h;
    public Canvas(Bitmap bmp) {
        g = bmp.image.createGraphics();
        w = bmp.getWidth(); h = bmp.getHeight();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
    public void scale(float sx, float sy) { g.scale(sx, sy); }
    private java.awt.Color awt(Paint p) {
        int c = p.color;
        int a = (c >>> 24) & 0xFF;
        a = a * p.alpha / 255;
        return new java.awt.Color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, a);
    }
    public void drawColor(int color) {
        Paint p = new Paint(); p.setColor(color);
        g.setColor(awt(p));
        g.fillRect(0, 0, w, h);
    }
    public void drawRect(float l, float t, float r, float b, Paint p) {
        g.setColor(awt(p));
        g.fillRect(Math.round(l), Math.round(t), Math.round(r - l), Math.round(b - t));
    }
    public void drawRoundRect(RectF rect, float rx, float ry, Paint p) {
        g.setColor(awt(p));
        g.fill(new RoundRectangle2D.Float(rect.left, rect.top,
            rect.right - rect.left, rect.bottom - rect.top, rx * 2, ry * 2));
    }
    public void drawPath(Path path, Paint p) {
        g.setColor(awt(p));
        g.fill(path.path);
    }
    public void drawText(String text, float x, float y, Paint p) {
        if (text == null) return;
        g.setColor(awt(p));
        g.setFont(p.font());
        if (p.letterSpacing == 0f) {
            g.drawString(text, x, y);
        } else {
            float cx = x;
            for (int i = 0; i < text.length(); i++) {
                String ch = text.substring(i, i + 1);
                g.drawString(ch, cx, y);
                cx += p.measureText(ch) + p.letterSpacing * p.textSize;
            }
        }
    }
    public void drawBitmap(Bitmap bmp, Object src, RectF dst, Paint p) {
        g.drawImage(bmp.image, Math.round(dst.left), Math.round(dst.top),
            Math.round(dst.right - dst.left), Math.round(dst.bottom - dst.top), null);
    }
}
