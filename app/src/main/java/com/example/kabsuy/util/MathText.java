package com.example.kabsuy.util;

import androidx.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cleans up math in the AI's answers.
 *
 * <ul>
 *   <li>{@link #forMarkdown}: before Markwon draws a summary or a chat reply. Every way Gemini may
 *       write a formula (\( \), \[ \], $…$) becomes the $$…$$ that the LaTeX plugin draws, and any
 *       leftover x^2 or H_2O outside a formula becomes x² or H₂O.</li>
 *   <li>{@link #plain}: for places that show plain text (flashcards, quiz). Simple LaTeX becomes
 *       Unicode, e.g. $x^{2} \times 10^{-3}$ becomes x² × 10⁻³.</li>
 * </ul>
 */
public final class MathText {

    private MathText() {
    }

    /** $$…$$, the only delimiter Markwon's LaTeX plugin reads. */
    private static final Pattern DOUBLE_DOLLAR = Pattern.compile("\\$\\$([\\s\\S]+?)\\$\\$");
    private static final Pattern DISPLAY_BRACKETS = Pattern.compile("\\\\\\[([\\s\\S]+?)\\\\\\]");
    private static final Pattern INLINE_PARENS = Pattern.compile("\\\\\\(([\\s\\S]+?)\\\\\\)");
    /**
     * $x^2$ with a single dollar sign. As in Pandoc, the opening $ must be followed by a non-space
     * and the closing $ preceded by one and not followed by a digit, so "$5 and $10" is left alone.
     */
    private static final Pattern SINGLE_DOLLAR =
            Pattern.compile("(?<![\\\\$\\w])\\$(?=\\S)([^$\\n]*?[^\\s\\\\])\\$(?![$\\d])");

    private static final Pattern SUPER_BRACES = Pattern.compile("\\^\\{([^{}]+)\\}");
    private static final Pattern SUPER_PARENS = Pattern.compile("\\^\\(([^()]+)\\)");
    private static final Pattern SUPER_SIMPLE = Pattern.compile("\\^([-+−]?\\d+|[ni](?![A-Za-z])|°)");
    /** ^\circ or ^{\circ}: the degree sign. */
    private static final Pattern SUPER_DEGREE = Pattern.compile("\\^\\{?\\\\circ\\}?");
    private static final Pattern SUB_BRACES = Pattern.compile("(?<=[A-Za-z0-9)\\]])_\\{([^{}]+)\\}");
    private static final Pattern SUB_SIMPLE = Pattern.compile("(?<=[A-Za-z)\\]])_(\\d+)");

    private static final String SUPER_FROM = "0123456789+-−=()ni°";
    private static final String SUPER_TO = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁻⁼⁽⁾ⁿⁱ°";
    private static final String SUB_FROM = "0123456789+-−=()";
    private static final String SUB_TO = "₀₁₂₃₄₅₆₇₈₉₊₋₋₌₍₎";

    // ------------------------------------------------------------------ Markdown (summary, tutor)

    /** Gets Gemini's Markdown ready for {@link RichText}. */
    public static String forMarkdown(@Nullable String text) {
        if (text == null) {
            return "";
        }
        String result = text.replace("\r\n", "\n");
        // \[ … \] and \( … \) → $$ … $$ (kept on one line so a list item isn't split)
        result = replaceAll(DISPLAY_BRACKETS, result, m -> "$$" + oneLine(m.group(1)) + "$$");
        result = replaceAll(INLINE_PARENS, result, m -> "$$" + oneLine(m.group(1)) + "$$");

        // $ … $ → $$ … $$, outside the formulas that already use $$
        result = outsideFormulas(result, part -> replaceAll(SINGLE_DOLLAR, part,
                m -> "$$" + m.group(1) + "$$"));
        // x^2 written without any $ → x²
        return outsideFormulas(result, MathText::scripts);
    }

    // ------------------------------------------------------------------ plain text (flashcards, quiz)

    /** Turns simple math into Unicode for a plain TextView. Text without math comes back unchanged. */
    public static String plain(@Nullable String text) {
        if (text == null) {
            return "";
        }
        String result = text;
        result = replaceAll(DOUBLE_DOLLAR, result, m -> latexToUnicode(m.group(1)));
        result = replaceAll(DISPLAY_BRACKETS, result, m -> latexToUnicode(m.group(1)));
        result = replaceAll(INLINE_PARENS, result, m -> latexToUnicode(m.group(1)));
        result = replaceAll(SINGLE_DOLLAR, result, m -> latexToUnicode(m.group(1)));
        result = scripts(result);
        // Programmer-style operators between terms: A != C → A ≠ C
        return result.replaceAll("(?<=[\\w)\\s])!=(?=[\\s\\w(])", "≠")
                .replaceAll("(?<=[\\w)\\s])>=(?=[\\s\\w(])", "≥")
                .replaceAll("(?<=[\\w)\\s])<=(?=[\\s\\w(])", "≤")
                .replace("+/-", "±");
    }

    /** Best-effort LaTeX → Unicode for short formulas: \frac{a}{b} → a/b, \times → ×, x^{2} → x². */
    public static String latexToUnicode(String latex) {
        String s = latex.trim();
        s = s.replaceAll("\\\\(?:text|mathrm|mathbf|mathit|operatorname)\\{([^{}]*)\\}", "$1");
        s = s.replaceAll("\\\\left|\\\\right", "");
        s = s.replaceAll("\\\\[,;:! ]", " ");
        // \frac{a}{b}: a/b, with parentheses when a part has more than one term
        Pattern frac = Pattern.compile("\\\\[dt]?frac\\{([^{}]*)\\}\\{([^{}]*)\\}");
        s = replaceAll(frac, s, m -> wrapIfLong(m.group(1)) + "/" + wrapIfLong(m.group(2)));
        s = replaceAll(Pattern.compile("\\\\sqrt\\{([^{}]*)\\}"), s, m -> "√" + wrapIfLong(m.group(1)));
        String[][] symbols = {
                {"\\times", "×"}, {"\\cdot", "·"}, {"\\div", "÷"}, {"\\pm", "±"}, {"\\mp", "∓"},
                {"\\leq", "≤"}, {"\\geq", "≥"}, {"\\le", "≤"}, {"\\ge", "≥"}, {"\\neq", "≠"},
                {"\\approx", "≈"}, {"\\equiv", "≡"}, {"\\propto", "∝"}, {"\\infty", "∞"},
                {"\\rightarrow", "→"}, {"\\leftarrow", "←"}, {"\\Rightarrow", "⇒"},
                {"\\leftrightarrow", "↔"}, {"\\rightleftharpoons", "⇌"}, {"\\to", "→"},
                {"\\degree", "°"}, {"\\circ", "°"}, {"\\%", "%"}, {"\\$", "$"},
                {"\\sum", "Σ"}, {"\\int", "∫"}, {"\\partial", "∂"}, {"\\nabla", "∇"},
                {"\\Delta", "Δ"}, {"\\Sigma", "Σ"}, {"\\Omega", "Ω"}, {"\\Pi", "Π"}, {"\\Theta", "Θ"},
                {"\\alpha", "α"}, {"\\beta", "β"}, {"\\gamma", "γ"}, {"\\delta", "δ"},
                {"\\epsilon", "ε"}, {"\\varepsilon", "ε"}, {"\\theta", "θ"}, {"\\lambda", "λ"},
                {"\\mu", "μ"}, {"\\pi", "π"}, {"\\rho", "ρ"}, {"\\sigma", "σ"}, {"\\tau", "τ"},
                {"\\phi", "φ"}, {"\\varphi", "φ"}, {"\\omega", "ω"},
        };
        for (String[] pair : symbols) {
            // Only whole command names: \to must not eat the start of \top.
            s = s.replaceAll(Pattern.quote(pair[0]) + "(?![A-Za-z])", Matcher.quoteReplacement(pair[1]));
        }
        s = scripts(s);
        // Braces that were only grouping: {x} → x
        s = s.replaceAll("[{}]", "");
        return s.replaceAll(" {2,}", " ");
    }

    // ------------------------------------------------------------------ helpers

    /** x^2 → x², x^{-3} → x⁻³, H_2O → H₂O. Leaves a script alone if a character has no Unicode form. */
    static String scripts(String text) {
        String s = SUPER_DEGREE.matcher(text).replaceAll("°");
        s = replaceAll(SUPER_BRACES, s, m -> toScript(m.group(1), SUPER_FROM, SUPER_TO, m.group()));
        s = replaceAll(SUPER_PARENS, s, m -> toScript(m.group(1), SUPER_FROM, SUPER_TO, m.group()));
        s = replaceAll(SUPER_SIMPLE, s, m -> toScript(m.group(1), SUPER_FROM, SUPER_TO, m.group()));
        s = replaceAll(SUB_BRACES, s, m -> toScript(m.group(1), SUB_FROM, SUB_TO, m.group()));
        s = replaceAll(SUB_SIMPLE, s, m -> toScript(m.group(1), SUB_FROM, SUB_TO, m.group()));
        return s;
    }

    private static String toScript(String value, String from, String to, String fallback) {
        StringBuilder out = new StringBuilder();
        for (char c : value.trim().toCharArray()) {
            int index = from.indexOf(c);
            if (index < 0) {
                return fallback;
            }
            out.append(to.charAt(index));
        }
        return out.toString();
    }

    private static String wrapIfLong(String part) {
        String p = part.trim();
        return p.matches("[\\w.^{}\\\\]+") ? p : "(" + p + ")";
    }

    private static String oneLine(String latex) {
        return latex.trim().replaceAll("\\s*\\n\\s*", " ");
    }

    private interface Replacer {
        String replace(Matcher match);
    }

    private static String replaceAll(Pattern pattern, String text, Replacer replacer) {
        Matcher m = pattern.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(replacer.replace(m)));
        }
        m.appendTail(out);
        return out.toString();
    }

    private interface Transform {
        String apply(String part);
    }

    /** Applies {@code transform} only to the text between $$…$$ formulas. */
    private static String outsideFormulas(String text, Transform transform) {
        Matcher m = DOUBLE_DOLLAR.matcher(text);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (m.find()) {
            out.append(transform.apply(text.substring(last, m.start())));
            out.append(m.group());
            last = m.end();
        }
        out.append(transform.apply(text.substring(last)));
        return out.toString();
    }
}
