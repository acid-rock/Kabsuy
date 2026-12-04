package com.example.kabsuy.ui.flashcards;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.viewpager2.widget.ViewPager2;

import com.example.kabsuy.R;
import com.example.kabsuy.ai.GeminiService;
import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.Flashcard;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.set.StudySetActivity;
import com.example.kabsuy.util.ResultCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

/** Swipeable flip cards. Saved after the first time, so reopening costs no AI call. */
public class FlashcardsActivity extends BaseActivity {

    private static final int CARD_COUNT = 12;

    private final StudySetRepository repository = new StudySetRepository();
    private GeminiService gemini;
    private String setId;
    private StudySet set;

    private View progress;
    private TextView status;
    private TextView counter;
    private LinearProgressIndicator cardsProgress;
    private ViewPager2 pager;
    private MaterialButton regenerateButton;
    private final FlashcardAdapter adapter = new FlashcardAdapter();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_flashcards, getString(R.string.feature_flashcards), true);
        gemini = new GeminiService();
        setId = getIntent().getStringExtra(StudySetActivity.EXTRA_SET_ID);

        progress = findViewById(R.id.progress);
        status = findViewById(R.id.text_status);
        counter = findViewById(R.id.text_counter);
        cardsProgress = findViewById(R.id.progress_cards);
        pager = findViewById(R.id.pager);
        regenerateButton = findViewById(R.id.button_regenerate);

        pager.setAdapter(adapter);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateCounter();
            }
        });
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
                if (set.flashcards != null && !set.flashcards.isEmpty()) {
                    show(set.flashcards);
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
        setBusy(true, "Gemini is writing your flashcards…");
        gemini.makeFlashcards(set.notes, CARD_COUNT, new ResultCallback<List<Flashcard>>() {
            @Override
            public void onSuccess(List<Flashcard> cards) {
                if (isGone()) {
                    return;
                }
                setBusy(false, null);
                if (cards.isEmpty()) {
                    showError("Gemini didn't return any flashcards. Tap Regenerate to try again.");
                    return;
                }
                set.flashcards = cards;
                show(cards);
                repository.saveFlashcards(setId, cards, null);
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

    private void show(List<Flashcard> cards) {
        adapter.setCards(cards);
        pager.setCurrentItem(0, false);
        updateCounter();
    }

    private void updateCounter() {
        int total = adapter.getItemCount();
        counter.setText(total == 0 ? "" : (pager.getCurrentItem() + 1) + " / " + total);
        cardsProgress.setMax(Math.max(total, 1));
        cardsProgress.setProgressCompat(total == 0 ? 0 : pager.getCurrentItem() + 1, true);
    }

    private void setBusy(boolean busy, String message) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        status.setVisibility(busy && message != null ? View.VISIBLE : View.GONE);
        status.setText(message);
        regenerateButton.setEnabled(!busy && set != null);
    }
}
