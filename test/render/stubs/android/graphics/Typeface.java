package android.graphics;
public class Typeface {
    public static final int NORMAL = 0;
    public static final int BOLD = 1;
    public static final Typeface SANS_SERIF = new Typeface("SansSerif", false);
    public static final Typeface SERIF = new Typeface("Serif", false);
    public final String family;
    public final boolean bold;
    Typeface(String f, boolean b) { family=f; bold=b; }
    public static Typeface create(Typeface base, int style) {
        return new Typeface(base.family, style == BOLD);
    }
}
