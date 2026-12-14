package com.bramsgboard.mod;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Tools screen (Gboard's expanded AccessPointsPanel, opened from the toolbar button) used to keep
 * stock Gboard tiles under the Brams / "Của tôi" engines, which skip utility panels. This paints
 * every tile with the active theme's key fill, ink and corner style, and puts the stock look back
 * when an engine that does not own the panel (Liquid / Gboard) is active.
 */
public final class GBramsToolsPanelSkin {
    private static final int TAG_ORIG_BG = 0x62720b01;
    private static final int TAG_ORIG_TEXT = 0x62720b02;

    /** Colours the active engine wants for the tools tiles. */
    public static final class Colors {
        final int tileFill;
        final int tileStroke;
        final int text;
        final int icon;
        final float cornerRadiusDp;

        public Colors(int tileFill, int tileStroke, int text, int icon, float cornerRadiusDp) {
            this.tileFill = tileFill;
            this.tileStroke = tileStroke;
            this.text = text | 0xFF000000;
            this.icon = icon | 0xFF000000;
            this.cornerRadiusDp = cornerRadiusDp;
        }
    }

    /** Theme-coloured tile plate; the ripple keeps the stock touch feedback. */
    private static final class TileDrawable extends android.graphics.drawable.RippleDrawable {
        final int fill;
        final int stroke;
        final float radiusDp;
        private final GradientDrawable plate;
        private final float dp;

        TileDrawable(GradientDrawable plate, int fill, int stroke, int rippleColor, float radiusDp, float dp) {
            super(android.content.res.ColorStateList.valueOf(rippleColor), plate, null);
            this.plate = plate;
            this.fill = fill;
            this.stroke = stroke;
            this.radiusDp = radiusDp;
            this.dp = dp;
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            float maxR = Math.min(b.width(), b.height()) * 0.5f;
            plate.setCornerRadius(radiusDp < 0f ? maxR : Math.min(maxR, radiusDp * dp));
            super.onBoundsChange(b);
        }
    }

    private GBramsToolsPanelSkin() {}

    public static boolean isToolsPanelClassName(String cls) {
        return cls != null && cls.contains(".accesspoint.") && cls.contains("AccessPointsPanel");
    }

    /** Applies (colors != null) or removes (colors == null) the skin on every tools panel under root. */
    public static void apply(View root, Colors colors) {
        if (!(root instanceof ViewGroup)) return;
        try {
            walk((ViewGroup) root, colors, false, 0);
        } catch (Throwable ignore) {}
    }

    /** Skins one freshly bound soft key when it sits inside the tools panel; true if it did. */
    public static boolean skinIfInToolsPanel(View softKey, Colors colors) {
        if (softKey == null) return false;
        android.view.ViewParent p = softKey.getParent();
        for (int guard = 0; p instanceof View && guard < 10; guard++) {
            if (isToolsPanelClassName(p.getClass().getName())) {
                try {
                    skinTile(softKey, colors);
                } catch (Throwable ignore) {}
                return true;
            }
            p = p.getParent();
        }
        return false;
    }

    private static void walk(ViewGroup vg, Colors colors, boolean inPanel, int depth) {
        if (depth > 14) return;
        boolean panel = inPanel || isToolsPanelClassName(vg.getClass().getName());
        for (int i = 0, n = vg.getChildCount(); i < n; i++) {
            View c = vg.getChildAt(i);
            if (c == null) continue;
            if (panel && BramsPrefs.isSoftKeyView(c)) {
                skinTile(c, colors);
                continue;
            }
            if (panel && c instanceof ViewGroup) {
                if (colors == null) {
                    restoreOrigBg(c);
                } else {
                    Drawable bg = c.getBackground();
                    if (bg instanceof ColorDrawable) {
                        saveOrigBg(c, bg);
                        c.setBackground(null);
                    }
                }
            }
            if (c instanceof ViewGroup) {
                walk((ViewGroup) c, colors, panel, depth + 1);
            }
        }
    }

    private static void saveOrigBg(View v, Drawable bg) {
        if (v.getTag(TAG_ORIG_BG) == null) {
            v.setTag(TAG_ORIG_BG, bg != null ? bg : Boolean.FALSE);
        }
    }

    private static void restoreOrigBg(View v) {
        Object o = v.getTag(TAG_ORIG_BG);
        if (o == null) return;
        v.setTag(TAG_ORIG_BG, null);
        v.setBackground(o instanceof Drawable ? (Drawable) o : null);
    }

    private static void skinTile(View tile, Colors colors) {
        if (colors == null) {
            restoreOrigBg(tile);
            restoreInk(tile, 0);
            return;
        }
        Drawable cur = tile.getBackground();
        // Tiles without a stock background (legacy icon grid) only get ink; adding a plate there
        // would change the layout's look rather than its colours.
        if (cur instanceof TileDrawable) {
            TileDrawable td = (TileDrawable) cur;
            if (td.fill != colors.tileFill || td.stroke != colors.tileStroke || td.radiusDp != colors.cornerRadiusDp) {
                tile.setBackground(newTile(tile, colors));
            }
        } else if (cur != null) {
            saveOrigBg(tile, cur);
            tile.setBackground(newTile(tile, colors));
        }
        tintInk(tile, colors, 0);
    }

    private static Drawable newTile(View tile, Colors colors) {
        float dp = tile.getResources().getDisplayMetrics().density;
        GradientDrawable plate = new GradientDrawable();
        plate.setShape(GradientDrawable.RECTANGLE);
        plate.setColor(colors.tileFill);
        if ((colors.tileStroke >>> 24) != 0) {
            plate.setStroke(Math.max(1, Math.round(dp)), colors.tileStroke);
        }
        int ripple = (colors.text & 0x00FFFFFF) | 0x33000000;
        return new TileDrawable(plate, colors.tileFill, colors.tileStroke, ripple, colors.cornerRadiusDp, dp);
    }

    private static void tintInk(View v, Colors colors, int depth) {
        if (depth > 6) return;
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            if (tv.getTag(TAG_ORIG_TEXT) == null) {
                tv.setTag(TAG_ORIG_TEXT, tv.getTextColors());
            }
            if (tv.getCurrentTextColor() != colors.text) tv.setTextColor(colors.text);
        } else if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            Object applied = iv.getTag(TAG_ORIG_TEXT);
            // ImageView.setColorFilter compares by reference, so only touch it when the colour changes.
            if (!(applied instanceof Integer) || ((Integer) applied).intValue() != colors.icon) {
                iv.setTag(TAG_ORIG_TEXT, Integer.valueOf(colors.icon));
                iv.setColorFilter(colors.icon, android.graphics.PorterDuff.Mode.SRC_IN);
            }
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0, n = g.getChildCount(); i < n; i++) {
                tintInk(g.getChildAt(i), colors, depth + 1);
            }
        }
    }

    private static void restoreInk(View v, int depth) {
        if (depth > 6) return;
        Object o = v.getTag(TAG_ORIG_TEXT);
        if (o != null) {
            v.setTag(TAG_ORIG_TEXT, null);
            if (v instanceof TextView && o instanceof android.content.res.ColorStateList) {
                ((TextView) v).setTextColor((android.content.res.ColorStateList) o);
            } else if (v instanceof ImageView) {
                ((ImageView) v).clearColorFilter();
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0, n = g.getChildCount(); i < n; i++) {
                restoreInk(g.getChildAt(i), depth + 1);
            }
        }
    }
}
