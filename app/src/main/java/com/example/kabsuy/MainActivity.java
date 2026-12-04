package com.example.kabsuy;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.StudySetAdapter;
import com.example.kabsuy.ui.auth.GoogleSignInHelper;
import com.example.kabsuy.ui.auth.LoginActivity;
import com.example.kabsuy.ui.create.NewStudySetActivity;
import com.example.kabsuy.ui.set.StudySetActivity;
import com.example.kabsuy.util.CustomTypefaceSpan;
import com.example.kabsuy.util.ResultCallback;
import com.example.kabsuy.util.ThemePrefs;
import com.example.kabsuy.util.UserNames;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

/** Home screen: greeting, the light/dark toggle, the account menu and the user's study sets. */
public class MainActivity extends BaseActivity {

    private final StudySetRepository repository = new StudySetRepository();
    private StudySetAdapter adapter;
    private ListenerRegistration setsListener;
    private View emptyCard;
    private View progress;
    private TextView setsSummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            goToLogin();
            return;
        }
        setUpScreen(R.layout.activity_main, null, false);

        emptyCard = findViewById(R.id.text_empty);
        progress = findViewById(R.id.progress);
        setsSummary = findViewById(R.id.text_sets_summary);

        setUpTopBar(user);
        setUpGreeting(user);

        adapter = new StudySetAdapter(
                set -> startActivity(StudySetActivity.newIntent(this, set.id)),
                this::confirmDelete);
        RecyclerView list = findViewById(R.id.list_sets);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        findViewById(R.id.fab_new_set).setOnClickListener(
                v -> startActivity(new Intent(this, NewStudySetActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (adapter == null) {
            return; // not signed in; onCreate already redirected
        }
        setsListener = repository.listenToSets(new ResultCallback<List<StudySet>>() {
            @Override
            public void onSuccess(List<StudySet> sets) {
                progress.setVisibility(View.GONE);
                adapter.submitList(sets);
                emptyCard.setVisibility(sets.isEmpty() ? View.VISIBLE : View.GONE);
                showSetsSummary(sets.size());
            }

            @Override
            public void onError(String message) {
                progress.setVisibility(View.GONE);
                showError(message);
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (setsListener != null) {
            setsListener.remove();
            setsListener = null;
        }
    }

    // ---------------------------------------------------------------- top bar

    private void setUpTopBar(FirebaseUser user) {
        String name = UserNames.fullName(user);
        TextView profileName = findViewById(R.id.text_profile_name);
        TextView profileEmail = findViewById(R.id.text_profile_email);
        profileName.setText(name != null ? name : UserNames.firstName(user));
        profileEmail.setText(user.getEmail());

        boolean dark = ThemePrefs.isDark(this);
        ImageButton themeToggle = findViewById(R.id.button_theme);
        themeToggle.setImageResource(dark ? R.drawable.ic_sun : R.drawable.ic_moon);
        themeToggle.setContentDescription(getString(
                dark ? R.string.cd_switch_to_light : R.string.cd_switch_to_dark));
        themeToggle.setOnClickListener(v -> ThemePrefs.toggle(this));

        findViewById(R.id.button_profile).setOnClickListener(v -> showProfileMenu(v, user));
    }

    private void showProfileMenu(View anchor, FirebaseUser user) {
        View popup = getLayoutInflater().inflate(R.layout.popup_profile, null);
        String name = UserNames.fullName(user);
        ((TextView) popup.findViewById(R.id.popup_name)).setText(
                name != null ? name : UserNames.firstName(user));
        ((TextView) popup.findViewById(R.id.popup_email)).setText(user.getEmail());

        // Fixed width: the full-width divider inside would otherwise stretch a wrap_content popup.
        PopupWindow window = new PopupWindow(popup, dp(240), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        window.setBackgroundDrawable(ContextCompat.getDrawable(this, R.drawable.bg_popup));
        window.setElevation(dp(8));

        popup.findViewById(R.id.popup_sign_out).setOnClickListener(v -> {
            window.dismiss();
            signOut();
        });

        window.showAsDropDown(anchor, 0, dp(4), Gravity.END);
    }

    private void signOut() {
        FirebaseAuth.getInstance().signOut();
        // Also forget the Google account, so the next "Continue with Google" shows the chooser.
        GoogleSignInHelper.signOut(this);
        goToLogin();
    }

    // ---------------------------------------------------------------- header

    /** "Hello there, Juan!" with the name in a script font, as on Kabsupanion. */
    private void setUpGreeting(FirebaseUser user) {
        String first = UserNames.firstName(user);
        if (first == null) {
            first = getString(R.string.greeting_fallback_name);
        }
        SpannableStringBuilder text = new SpannableStringBuilder(getString(R.string.greeting_prefix));
        int start = text.length();
        text.append(first).append(getString(R.string.greeting_suffix));
        int end = text.length();
        text.setSpan(new CustomTypefaceSpan(Typeface.create("cursive", Typeface.BOLD)),
                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new AbsoluteSizeSpan(34, true), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.accent_text)),
                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) findViewById(R.id.text_greeting)).setText(text);
    }

    /** "You have 3 study sets. …" with the number in bold green. */
    private void showSetsSummary(int count) {
        if (count == 0) {
            setsSummary.setText(R.string.sets_summary_none);
            return;
        }
        String number = String.valueOf(count);
        String message = getResources().getQuantityString(R.plurals.sets_summary, count, count);
        SpannableStringBuilder text = new SpannableStringBuilder(message);
        int start = message.indexOf(number);
        if (start >= 0) {
            int end = start + number.length();
            text.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.accent_text)),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        setsSummary.setText(text);
    }

    // ---------------------------------------------------------------- actions

    private void confirmDelete(StudySet set) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_delete_title)
                .setMessage(getString(R.string.dialog_delete_message, set.title))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        repository.deleteSet(set.id, new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void result) {
                                // The live listener updates the list by itself.
                            }

                            @Override
                            public void onError(String message) {
                                showError(message);
                            }
                        }))
                .show();
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
