package com.example.kabsuy.util;

import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;

import androidx.annotation.NonNull;

/**
 * Applies a Typeface to part of a string (used for the script-font name in the greeting).
 * The framework's TypefaceSpan(Typeface) needs API 28, and this app supports API 24.
 */
public class CustomTypefaceSpan extends MetricAffectingSpan {

    private final Typeface typeface;

    public CustomTypefaceSpan(@NonNull Typeface typeface) {
        this.typeface = typeface;
    }

    @Override
    public void updateDrawState(@NonNull TextPaint paint) {
        apply(paint);
    }

    @Override
    public void updateMeasureState(@NonNull TextPaint paint) {
        apply(paint);
    }

    private void apply(TextPaint paint) {
        Typeface previous = paint.getTypeface();
        int previousStyle = previous == null ? Typeface.NORMAL : previous.getStyle();
        // Keep bold/italic requested by the surrounding text if the new face lacks them.
        int missing = previousStyle & ~typeface.getStyle();
        if ((missing & Typeface.BOLD) != 0) {
            paint.setFakeBoldText(true);
        }
        if ((missing & Typeface.ITALIC) != 0) {
            paint.setTextSkewX(-0.25f);
        }
        paint.setTypeface(typeface);
    }
}
