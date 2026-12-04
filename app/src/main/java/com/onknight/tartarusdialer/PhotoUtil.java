package com.onknight.tartarusdialer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Copies a gallery photo into the app's private storage as a small square JPEG, so favourites keep
 * working even if the original is moved or deleted, and nothing outside the app is referenced.
 */
final class PhotoUtil {

    private static final int SIZE = 512;
    private static final String DIR = "photos";

    private PhotoUtil() {
    }

    /** Returns a file:// URI string for the new private copy. Throws if the image can't be read. */
    static String importSquare(Context ctx, Uri source) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(source)) {
            if (in == null) {
                throw new IOException("Cannot open image");
            }
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Not an image");
        }

        int sample = 1;
        while (Math.min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap decoded;
        try (InputStream in = ctx.getContentResolver().openInputStream(source)) {
            if (in == null) {
                throw new IOException("Cannot open image");
            }
            decoded = BitmapFactory.decodeStream(in, null, opts);
        }
        if (decoded == null) {
            throw new IOException("Cannot decode image");
        }

        int side = Math.min(decoded.getWidth(), decoded.getHeight());
        int x = (decoded.getWidth() - side) / 2;
        int y = (decoded.getHeight() - side) / 2;
        Matrix m = new Matrix();
        if (side > SIZE) {
            float scale = SIZE / (float) side;
            m.postScale(scale, scale);
        }
        int rotation = readRotation(ctx, source);
        if (rotation != 0) {
            m.postRotate(rotation);
        }
        Bitmap square = Bitmap.createBitmap(decoded, x, y, side, side, m, true);

        File dir = new File(ctx.getFilesDir(), DIR);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Cannot create folder");
        }
        File out = new File(dir, "fav_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            square.compress(Bitmap.CompressFormat.JPEG, 90, fos);
        }
        if (square != decoded) {
            square.recycle();
        }
        decoded.recycle();
        return Uri.fromFile(out).toString();
    }

    /**
     * Decodes an image for on-screen cropping: shrunk so its longest side is at most
     * {@code maxSide}, and rotated upright according to its EXIF data.
     */
    static Bitmap decodeSampled(Context ctx, Uri source, int maxSide) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(source)) {
            if (in == null) {
                throw new IOException("Cannot open image");
            }
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Not an image");
        }
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > maxSide) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap decoded;
        try (InputStream in = ctx.getContentResolver().openInputStream(source)) {
            if (in == null) {
                throw new IOException("Cannot open image");
            }
            decoded = BitmapFactory.decodeStream(in, null, opts);
        }
        if (decoded == null) {
            throw new IOException("Cannot decode image");
        }
        int rotation = readRotation(ctx, source);
        if (rotation == 0) {
            return decoded;
        }
        Matrix m = new Matrix();
        m.postRotate(rotation);
        Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(),
                decoded.getHeight(), m, true);
        if (rotated != decoded) {
            decoded.recycle();
        }
        return rotated;
    }

    static int readRotation(Context ctx, Uri source) {
        try (InputStream in = ctx.getContentResolver().openInputStream(source)) {
            if (in == null) {
                return 0;
            }
            int o = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (o) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    /** Deletes the file if (and only if) it is one of our private photo copies. */
    static void deleteIfPrivate(Context ctx, String uriString) {
        if (uriString == null) {
            return;
        }
        try {
            Uri uri = Uri.parse(uriString);
            if (!"file".equals(uri.getScheme()) || uri.getPath() == null) {
                return;
            }
            File file = new File(uri.getPath());
            File dir = new File(ctx.getFilesDir(), DIR);
            if (file.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        } catch (Exception ignored) {
            // Best effort cleanup only.
        }
    }
}
