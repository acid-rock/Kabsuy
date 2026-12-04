package com.example.kabsuy.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import com.example.kabsuy.MainActivity;
import com.example.kabsuy.R;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.util.AuthErrors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;

/** First screen. Skips straight to the home screen if the user is already signed in. */
public class LoginActivity extends BaseActivity implements GoogleSignInHelper.Listener {

    private FirebaseAuth auth;
    private GoogleSignInHelper google;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private MaterialButton loginButton;
    private MaterialButton googleButton;
    private View progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            openHome(this);
            return;
        }

        setUpScreen(R.layout.activity_login, null, false);
        google = new GoogleSignInHelper(this, this);
        emailLayout = findViewById(R.id.layout_email);
        passwordLayout = findViewById(R.id.layout_password);
        emailInput = findViewById(R.id.input_email);
        passwordInput = findViewById(R.id.input_password);
        loginButton = findViewById(R.id.button_login);
        googleButton = findViewById(R.id.button_google);
        progress = findViewById(R.id.progress);

        loginButton.setOnClickListener(v -> logIn());
        google.attachTo(googleButton);
        findViewById(R.id.button_go_register).setOnClickListener(
                v -> startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void logIn() {
        String email = textOf(emailInput);
        String password = textOf(passwordInput);
        emailLayout.setError(email.isEmpty() ? "Enter your email" : null);
        passwordLayout.setError(password.isEmpty() ? "Enter your password" : null);
        if (email.isEmpty() || password.isEmpty()) {
            return;
        }

        setLoading(true);
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this, task -> {
            setLoading(false);
            if (task.isSuccessful()) {
                openHome(this);
            } else {
                showError(AuthErrors.message(task.getException()));
            }
        });
    }

    @Override
    public void onGoogleLoading(boolean loading) {
        setLoading(loading);
    }

    @Override
    public void onGoogleSignedIn() {
        openHome(this);
    }

    @Override
    public void onGoogleError(String message) {
        showError(message);
    }

    /** Opens the home screen and closes every sign-in screen behind it. */
    static void openHome(BaseActivity from) {
        Intent intent = new Intent(from, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(intent);
        from.finish();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        googleButton.setEnabled(!loading);
    }

    static String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
