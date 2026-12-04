package com.onknight.tartarusdialer;

import android.content.Context;
import android.content.SharedPreferences;

/** User preferences, stored locally. */
final class Settings {

    /** The overlay can never go below this, so text stays readable on any wallpaper. */
    static final int OVERLAY_MIN = 25;
    static final int OVERLAY_MAX = 80;
    static final int OVERLAY_DEFAULT = 35;

    private static final String PREFS = "tartarus_settings";
    private static final String KEY_CONFIRM_FAVOURITES = "confirm_favourite_calls";
    private static final String KEY_OVERLAY = "wallpaper_overlay_percent";
    private static final String KEY_ACCENT = "accent_color";

    private Settings() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Off by default: one-touch calling stays the default experience. */
    static boolean confirmFavouriteCalls(Context c) {
        return prefs(c).getBoolean(KEY_CONFIRM_FAVOURITES, false);
    }

    static void setConfirmFavouriteCalls(Context c, boolean value) {
        prefs(c).edit().putBoolean(KEY_CONFIRM_FAVOURITES, value).apply();
    }

    /** How strongly the wallpaper is darkened, in percent (OVERLAY_MIN..OVERLAY_MAX). */
    static int wallpaperOverlayPercent(Context c) {
        int v = prefs(c).getInt(KEY_OVERLAY, OVERLAY_DEFAULT);
        return Math.max(OVERLAY_MIN, Math.min(OVERLAY_MAX, v));
    }

    static void setWallpaperOverlayPercent(Context c, int percent) {
        int v = Math.max(OVERLAY_MIN, Math.min(OVERLAY_MAX, percent));
        prefs(c).edit().putInt(KEY_OVERLAY, v).apply();
    }

    /** The highlight colour used for rings, buttons and labels (opaque ARGB). */
    static int accentColor(Context c) {
        return prefs(c).getInt(KEY_ACCENT, Accent.DEFAULT);
    }

    static void setAccentColor(Context c, int color) {
        prefs(c).edit().putInt(KEY_ACCENT, color | 0xFF000000).apply();
    }
}
