package com.example.kabsuy.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.kabsuy.R;

import org.commonmark.node.Heading;
import org.commonmark.node.StrongEmphasis;

import io.noties.markwon.AbstractMarkwonPlugin;
import io.noties.markwon.Markwon;
import io.noties.markwon.MarkwonSpansFactory;
import io.noties.markwon.SoftBreakAddsNewLinePlugin;
import io.noties.markwon.core.MarkwonTheme;
import io.noties.markwon.ext.latex.JLatexMathPlugin;
import io.noties.markwon.inlineparser.MarkwonInlineParserPlugin;
import ru.noties.jlatexmath.JLatexMathDrawable;

/**
 * Shows the AI's Markdown in a TextView: green headings, bullets, bold, and math drawn as real
 * formulas (x² with a raised 2, fractions stacked, √ with a bar) instead of "x^2".
 * Gemini is asked to put math between $$ signs; {@link MathText#forMarkdown} handles the rest.
 */
public final class RichText {

    private final Markwon markwon;

    /** @param textSizePx the TextView's text size, so formulas match the words around them */
    public RichText(@NonNull Context context, float textSizePx) {
        @ColorInt int bodyColor = ContextCompat.getColor(context, R.color.text_body);
        @ColorInt int strongColor = ContextCompat.getColor(context, R.color.text_primary);
        @ColorInt int headingColor = ContextCompat.getColor(context, R.color.accent_text);
        @ColorInt int bulletColor = ContextCompat.getColor(context, R.color.link_text);
        @ColorInt int codeBackground = ContextCompat.getColor(context, R.color.tag_bg);
        float density = context.getResources().getDisplayMetrics().density;

        markwon = Markwon.builder(context)
                // Needed for formulas inside a sentence.
                .usePlugin(MarkwonInlineParserPlugin.create())
                .usePlugin(JLatexMathPlugin.create(textSizePx, textSizePx * 1.15f, builder -> {
                    builder.inlinesEnabled(true);
                    builder.theme()
                            .textColor(bodyColor)
                            .blockHorizontalAlignment(JLatexMathDrawable.ALIGN_LEFT);
                    // If a formula can't be drawn, show it as readable text instead of a blank.
                    builder.errorHandler((latex, error) ->
                            new TextDrawable(MathText.latexToUnicode(latex), textSizePx, bodyColor));
                }))
                // A single line break in the AI's text starts a new line, as the AI intended.
                .usePlugin(SoftBreakAddsNewLinePlugin.create())
                .usePlugin(new AbstractMarkwonPlugin() {
                    @Override
                    public void configureTheme(@NonNull MarkwonTheme.Builder builder) {
                        builder.headingBreakHeight(0)
                                .headingTypeface(Typeface.create("sans-serif", Typeface.BOLD))
                                .headingTextSizeMultipliers(new float[]{1.3f, 1.18f, 1.08f, 1f, 1f, 1f})
                                .listItemColor(bulletColor)
                                .bulletWidth(Math.round(6 * density))
                                .blockMargin(Math.round(20 * density))
                                .codeBackgroundColor(codeBackground)
                                .linkColor(bulletColor);
                    }

                    @Override
                    public void configureSpansFactory(@NonNull MarkwonSpansFactory.Builder builder) {
                        builder.appendFactory(Heading.class,
                                (configuration, props) -> new ForegroundColorSpan(headingColor));
                        builder.appendFactory(StrongEmphasis.class,
                                (configuration, props) -> new ForegroundColorSpan(strongColor));
                    }
                })
                .build();
    }

    /** Renders {@code markdown} into {@code view}; formulas appear as soon as they're drawn. */
    public void show(@NonNull TextView view, @Nullable String markdown) {
        markwon.setMarkdown(view, MathText.forMarkdown(markdown));
    }

    /** One line of text as a Drawable: the fallback for a formula that failed to draw. */
    private static final class TextDrawable extends Drawable {
        private final String text;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        TextDrawable(String text, float textSizePx, @ColorInt int color) {
            this.text = text;
            paint.setTextSize(textSizePx);
            paint.setColor(color);
            Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
            setBounds(0, 0, Math.round(paint.measureText(text)), metrics.descent - metrics.ascent);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            canvas.drawText(text, getBounds().left, getBounds().top - paint.getFontMetricsInt().ascent, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
