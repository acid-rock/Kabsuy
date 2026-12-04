package com.example.kabsuy.ui.summary;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.kabsuy.R;
import com.example.kabsuy.ai.GeminiService;
import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.set.StudySetActivity;
import com.example.kabsuy.util.ResultCallback;
import com.example.kabsuy.util.RichText;
import com.google.android.material.button.MaterialButton;

/** Shows the AI summary. It's saved after the first time, so reopening costs no AI call. */
public class SummaryActivity extends BaseActivity {

    private final StudySetRepository repository = new StudySetRepository();
    private GeminiService gemini;
    private String setId;
    private StudySet set;

    private View progress;
    private TextView status;
    private TextView summaryText;
    private View summaryCard;
    private View disclaimer;
    private RichText richText;
    private MaterialButton regenerateButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_summary, getString(R.string.feature_summary), true);
        gemini = new GeminiService();
        setId = getIntent().getStringExtra(StudySetActivity.EXTRA_SET_ID);

        progress = findViewById(R.id.progress);
        status = findViewById(R.id.text_status);
        summaryText = findViewById(R.id.text_summary);
        summaryCard = findViewById(R.id.card_summary);
        disclaimer = findViewById(R.id.text_disclaimer);
        richText = new RichText(this, summaryText.getTextSize());
        regenerateButton = findViewById(R.id.button_regenerate);
        regenerateButton.setOnClickListener(v -> generate());

        load();
    }

    private void load() {
        setBusy(true, null);
        repository.getSet(setId, new ResultCallback<StudySet>() {
            @Override
            public void onSuccess(StudySet result) {
                if (isGone()) {
                    return;
                }
                set = result;
                setToolbarSubtitle(set.title);
                if (set.summary != null && !set.summary.trim().isEmpty()) {
                    showSummary(set.summary);
                    setBusy(false, null);
                } else {
                    generate();
                }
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

    private void generate() {
        if (set == null) {
            return;
        }
        setBusy(true, "Gemini is summarizing your notes…");
        gemini.summarize(set.notes, new ResultCallback<String>() {
            @Override
            public void onSuccess(String summary) {
                if (isGone()) {
                    return;
                }
                set.summary = summary;
                showSummary(summary);
                setBusy(false, null);
                repository.saveSummary(setId, summary, null);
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

    /** Markdown with headings, bullets and math drawn as real formulas. */
    private void showSummary(String summary) {
        richText.show(summaryText, summary);
        summaryCard.setVisibility(View.VISIBLE);
        disclaimer.setVisibility(View.VISIBLE);
    }

    private void setBusy(boolean busy, String message) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        status.setVisibility(busy && message != null ? View.VISIBLE : View.GONE);
        status.setText(message);
        regenerateButton.setEnabled(!busy && set != null);
    }
}
