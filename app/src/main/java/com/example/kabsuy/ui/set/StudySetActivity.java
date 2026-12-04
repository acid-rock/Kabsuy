package com.example.kabsuy.ui.set;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.IdRes;
import androidx.annotation.StringRes;

import com.example.kabsuy.R;
import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.StudySetAdapter;
import com.example.kabsuy.ui.flashcards.FlashcardsActivity;
import com.example.kabsuy.ui.quiz.QuizActivity;
import com.example.kabsuy.ui.summary.SummaryActivity;
import com.example.kabsuy.ui.tutor.TutorChatActivity;
import com.example.kabsuy.util.ResultCallback;
import com.google.android.material.button.MaterialButton;

/** One study set: its notes and the four review features. */
public class StudySetActivity extends BaseActivity {

    /** Every feature screen receives the set's Firestore ID under this key. */
    public static final String EXTRA_SET_ID = "com.example.kabsuy.SET_ID";
    private static final int COLLAPSED_LINES = 8;

    private final StudySetRepository repository = new StudySetRepository();
    private String setId;
    private TextView titleText;
    private TextView tagText;
    private TextView dateText;
    private TextView notesText;
    private MaterialButton toggleNotes;
    private View progress;
    private boolean notesExpanded;

    public static Intent newIntent(Context context, String setId) {
        return new Intent(context, StudySetActivity.class).putExtra(EXTRA_SET_ID, setId);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_study_set, "", true);
        setId = getIntent().getStringExtra(EXTRA_SET_ID);
        if (setId == null) {
            finish();
            return;
        }

        titleText = findViewById(R.id.text_title);
        tagText = findViewById(R.id.text_tag);
        dateText = findViewById(R.id.text_date);
        notesText = findViewById(R.id.text_notes);
        toggleNotes = findViewById(R.id.button_toggle_notes);
        progress = findViewById(R.id.progress);

        bindTile(R.id.tile_summary, R.drawable.ic_article, R.string.feature_summary, R.string.feature_summary_desc);
        bindTile(R.id.tile_flashcards, R.drawable.ic_cards, R.string.feature_flashcards, R.string.feature_flashcards_desc);
        bindTile(R.id.tile_quiz, R.drawable.ic_checklist, R.string.feature_quiz, R.string.feature_quiz_desc);
        bindTile(R.id.tile_tutor, R.drawable.ic_chat, R.string.feature_tutor, R.string.feature_tutor_desc);

        findViewById(R.id.button_summary).setOnClickListener(v -> open(SummaryActivity.class));
        findViewById(R.id.button_flashcards).setOnClickListener(v -> open(FlashcardsActivity.class));
        findViewById(R.id.button_quiz).setOnClickListener(v -> open(QuizActivity.class));
        findViewById(R.id.button_tutor).setOnClickListener(v -> open(TutorChatActivity.class));
        toggleNotes.setOnClickListener(v -> {
            notesExpanded = !notesExpanded;
            notesText.setMaxLines(notesExpanded ? Integer.MAX_VALUE : COLLAPSED_LINES);
            toggleNotes.setText(notesExpanded ? R.string.action_show_less : R.string.action_show_all_notes);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        repository.getSet(setId, new ResultCallback<StudySet>() {
            @Override
            public void onSuccess(StudySet set) {
                if (isGone()) {
                    return;
                }
                progress.setVisibility(View.GONE);
                titleText.setText(set.title);
                tagText.setText(StudySetAdapter.sourceLabel(StudySetActivity.this, set));
                dateText.setText(StudySetAdapter.dateLabel(set));
                notesText.setText(set.notes);
            }

            @Override
            public void onError(String message) {
                if (isGone()) {
                    return;
                }
                progress.setVisibility(View.GONE);
                showError(message);
            }
        });
    }

    private void bindTile(@IdRes int tileId, @DrawableRes int icon, @StringRes int title, @StringRes int description) {
        View tile = findViewById(tileId);
        ((ImageView) tile.findViewById(R.id.tile_icon)).setImageResource(icon);
        ((TextView) tile.findViewById(R.id.tile_title)).setText(title);
        ((TextView) tile.findViewById(R.id.tile_desc)).setText(description);
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen).putExtra(EXTRA_SET_ID, setId));
    }
}
