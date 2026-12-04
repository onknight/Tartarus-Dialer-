package com.onknight.tartarusdialer;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.FrameLayout;

/**
 * A FrameLayout that takes the largest size with a fixed width/height ratio that fits in the space
 * it is given. Used so the wallpaper preview has exactly the shape of the phone screen.
 */
public class AspectFrameLayout extends FrameLayout {

    private float aspect = 0.5f; // width / height

    public AspectFrameLayout(Context context) {
        super(context);
    }

    public AspectFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setAspect(float widthOverHeight) {
        if (widthOverHeight > 0f && widthOverHeight != aspect) {
            aspect = widthOverHeight;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int maxW = MeasureSpec.getSize(widthMeasureSpec);
        int maxH = MeasureSpec.getSize(heightMeasureSpec);
        int w = Math.min(maxW, Math.round(maxH * aspect));
        int h = Math.round(w / aspect);
        super.onMeasure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }
}
