package com.liquidglass.kb;

import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.view.View;

final class GlassCaps {
    static final class KeyDrawable extends ColorDrawable {
        RectF cap;
        boolean dark;
        float dp;
        View key;
        float mergeK;
        float mergeRadius;
        RectF mergeRect;
        boolean merged;
        boolean panel;
        float press;
    }
}
