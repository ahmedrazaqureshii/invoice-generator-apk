package android.graphics.pdf;
import android.graphics.Canvas;
import java.io.IOException;
import java.io.OutputStream;
public class PdfDocument {
    public static class PageInfo {
        public static class Builder {
            public Builder(int w, int h, int n) {}
            public PageInfo create() { return new PageInfo(); }
        }
    }
    public static class Page {
        public Canvas getCanvas() { return null; }
    }
    public Page startPage(PageInfo info) { return new Page(); }
    public void finishPage(Page page) {}
    public void writeTo(OutputStream out) throws IOException {}
    public void close() {}
}
