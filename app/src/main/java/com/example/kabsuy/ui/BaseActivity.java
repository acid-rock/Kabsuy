package com.example.kabsuy.ui;

import android.view.View;

import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;

import com.example.kabsuy.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.snackbar.Snackbar;

/**
 * Shared setup for every screen:
 *  - the MaterialToolbar with an optional back arrow;
 *  - a simple way to show an error (a Snackbar on the view with android:id="@+id/root").
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected void setUpScreen(@LayoutRes int layoutRes, @Nullable CharSequence title, boolean showBackArrow) {
        setContentView(layoutRes);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            ActionBar bar = getSupportActionBar();
            if (bar != null) {
                if (title != null) {
                    bar.setTitle(title);
                }
                bar.setDisplayHomeAsUpEnabled(showBackArrow);
            }
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        getOnBackPressedDispatcher().onBackPressed();
        return true;
    }

    protected void setToolbarSubtitle(@Nullable CharSequence subtitle) {
        ActionBar bar = getSupportActionBar();
        if (bar != null) {
            bar.setSubtitle(subtitle);
        }
    }

    protected void showError(String message) {
        View root = findViewById(R.id.root);
        if (root != null) {
            Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
        }
    }

    /** True once the screen is closing; callbacks that arrive late should do nothing. */
    protected boolean isGone() {
        return isFinishing() || isDestroyed();
    }
}
