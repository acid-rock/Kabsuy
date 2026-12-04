package com.example.kabsuy.ai;

import java.util.Locale;

/**
 * Every instruction the app sends to Gemini, in one place so they're easy to tune.
 * The student's notes are wrapped in <notes> tags so Gemini can tell them apart from instructions.
 */
public final class Prompts {

    private Prompts() {
    }

    /**
     * For answers shown with Markdown (summary, tutor). The app draws anything between $$ signs as a
     * real formula (raised exponents, stacked fractions), so x^2 must never appear outside them.
     */
    private static final String MATH_IN_MARKDOWN =
            "- Write every formula, equation, exponent, or subscript as LaTeX between double dollar signs, "
                    + "inline in the sentence, for example $$x^{2} + 3x - 4 = 0$$, $$\\frac{a}{b}$$, "
                    + "$$6.02 \\times 10^{23}$$, or $$\\text{H}_2\\text{O}$$.\n"
                    + "- Never write ^ or _ outside $$ … $$, and never use a single $ for math.\n"
                    + "- Write amounts of money as \"PHP 50\" or \"50 pesos\", never with a $ sign.\n";

    /** For answers shown as plain text (notes, flashcards, quiz), where LaTeX can't be drawn. */
    private static final String MATH_IN_PLAIN_TEXT =
            "- Write exponents and subscripts with Unicode characters, never with ^ or _: "
                    + "x², 10⁻³, H₂O, CO₂, m/s². Use ×, ÷, ±, ≤, ≥, ≠, √, π, and ° directly. "
                    + "Do not use LaTeX or $ signs.\n";

    public static final String EXTRACT_NOTES =
            "You are helping a college student turn study material into review notes.\n"
                    + "Transcribe all of the study content in the attached file(s) as clean plain-text notes.\n"
                    + "- Keep every heading, definition, list, formula, date, and example.\n"
                    + "- Describe each diagram, chart, or table in one or two sentences.\n"
                    + "- Leave out page numbers, headers, footers, and anything that is not study content.\n"
                    + "- If the material is handwritten, read it carefully and fix obvious spelling mistakes.\n"
                    + "- Do not add information that isn't in the material.\n"
                    + MATH_IN_PLAIN_TEXT
                    + "Output plain text only, with no Markdown symbols such as #, *, or **.";

    public static String summary(String notes) {
        return "Write a review summary of the student's notes below, in Markdown.\n"
                + "- Start with a one-sentence overview.\n"
                + "- Then group the key points under short headings that start with \"## \".\n"
                + "- Write each key point as a bullet that starts with \"- \". Put key terms in **bold**.\n"
                + "- Keep it under 400 words. No title line, tables, or code blocks.\n"
                + MATH_IN_MARKDOWN
                + "- Base everything on the notes. Do not add outside facts.\n\n"
                + wrap(notes);
    }

    public static String flashcards(String notes, int count) {
        return String.format(Locale.US,
                "Create %d flashcards from the student's notes below.\n"
                        + "- \"front\": a short question or key term.\n"
                        + "- \"back\": the answer or definition, at most 2 sentences.\n"
                        + "- Cover the most important ideas, with no duplicates.\n"
                        + "- Use only facts from the notes. Plain text, no Markdown.\n"
                        + "%s\n%s",
                count, MATH_IN_PLAIN_TEXT, wrap(notes));
    }

    public static String quiz(String notes, int count) {
        return String.format(Locale.US,
                "Write %d multiple-choice questions that test understanding of the student's notes below.\n"
                        + "- Each question has exactly 4 \"choices\" and one correct answer.\n"
                        + "- \"answerIndex\" is the 0-based position of the correct choice (0, 1, 2, or 3).\n"
                        + "- Vary where the correct answer appears, and make the wrong choices believable.\n"
                        + "- \"explanation\" says in one sentence why the answer is correct.\n"
                        + "- Use only facts from the notes. Plain text, no Markdown.\n"
                        + "%s\n%s",
                count, MATH_IN_PLAIN_TEXT, wrap(notes));
    }

    public static String tutorSystemInstruction(String title, String notes) {
        return "You are Kabsuy, a friendly study tutor helping a college student review \"" + title + "\".\n"
                + "- Answer using the student's notes below.\n"
                + "- If the notes don't cover a question, say so, then give a brief general answer and label it "
                + "as coming from outside the notes.\n"
                + "- Keep answers under 150 words unless the student asks for more detail.\n"
                + "- You may use **bold** for key terms and \"- \" bullets for lists. "
                + "No headings, tables, or code blocks.\n"
                + MATH_IN_MARKDOWN
                + "- When it helps, end with one short question that checks the student's understanding.\n\n"
                + wrap(notes);
    }

    private static String wrap(String notes) {
        return "<notes>\n" + notes + "\n</notes>";
    }
}
