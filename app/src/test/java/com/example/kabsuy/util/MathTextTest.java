package com.example.kabsuy.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Runs on the computer (no emulator): the math cleanup used by the summary, chat, flashcards and quiz. */
public class MathTextTest {

    @Test
    public void markdown_convertsEveryDelimiterToDoubleDollar() {
        assertEquals("Area is $$\\pi r^2$$.", MathText.forMarkdown("Area is $\\pi r^2$."));
        assertEquals("Area is $$\\pi r^2$$.", MathText.forMarkdown("Area is \\(\\pi r^2\\)."));
        assertEquals("$$a^2 + b^2 = c^2$$", MathText.forMarkdown("\\[\na^2 + b^2 = c^2\n\\]"));
        // Already right: left alone, including the ^ inside the formula.
        assertEquals("- $$x^{2}$$ grows", MathText.forMarkdown("- $$x^{2}$$ grows"));
    }

    @Test
    public void markdown_fixesStrayCaretsOutsideFormulas() {
        assertEquals("x² and H₂O, $$y^3$$", MathText.forMarkdown("x^2 and H_2O, $$y^3$$"));
        assertEquals("10⁻³ m", MathText.forMarkdown("10^-3 m"));
        assertEquals("10⁻³ m", MathText.forMarkdown("10^{-3} m"));
    }

    @Test
    public void markdown_leavesMoneyAndMarkdownAlone() {
        assertEquals("It costs $5 and $10.", MathText.forMarkdown("It costs $5 and $10."));
        assertEquals("## Key terms\n- **Mitosis**: cell division",
                MathText.forMarkdown("## Key terms\n- **Mitosis**: cell division"));
        assertEquals("snake_case stays", MathText.forMarkdown("snake_case stays"));
    }

    @Test
    public void plain_turnsSimpleLatexIntoUnicode() {
        assertEquals("x² × 10⁻³", MathText.plain("$x^{2} \\times 10^{-3}$"));
        assertEquals("CO₂ and H₂O", MathText.plain("CO_2 and H_{2}O"));
        assertEquals("a/b + (x+1)/2", MathText.plain("$$\\frac{a}{b} + \\frac{x+1}{2}$$"));
        assertEquals("90°", MathText.plain("$90^\\circ$"));
        assertEquals("√x ≤ π", MathText.plain("\\(\\sqrt{x} \\leq \\pi\\)"));
        assertEquals("No math here.", MathText.plain("No math here."));
        assertEquals("Ax² + Cy² = 0, A ≠ C, x ≥ 2, y ≤ 3, ±1",
                MathText.plain("Ax^2 + Cy^2 = 0, A != C, x >= 2, y <= 3, +/-1"));
        assertEquals("Wow! = great", MathText.plain("Wow! = great"));
    }
}
