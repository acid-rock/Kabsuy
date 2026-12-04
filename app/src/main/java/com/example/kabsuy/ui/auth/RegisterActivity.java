package com.example.kabsuy.ui.auth;

import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.view.View;

import com.example.kabsuy.R;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.util.AuthErrors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

/** Creates an account (email/password, or Google), then goes to the home screen. */
public class RegisterActivity extends BaseActivity implements GoogleSignInHelper.Listener {

    private GoogleSignInHelper google;
    private TextInputLayout nameLayout;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputLayout confirmLayout;
    private TextInputEditText nameInput;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextInputEditText confirmInput;
    private MaterialButton registerButton;
    private MaterialButton googleButton;
    private View progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_register, null, false);
        google = new GoogleSignInHelper(this, this);

        nameLayout = findViewById(R.id.layout_name);
        emailLayout = findViewById(R.id.layout_email);
        passwordLayout = findViewById(R.id.layout_password);
        confirmLayout = findViewById(R.id.layout_confirm);
        nameInput = findViewById(R.id.input_name);
        emailInput = findViewById(R.id.input_email);
        passwordInput = findViewById(R.id.input_password);
        confirmInput = findViewById(R.id.input_confirm);
        registerButton = findViewById(R.id.button_register);
        googleButton = findViewById(R.id.button_google);
        progress = findViewById(R.id.progress);

        registerButton.setOnClickListener(v -> register());
        google.attachTo(googleButton);
        findViewById(R.id.button_go_login).setOnClickListener(v -> finish());
    }

    private void register() {
        String name = LoginActivity.textOf(nameInput);
        String email = LoginActivity.textOf(emailInput);
        String password = LoginActivity.textOf(passwordInput);
        String confirm = LoginActivity.textOf(confirmInput);

        boolean nameOk = !name.isEmpty();
        boolean emailOk = Patterns.EMAIL_ADDRESS.matcher(email).matches();
        boolean passwordOk = password.length() >= 6;
        boolean confirmOk = password.equals(confirm);
        nameLayout.setError(nameOk ? null : "Enter your name");
        emailLayout.setError(emailOk ? null : "Enter a valid email");
        passwordLayout.setError(passwordOk ? null : "At least 6 characters");
        confirmLayout.setError(confirmOk ? null : "Passwords don't match");
        if (!nameOk || !emailOk || !passwordOk || !confirmOk) {
            return;
        }

        setLoading(true);
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        setLoading(false);
                        showError(AuthErrors.message(task.getException()));
                        return;
                    }
                    // Save the name so the home screen can greet the student.
                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user == null) {
                        LoginActivity.openHome(this);
                        return;
                    }
                    user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build())
                            .addOnCompleteListener(this, profileTask -> {
                                if (!profileTask.isSuccessful()) {
                                    Log.w("Register", "Couldn't save the name", profileTask.getException());
                                }
                                LoginActivity.openHome(this);
                            });
                });
    }

    @Override
    public void onGoogleLoading(boolean loading) {
        setLoading(loading);
    }

    @Override
    public void onGoogleSignedIn() {
        LoginActivity.openHome(this);
    }

    @Override
    public void onGoogleError(String message) {
        showError(message);
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        registerButton.setEnabled(!loading);
        googleButton.setEnabled(!loading);
    }
}
