package android.graphics;
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final int FILTER_BITMAP_FLAG = 2;
    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Align { LEFT, CENTER, RIGHT }
    public static class FontMetrics { public float top, ascent, descent, bottom, leading; }
    private Typeface typeface;
    public Paint() {}
    public Paint(int flags) {}
    public Typeface setTypeface(Typeface tf) { this.typeface = tf; return tf; }
    public Typeface getTypeface() { return this.typeface; }
}
