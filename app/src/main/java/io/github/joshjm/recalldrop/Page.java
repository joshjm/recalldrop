package io.github.joshjm.recalldrop;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.snackbar.Snackbar;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

abstract class Page extends AppCompatActivity {
    Ui ui;
    Settings settings;
    LinearLayout body;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        ui = new Ui(this);
        settings = new Settings(this);
    }

    void page(String title, boolean scroll) {
        FrameLayout root = new FrameLayout(this);
        LinearLayout layout = ui.column(0);
        root.addView(layout, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER_HORIZONTAL));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            int gutter = Math.max(0, (v.getWidth() - bars.left - bars.right - ui.dp(620)) / 2);
            v.setPadding(bars.left + gutter, bars.top, bars.right + gutter, bars.bottom);
            return insets;
        });
        MaterialToolbar toolbar = new MaterialToolbar(this);
        if (this instanceof MainActivity) {
            TextView brand = ui.text(title, 22, R.color.ink);
            Drawable logo = AppCompatResources.getDrawable(this, R.drawable.ic_launcher);
            logo.setBounds(0, 0, ui.dp(36), ui.dp(36));
            brand.setCompoundDrawablesRelative(logo, null, null, null);
            brand.setCompoundDrawablePadding(ui.dp(12));
            brand.setGravity(Gravity.CENTER_VERTICAL);
            brand.setPaddingRelative(ui.dp(4), 0, 0, 0);
            toolbar.addView(brand);
        } else {
            toolbar.setTitle(title);
            toolbar.setTitleTextColor(getColor(R.color.ink));
            toolbar.setNavigationIcon(R.drawable.back);
            toolbar.setNavigationContentDescription("Back");
            toolbar.setNavigationOnClickListener(v -> finish());
        }
        layout.addView(toolbar, MATCH_PARENT, WRAP_CONTENT);
        body = ui.column(0);
        body.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(24));
        if (scroll) {
            ScrollView container = new ScrollView(this);
            container.addView(body);
            layout.addView(container, MATCH_PARENT, MATCH_PARENT);
        } else {
            layout.addView(body, MATCH_PARENT, MATCH_PARENT);
        }
        setContentView(root);
    }

    void message(String text) {
        if (isFinishing() || isDestroyed()) return;
        Snackbar.make(body, text, Snackbar.LENGTH_LONG).setTextMaxLines(4).show();
    }

    void setSource(int source) {
        if (settings.source() != source) new Reminders(this).newSource();
        settings.prefs.edit().putInt(Settings.SOURCE, source).apply();
        StudyNotification.refresh(this);
    }
}
