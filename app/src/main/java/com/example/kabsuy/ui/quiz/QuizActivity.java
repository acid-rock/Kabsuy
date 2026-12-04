package com.example.kabsuy.ui.quiz;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.kabsuy.R;
import com.example.kabsuy.ai.GeminiService;
import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.QuizAttempt;
import com.example.kabsuy.data.model.QuizQuestion;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.set.StudySetActivity;
import com.example.kabsuy.util.MathText;
import com.example.kabsuy.util.ResultCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * A fresh multiple-choice quiz each time: one question at a time, with feedback after each answer.
 * Only the final score is saved.
 */
public class QuizActivity extends BaseActivity {

    private static final int QUESTION_COUNT = 5;

    private final StudySetRepository repository = new StudySetRepository();
    private GeminiService gemini;
    private String setId;
    private StudySet set;

    private List<QuizQuestion> questions = new ArrayList<>();
    private int index;
    private int score;
    private boolean answered;

    private View progress;
    private TextView status;
    private View questionPanel;
    private View resultPanel;
    private TextView counterText;
    private LinearProgressIndicator questionProgress;
    private View feedbackPanel;
    private TextView questionText;
    private RadioGroup choiceGroup;
    private TextView feedbackText;
    private TextView explanationText;
    private MaterialButton actionButton;
    private TextView scoreText;
    private TextView scoreNote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_quiz, getString(R.string.feature_quiz), true);
        gemini = new GeminiService();
        setId = getIntent().getStringExtra(StudySetActivity.EXTRA_SET_ID);

        progress = findViewById(R.id.progress);
        status = findViewById(R.id.text_status);
        questionPanel = findViewById(R.id.panel_question);
        resultPanel = findViewById(R.id.panel_result);
        counterText = findViewById(R.id.text_counter);
        questionProgress = findViewById(R.id.progress_questions);
        feedbackPanel = findViewById(R.id.panel_feedback);
        questionText = findViewById(R.id.text_question);
        choiceGroup = findViewById(R.id.group_choices);
        feedbackText = findViewById(R.id.text_feedback);
        explanationText = findViewById(R.id.text_explanation);
        actionButton = findViewById(R.id.button_action);
        scoreText = findViewById(R.id.text_score);
        scoreNote = findViewById(R.id.text_score_note);

        actionButton.setOnClickListener(v -> onActionClicked());
        findViewById(R.id.button_new_quiz).setOnClickListener(v -> startQuiz());
        findViewById(R.id.button_done).setOnClickListener(v -> finish());

        setBusy(true, null);
        repository.getSet(setId, new ResultCallback<StudySet>() {
            @Override
            public void onSuccess(StudySet result) {
                if (isGone()) {
                    return;
                }
                set = result;
                setToolbarSubtitle(set.title);
                startQuiz();
            }

            @Override
            public void onError(String message) {
                if (isGone()) {
                    return;
                }
                setBusy(false, null);
                showError(message);
            }
        });
    }

    private void startQuiz() {
        if (set == null) {
            return;
        }
        questionPanel.setVisibility(View.GONE);
        resultPanel.setVisibility(View.GONE);
        setBusy(true, "Gemini is writing your quiz…");
        gemini.makeQuiz(set.notes, QUESTION_COUNT, new ResultCallback<List<QuizQuestion>>() {
            @Override
            public void onSuccess(List<QuizQuestion> result) {
                if (isGone()) {
                    return;
                }
                setBusy(false, null);
                if (result.isEmpty()) {
                    showError("Gemini didn't return usable questions. Please try again.");
                    showResultPanelForRetry();
                    return;
                }
                questions = result;
                index = 0;
                score = 0;
                questionPanel.setVisibility(View.VISIBLE);
                showQuestion();
            }

            @Override
            public void onError(String message) {
                if (isGone()) {
                    return;
                }
                setBusy(false, null);
                showError(message);
                showResultPanelForRetry();
            }
        });
    }

    private void showQuestion() {
        QuizQuestion question = questions.get(index);
        answered = false;
        counterText.setText("Question " + (index + 1) + " of " + questions.size());
        questionProgress.setMax(questions.size());
        questionProgress.setProgressCompat(index + 1, true);
        questionText.setText(MathText.plain(question.question));

        choiceGroup.clearCheck();
        choiceGroup.removeAllViews();
        for (int i = 0; i < question.choices.size(); i++) {
            choiceGroup.addView(makeChoice(i, MathText.plain(question.choices.get(i))));
        }

        feedbackPanel.setVisibility(View.GONE);
        explanationText.setVisibility(View.GONE);
        actionButton.setText(R.string.action_check_answer);
        ((ScrollView) findViewById(R.id.scroll_question)).scrollTo(0, 0);
    }

    private void onActionClicked() {
        if (questions.isEmpty()) {
            return;
        }
        if (!answered) {
            checkAnswer();
        } else if (index + 1 < questions.size()) {
            index++;
            showQuestion();
        } else {
            showResult();
        }
    }

    private void checkAnswer() {
        int checkedId = choiceGroup.getCheckedRadioButtonId();
        if (checkedId == View.NO_ID) {
            showError("Pick an answer first.");
            return;
        }
        QuizQuestion question = questions.get(index);
        int chosen = (int) choiceGroup.findViewById(checkedId).getTag();
        boolean correct = chosen == question.answerIndex;
        if (correct) {
            score++;
        }
        answered = true;

        // Lock the options; the right one turns green, a wrong pick turns red.
        for (int i = 0; i < choiceGroup.getChildCount(); i++) {
            View choice = choiceGroup.getChildAt(i);
            choice.setEnabled(false);
            int position = (int) choice.getTag();
            if (position == question.answerIndex) {
                choice.setBackgroundResource(R.drawable.bg_choice_correct);
            } else if (position == chosen) {
                choice.setBackgroundResource(R.drawable.bg_choice_wrong);
            }
        }
        feedbackPanel.setVisibility(View.VISIBLE);
        if (correct) {
            feedbackPanel.setBackgroundResource(R.drawable.bg_feedback_correct);
            feedbackText.setText("Correct!");
            feedbackText.setTextColor(ContextCompat.getColor(this, R.color.correct_green));
        } else {
            feedbackPanel.setBackgroundResource(R.drawable.bg_feedback_wrong);
            feedbackText.setText("Not quite. The correct answer is shown in green.");
            feedbackText.setTextColor(ContextCompat.getColor(this, R.color.wrong_red));
        }
        if (question.explanation != null && !question.explanation.trim().isEmpty()) {
            explanationText.setText(MathText.plain(question.explanation));
            explanationText.setVisibility(View.VISIBLE);
        }
        actionButton.setText(index + 1 < questions.size() ? "Next question" : "See my score");

        // Bring the feedback box into view; on long questions it starts below the fold.
        ScrollView scroll = findViewById(R.id.scroll_question);
        scroll.post(() -> scroll.smoothScrollTo(0, feedbackPanel.getBottom()));
    }

    /** One answer option, drawn as an outlined card that turns green when picked. */
    private RadioButton makeChoice(int position, String text) {
        RadioButton choice = new MaterialRadioButton(this);
        choice.setId(View.generateViewId());
        choice.setTag(position);
        choice.setText(text);
        choice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        choice.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        choice.setBackgroundResource(R.drawable.bg_choice);
        choice.setButtonTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_dynamic)));
        choice.setPadding(dp(8), dp(14), dp(16), dp(14));
        RadioGroup.LayoutParams params = new RadioGroup.LayoutParams(
                RadioGroup.LayoutParams.MATCH_PARENT, RadioGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        choice.setLayoutParams(params);
        return choice;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showResult() {
        questionPanel.setVisibility(View.GONE);
        resultPanel.setVisibility(View.VISIBLE);
        int total = questions.size();
        scoreText.setText("You got " + score + " out of " + total);
        scoreNote.setText(score == total ? "Perfect score. Great job!"
                : score * 2 >= total ? "Nice work. Review the ones you missed and try again."
                : "Keep going. Read the summary or flashcards, then take a new quiz.");
        repository.addQuizAttempt(setId, new QuizAttempt(score, total, new Date()), null);
    }

    /** After a failed generation, show the result panel so "Take a new quiz" can retry. */
    private void showResultPanelForRetry() {
        questionPanel.setVisibility(View.GONE);
        resultPanel.setVisibility(View.VISIBLE);
        scoreText.setText("No quiz yet");
        scoreNote.setText("Tap \"Take a new quiz\" to try again.");
    }

    private void setBusy(boolean busy, String message) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        status.setVisibility(busy && message != null ? View.VISIBLE : View.GONE);
        status.setText(message);
    }
}
