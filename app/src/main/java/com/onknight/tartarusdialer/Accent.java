package com.onknight.tartarusdialer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The user-chosen highlight colour, and the drawables built from it.
 *
 * Layouts mark views with a tag such as android:tag="a:solid:28". Accent.apply(rootView) walks the
 * view tree and styles every tagged view with the current colour, so changing the colour re-skins
 * the whole screen in one call.
 *
 * Tags:  a:text  a:ontext  a:solid:R  a:outline:R  a:circle  a:circlefill  a:ring:R:STROKE
 *        a:panel  a:search  a:check  a:seek      (R and STROKE are in dp)
 */
final class Accent {

    static final int DEFAULT = 0xFFFF8A4C;
    /** Text/icons drawn on top of a solid accent fill. All presets are bright, so this is dark. */
    static final int ON_ACCENT = 0xFF1A0E08;

    /** Bright colours only, so text and rings always stand out on the dark interface. */
    static final int[] PRESETS = {
            0xFFFF8A4C, // Ember orange
            0xFFFFC247, // Gold
            0xFFA3E635, // Lime
            0xFF4FD1C5, // Aqua
            0xFF5AB2FF, // Sky blue
            0xFFB794F6, // Violet
            0xFFFF7AA8, // Rose
            0xFFF2F2F2  // Silver
    };

    private static final int PANEL_TOP = 0xE61C1410;
    private static final int PANEL_BOTTOM = 0xE60F0B09;
    private static final int FIELD_FILL = 0xE6120E0C;
    private static final int NAV_FILL = 0xD9140E0B;

    private Accent() {
    }

    static int get(Context c) {
        return Settings.accentColor(c);
    }

    /** A bright, readable colour for a hue (0..360) used by the custom colour slider. */
    static int fromHue(float hue) {
        return Color.HSVToColor(new float[]{hue, 0.6f, 1f});
    }

    static float hueOf(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        return hsv[0];
    }

    private static int blend(int from, int to, float amount) {
        int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * amount);
        int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * amount);
        int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount);
        return Color.rgb(r, g, b);
    }

    private static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    // ---------------------------------------------------------------------------------------
    // Drawables
    // ---------------------------------------------------------------------------------------

    /** Filled accent pill with a soft top-to-bottom shine and a touch ripple. */
    static Drawable solid(Context c, float radiusDp) {
        int base = get(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{blend(base, Color.WHITE, 0.18f), blend(base, Color.BLACK, 0.12f)});
        g.setCornerRadius(dp(c, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), g, null);
    }

    /** Dark pill with an accent outline. */
    static Drawable outline(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(FIELD_FILL);
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.round(dp(c, 2f)), get(c));
        return new RippleDrawable(ColorStateList.valueOf((get(c) & 0x00FFFFFF) | 0x44000000), g, null);
    }

    /** Round button background: outlined, or filled with the accent. */
    static Drawable circle(Context c, boolean filled) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        if (filled) {
            g.setColor(get(c));
        } else {
            g.setColor(NAV_FILL);
            g.setStroke(Math.round(dp(c, 2.5f)), get(c));
        }
        return g;
    }

    /** Transparent frame in the accent colour, drawn over photos. */
    static Drawable ring(Context c, float radiusDp, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.round(dp(c, strokeDp)), get(c));
        return g;
    }

    /** Dark glass panel with a faint accent edge. */
    static Drawable panel(Context c) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{PANEL_TOP, PANEL_BOTTOM});
        g.setCornerRadius(dp(c, 26f));
        g.setStroke(Math.round(dp(c, 1.5f)), (get(c) & 0x00FFFFFF) | 0x66000000);
        return g;
    }

    static Drawable searchField(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(FIELD_FILL);
        g.setCornerRadius(dp(c, 16f));
        g.setStroke(Math.round(dp(c, 2f)), get(c));
        return g;
    }

    // ---------------------------------------------------------------------------------------
    // Applying to a view tree
    // ---------------------------------------------------------------------------------------

    /** Styles every tagged view under (and including) {@code v} with the current colour. */
    static void apply(View v) {
        Object tag = v.getTag();
        if (tag instanceof String && ((String) tag).startsWith("a:")) {
            applyOne(v, ((String) tag).substring(2).split(":"));
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                apply(g.getChildAt(i));
            }
        }
    }

    private static float num(String[] parts, int index, float fallback) {
        try {
            return Float.parseFloat(parts[index]);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static void applyOne(View v, String[] p) {
        Context c = v.getContext();
        int accent = get(c);
        switch (p[0]) {
            case "text":
                ((TextView) v).setTextColor(accent);
                break;
            case "ontext":
                ((TextView) v).setTextColor(ON_ACCENT);
                break;
            case "solid":
                v.setBackground(solid(c, num(p, 1, 24f)));
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(ON_ACCENT);
                }
                break;
            case "outline":
                v.setBackground(outline(c, num(p, 1, 24f)));
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(accent);
                }
                break;
            case "circle":
            case "circlefill": {
                boolean filled = "circlefill".equals(p[0]);
                v.setBackground(circle(c, filled));
                if (v instanceof ImageView) {
                    ((ImageView) v).setImageTintList(
                            ColorStateList.valueOf(filled ? ON_ACCENT : accent));
                }
                break;
            }
            case "ring":
                v.setForeground(ring(c, num(p, 1, 0f), num(p, 2, 3f)));
                break;
            case "panel":
                v.setBackground(panel(c));
                break;
            case "search":
                v.setBackground(searchField(c));
                break;
            case "check":
                ((CheckBox) v).setButtonTintList(ColorStateList.valueOf(accent));
                break;
            case "seek": {
                SeekBar s = (SeekBar) v;
                s.setProgressTintList(ColorStateList.valueOf(accent));
                s.setThumbTintList(ColorStateList.valueOf(accent));
                break;
            }
            default:
                break;
        }
    }
}
