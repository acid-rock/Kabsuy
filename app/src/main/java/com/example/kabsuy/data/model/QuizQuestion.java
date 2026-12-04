package com.example.kabsuy.data.model;

import java.util.List;

/** One multiple-choice question, parsed by Gson from Gemini's JSON. Not stored in Firestore. */
public class QuizQuestion {

    public String question;
    public List<String> choices;
    /** Index (0-3) of the correct entry in {@link #choices}. */
    public int answerIndex;
    public String explanation;

    public QuizQuestion() {
    }

    /** Gemini follows the schema, but the app still checks before showing a question. */
    public boolean isValid() {
        return question != null && !question.trim().isEmpty()
                && choices != null && choices.size() >= 2
                && answerIndex >= 0 && answerIndex < choices.size();
    }
}
