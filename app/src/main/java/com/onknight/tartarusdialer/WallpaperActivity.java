package com.onknight.tartarusdialer;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Wallpaper settings: choose a photo, position and zoom it to the screen shape, darken it for
 * readability, or restore the default background.
 *
 * Two modes on one screen: previewing the current background, and positioning a newly chosen photo.
 */
public class WallpaperActivity extends BaseCallActivity {

    private static final int REQ_PHOTO = 1;
    private static final int MAX_DECODE_SIDE = 3072;
    private static final int MAX_OUTPUT_SIDE = 2400;

    private ImageView previewImage;
    private View previewScrim;
    private CropView cropView;
    private TextView hint;
    private View previewControls;
    private View cropControls;
    private Button restoreButton;
    private Button saveButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupEdgeToEdge();
        setContentView(R.layout.activity_wallpaper);
        applyInsets(findViewById(R.id.root), findViewById(R.id.content));

        DisplayMetrics dm = getResources().getDisplayMetrics();
        AspectFrameLayout frame = findViewById(R.id.previewFrame);
        frame.setAspect(dm.widthPixels / (float) dm.heightPixels);

        previewImage = findViewById(R.id.previewImage);
        previewScrim = findViewById(R.id.previewScrim);
        cropView = findViewById(R.id.cropView);
        hint = findViewById(R.id.hint);
        previewControls = findViewById(R.id.previewControls);
        cropControls = findViewById(R.id.cropControls);
        restoreButton = findViewById(R.id.restoreButton);
        saveButton = findViewById(R.id.saveButton);

        AppWallpaper.apply(this, previewImage, previewScrim);
        Accent.apply(findViewById(R.id.root));
        setupColourPicker();

        // Readability slider: never lets the overlay drop below the minimum.
        SeekBar seek = findViewById(R.id.overlaySeek);
        seek.setMax(Settings.OVERLAY_MAX - Settings.OVERLAY_MIN);
        seek.setProgress(Settings.wallpaperOverlayPercent(this) - Settings.OVERLAY_MIN);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int percent = Settings.OVERLAY_MIN + progress;
                Settings.setWallpaperOverlayPercent(WallpaperActivity.this, percent);
                previewScrim.setBackgroundColor(AppWallpaper.scrimColor(percent));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.chooseButton).setOnClickListener(v -> startPhotoPicker());
        restoreButton.setOnClickListener(v -> confirmRestore());
        findViewById(R.id.zoomIn).setOnClickListener(v -> cropView.zoomBy(1.25f));
        findViewById(R.id.zoomOut).setOnClickListener(v -> cropView.zoomBy(0.8f));
        findViewById(R.id.cancelCrop).setOnClickListener(v -> setCropping(false));
        saveButton.setOnClickListener(v -> saveCrop());

        setCropping(false);
    }

    // ---------------------------------------------------------------------------------------
    // Highlight colour
    // ---------------------------------------------------------------------------------------

    /** Row of preset swatches plus a rainbow slider for a custom colour. All choices are bright. */
    private void setupColourPicker() {
        SeekBar hue = findViewById(R.id.hueSeek);

        GradientDrawable rainbow = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Accent.fromHue(0), Accent.fromHue(60), Accent.fromHue(120),
                        Accent.fromHue(180), Accent.fromHue(240), Accent.fromHue(300),
                        Accent.fromHue(360)});
        float density = getResources().getDisplayMetrics().density;
        rainbow.setCornerRadius(12f * density);
        rainbow.setSize(-1, Math.round(22f * density));
        hue.setProgressDrawable(rainbow);
        hue.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
        hue.setMax(360);
        hue.setProgress(Math.round(Accent.hueOf(Accent.get(this))));
        hue.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    chooseAccent(Accent.fromHue(progress), false);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        buildSwatches();
    }

    private void chooseAccent(int color, boolean fromSwatch) {
        Settings.setAccentColor(this, color);
        Accent.apply(findViewById(R.id.root));
        buildSwatches();
        if (fromSwatch) {
            ((SeekBar) findViewById(R.id.hueSeek)).setProgress(Math.round(Accent.hueOf(color)));
        }
    }

    private void buildSwatches() {
        LinearLayout row = findViewById(R.id.swatchRow);
        row.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int current = Accent.get(this) | 0xFF000000;
        String[] names = getResources().getStringArray(R.array.swatch_names);

        for (int i = 0; i < Accent.PRESETS.length; i++) {
            final int color = Accent.PRESETS[i];
            boolean selected = (color | 0xFF000000) == current;

            FrameLayout cell = new FrameLayout(this);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                    Math.round(48f * density), 1f));
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setContentDescription(selected
                    ? getString(R.string.cd_swatch_selected, names[i]) : names[i]);

            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(color);
            g.setStroke(Math.round((selected ? 4f : 1.5f) * density),
                    selected ? 0xFFFFFFFF : 0x66FFFFFF);
            dot.setBackground(g);
            int size = Math.round(38f * density);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
            lp.gravity = android.view.Gravity.CENTER;
            cell.addView(dot, lp);

            cell.setOnClickListener(v -> chooseAccent(color, true));
            row.addView(cell);
        }
    }

    private void setCropping(boolean on) {
        cropView.setVisibility(on ? View.VISIBLE : View.GONE);
        previewScrim.setVisibility(on ? View.GONE : View.VISIBLE);
        previewControls.setVisibility(on ? View.GONE : View.VISIBLE);
        cropControls.setVisibility(on ? View.VISIBLE : View.GONE);
        hint.setText(on ? R.string.wallpaper_hint_crop : R.string.wallpaper_hint_preview);
        restoreButton.setEnabled(AppWallpaper.hasCustom(this));
        restoreButton.setAlpha(restoreButton.isEnabled() ? 1f : 0.5f);
        saveButton.setEnabled(true);
    }

    // ---------------------------------------------------------------------------------------
    // Choosing and positioning
    // ---------------------------------------------------------------------------------------

    private void startPhotoPicker() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_PHOTO);
        } catch (ActivityNotFoundException e) {
            toast(R.string.toast_no_app);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PHOTO || resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        loadForCropping(data.getData());
    }

    /** Decodes the chosen photo off the UI thread, then switches to positioning mode. */
    private void loadForCropping(final Uri source) {
        final Context app = getApplicationContext();
        new Thread(() -> {
            Bitmap decoded = null;
            try {
                decoded = PhotoUtil.decodeSampled(app, source, MAX_DECODE_SIDE);
            } catch (Exception | OutOfMemoryError ignored) {
                // Reported to the user below.
            }
            final Bitmap result = decoded;
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                if (result == null) {
                    toast(R.string.toast_photo_failed);
                } else {
                    cropView.setBitmap(result);
                    setCropping(true);
                }
            });
        }).start();
    }

    private void saveCrop() {
        if (!cropView.hasBitmap()) {
            return;
        }
        saveButton.setEnabled(false);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        float scale = Math.min(1f, MAX_OUTPUT_SIDE / (float) Math.max(dm.widthPixels, dm.heightPixels));
        int outW = Math.round(dm.widthPixels * scale);
        int outH = Math.round(dm.heightPixels * scale);
        final Bitmap cropped = cropView.crop(outW, outH);

        final Context app = getApplicationContext();
        new Thread(() -> {
            final boolean ok = AppWallpaper.save(app, cropped);
            cropped.recycle();
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                if (ok) {
                    toast(R.string.toast_wallpaper_saved);
                    finish();
                } else {
                    saveButton.setEnabled(true);
                    toast(R.string.toast_photo_failed);
                }
            });
        }).start();
    }

    private void confirmRestore() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(R.string.wallpaper_restore_title)
                .setMessage(R.string.wallpaper_restore_message)
                .setPositiveButton(R.string.wallpaper_restore_action, (d, w) -> {
                    AppWallpaper.clear(this);
                    AppWallpaper.apply(this, previewImage, previewScrim);
                    setCropping(false);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
