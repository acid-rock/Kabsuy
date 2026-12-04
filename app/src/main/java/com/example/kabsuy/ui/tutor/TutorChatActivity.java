package com.example.kabsuy.ui.tutor;

import android.os.Bundle;
import android.view.View;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.kabsuy.R;
import com.example.kabsuy.ai.GeminiService;
import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.ChatMessage;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.set.StudySetActivity;
import com.example.kabsuy.util.ResultCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Chat with a tutor that knows this set's notes. Each question and answer is saved as a pair
 * after the answer arrives, so the saved history always alternates student / tutor.
 */
public class TutorChatActivity extends BaseActivity {

    private final StudySetRepository repository = new StudySetRepository();
    private final ChatAdapter adapter = new ChatAdapter();
    private GeminiService gemini;
    private GeminiService.TutorChat chat;
    private String setId;

    private RecyclerView list;
    private View progress;
    private TextInputEditText input;
    private MaterialButton sendButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_tutor_chat, getString(R.string.feature_tutor), true);
        gemini = new GeminiService();
        setId = getIntent().getStringExtra(StudySetActivity.EXTRA_SET_ID);

        list = findViewById(R.id.list_messages);
        progress = findViewById(R.id.progress);
        input = findViewById(R.id.input_message);
        sendButton = findViewById(R.id.button_send);

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        list.setLayoutManager(layoutManager);
        list.setAdapter(adapter);
        sendButton.setOnClickListener(v -> send());

        setBusy(true);
        loadSetAndHistory();
    }

    private void loadSetAndHistory() {
        repository.getSet(setId, new ResultCallback<StudySet>() {
            @Override
            public void onSuccess(StudySet set) {
                if (isGone()) {
                    return;
                }
                setToolbarSubtitle(set.title);
                repository.loadMessages(setId, new ResultCallback<List<ChatMessage>>() {
                    @Override
                    public void onSuccess(List<ChatMessage> history) {
                        if (isGone()) {
                            return;
                        }
                        startChat(set, history);
                    }

                    @Override
                    public void onError(String message) {
                        if (isGone()) {
                            return;
                        }
                        showError("Couldn't load earlier messages: " + message);
                        startChat(set, Collections.emptyList());
                    }
                });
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

    private void startChat(StudySet set, List<ChatMessage> history) {
        chat = gemini.startTutorChat(set.title, set.notes, history);
        adapter.setMessages(history);
        if (history.isEmpty()) {
            // A local greeting only: it isn't saved or sent to Gemini.
            adapter.add(new ChatMessage(ChatMessage.ROLE_MODEL,
                    "Hi! I've read your notes on \"" + set.title + "\". Ask me anything about them.",
                    new Date()));
        }
        scrollToBottom();
        setBusy(false);
    }

    private void send() {
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty() || chat == null) {
            return;
        }
        input.setText("");
        ChatMessage question = new ChatMessage(ChatMessage.ROLE_USER, text, new Date());
        adapter.add(question);
        scrollToBottom();
        setBusy(true);

        chat.send(text, new ResultCallback<String>() {
            @Override
            public void onSuccess(String reply) {
                if (isGone()) {
                    return;
                }
                ChatMessage answer = new ChatMessage(ChatMessage.ROLE_MODEL, reply, new Date());
                adapter.add(answer);
                scrollToBottom();
                setBusy(false);
                repository.addMessage(setId, question, null);
                repository.addMessage(setId, answer, null);
            }

            @Override
            public void onError(String message) {
                if (isGone()) {
                    return;
                }
                setBusy(false);
                adapter.removeLast();  // the unanswered question goes back into the input box
                input.setText(text);
                showError(message);
            }
        });
    }

    private void scrollToBottom() {
        if (adapter.getItemCount() > 0) {
            list.scrollToPosition(adapter.getItemCount() - 1);
        }
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        sendButton.setEnabled(!busy);
    }
}
