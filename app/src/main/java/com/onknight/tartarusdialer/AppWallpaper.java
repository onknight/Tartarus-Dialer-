package com.onknight.tartarusdialer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * The app's background. The chosen photo (already cropped to the screen shape) lives in private
 * storage as wallpaper.jpg. With no photo, the ImageView's built-in default background shows.
 * A dark overlay of adjustable strength keeps text readable on any image.
 */
final class AppWallpaper {

    private static final String FILE_NAME = "wallpaper.jpg";
    private static final String TEMP_NAME = "wallpaper.tmp";

    private AppWallpaper() {
    }

    static File file(Context c) {
        return new File(c.getFilesDir(), FILE_NAME);
    }

    static boolean hasCustom(Context c) {
        return file(c).isFile();
    }

    /** Colour of the readability overlay for a strength in percent. */
    static int scrimColor(int percent) {
        return Color.argb(Math.round(percent * 255f / 100f), 0, 0, 0);
    }

    /**
     * Shows the current wallpaper and overlay. Cheap to call repeatedly: the photo is only
     * decoded again when the file has changed.
     */
    static void apply(Context c, ImageView target, View scrim) {
        scrim.setBackgroundColor(scrimColor(Settings.wallpaperOverlayPercent(c)));

        File f = file(c);
        if (!f.isFile()) {
            if (target.getTag() != null) {
                target.setImageDrawable(null);   // reveals the default background
                target.setTag(null);
            }
            return;
        }
        Long stamp = f.lastModified();
        if (stamp.equals(target.getTag())) {
            return;
        }
        Bitmap b = decodeForScreen(c, f);
        if (b != null) {
            target.setImageBitmap(b);
            target.setTag(stamp);
        } else {
            target.setImageDrawable(null);
            target.setTag(null);
        }
    }

    private static Bitmap decodeForScreen(Context c, File f) {
        try {
            DisplayMetrics dm = c.getResources().getDisplayMetrics();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), bounds);
            int sample = 1;
            int target = Math.max(dm.widthPixels, dm.heightPixels);
            while (bounds.outWidth > 0
                    && Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getPath(), opts);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    /** Saves an already-cropped bitmap as the wallpaper. Returns false on failure. */
    static boolean save(Context c, Bitmap cropped) {
        File tmp = new File(c.getFilesDir(), TEMP_NAME);
        File dest = file(c);
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            if (!cropped.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
                return false;
            }
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return false;
        }
        if (dest.exists() && !dest.delete()) {
            return false;
        }
        return tmp.renameTo(dest);
    }

    /** Removes the chosen photo so the default background returns. */
    static void clear(Context c) {
        //noinspection ResultOfMethodCallIgnored
        file(c).delete();
    }
}
