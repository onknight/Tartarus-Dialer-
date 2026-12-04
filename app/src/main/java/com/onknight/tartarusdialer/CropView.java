package com.onknight.tartarusdialer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * Shows a photo that always covers the whole view. The user drags to move it and pinches (or uses
 * the zoom buttons) to zoom. What is visible in the view is exactly what crop() returns.
 */
public class CropView extends View {

    private static final float MAX_ZOOM = 5f; // times the minimum "cover" scale

    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    private final RectF rect = new RectF();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaleDetector;

    private Bitmap bitmap;
    private float minScale = 1f;
    private float maxScale = MAX_ZOOM;
    private float lastX;
    private float lastY;

    public CropView(Context context) {
        this(context, null);
    }

    public CropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        applyScale(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                        return true;
                    }
                });
    }

    void setBitmap(Bitmap b) {
        bitmap = b;
        resetToCover();
        invalidate();
    }

    boolean hasBitmap() {
        return bitmap != null;
    }

    /** Zooms around the centre of the view. factor > 1 zooms in. */
    void zoomBy(float factor) {
        applyScale(factor, getWidth() / 2f, getHeight() / 2f);
    }

    /** Returns the visible area as a bitmap of the given size. */
    Bitmap crop(int outW, int outH) {
        Bitmap out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        if (bitmap == null || getWidth() == 0 || getHeight() == 0) {
            return out;
        }
        Matrix m = new Matrix(matrix);
        m.postScale(outW / (float) getWidth(), outH / (float) getHeight());
        new Canvas(out).drawBitmap(bitmap, m, paint);
        return out;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        resetToCover();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, matrix, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (bitmap == null) {
            return false;
        }
        scaleDetector.onTouchEvent(e);

        int action = e.getActionMasked();
        int skip = (action == MotionEvent.ACTION_POINTER_UP) ? e.getActionIndex() : -1;
        float sx = 0f;
        float sy = 0f;
        int n = 0;
        for (int i = 0; i < e.getPointerCount(); i++) {
            if (i == skip) {
                continue;
            }
            sx += e.getX(i);
            sy += e.getY(i);
            n++;
        }
        if (n == 0) {
            return true;
        }
        float fx = sx / n;
        float fy = sy / n;

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                lastX = fx;
                lastY = fy;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                lastX = fx;
                lastY = fy;
                break;
            case MotionEvent.ACTION_MOVE:
                matrix.postTranslate(fx - lastX, fy - lastY);
                lastX = fx;
                lastY = fy;
                clamp();
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    // ---------------------------------------------------------------------------------------

    /** Scales the photo to just cover the view and centres it. */
    private void resetToCover() {
        if (bitmap == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        float bw = bitmap.getWidth();
        float bh = bitmap.getHeight();
        float s = Math.max(getWidth() / bw, getHeight() / bh);
        minScale = s;
        maxScale = s * MAX_ZOOM;
        matrix.reset();
        matrix.postScale(s, s);
        matrix.postTranslate((getWidth() - bw * s) / 2f, (getHeight() - bh * s) / 2f);
    }

    private float currentScale() {
        matrix.getValues(values);
        return values[Matrix.MSCALE_X];
    }

    private void applyScale(float factor, float px, float py) {
        if (bitmap == null) {
            return;
        }
        float current = currentScale();
        float target = Math.max(minScale, Math.min(maxScale, current * factor));
        float f = target / current;
        matrix.postScale(f, f, px, py);
        clamp();
        invalidate();
    }

    /** Keeps the photo covering the whole view (no empty edges). */
    private void clamp() {
        rect.set(0f, 0f, bitmap.getWidth(), bitmap.getHeight());
        matrix.mapRect(rect);
        float dx = 0f;
        float dy = 0f;
        if (rect.width() <= getWidth()) {
            dx = (getWidth() - rect.width()) / 2f - rect.left;
        } else if (rect.left > 0f) {
            dx = -rect.left;
        } else if (rect.right < getWidth()) {
            dx = getWidth() - rect.right;
        }
        if (rect.height() <= getHeight()) {
            dy = (getHeight() - rect.height()) / 2f - rect.top;
        } else if (rect.top > 0f) {
            dy = -rect.top;
        } else if (rect.bottom < getHeight()) {
            dy = getHeight() - rect.bottom;
        }
        matrix.postTranslate(dx, dy);
    }
}
