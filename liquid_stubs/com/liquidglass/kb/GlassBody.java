package com.liquidglass.kb;

import android.graphics.drawable.Drawable;
import android.view.View;

final class GlassBody {
    static boolean lastPanel;

    private GlassBody() {}

    static View bodyHost(View view) { return view; }
    static View bodyRoot() { return null; }
    static Drawable createBlur(View view, int radius, float cornerRadius) { return null; }

    static final class BodyDrawable extends android.graphics.drawable.ColorDrawable {
        Drawable blur;
        boolean blurTried;
        android.graphics.Path clip;
        boolean dark;
        boolean flat;
        View host;
    }
}
