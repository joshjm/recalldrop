package io.github.joshjm.recalldrop;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class Ui {
    final Context context;

    Ui(Context context) { this.context = context; }

    int dp(int value) { return Math.round(context.getResources().getDisplayMetrics().density * value); }

    LinearLayout column(int padding) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(padding);
        col.setPadding(p, p, p, p);
        return col;
    }

    LinearLayout row() {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    void round(View view, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(context.getColor(color));
        shape.setCornerRadius(dp(radius));
        view.setBackground(shape);
    }

    void add(ViewGroup parent, View view, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(top);
        parent.addView(view, params);
    }

    void share(LinearLayout row, View view) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        if (row.getChildCount() > 0) p.setMarginStart(dp(8));
        row.addView(view, p);
    }

    TextView text(String value, int size, int color) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(context.getColor(color));
        text.setLineSpacing(dp(2), 1);
        return text;
    }

    TextView heading(String value) {
        TextView title = text(value, 16, R.color.primary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(0, 0, 0, dp(6));
        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true);
        return title;
    }

    RadioButton choice(String label, boolean checked, Runnable action) {
        RadioButton option = new RadioButton(context);
        option.setText(label);
        option.setTextSize(16);
        option.setMinHeight(dp(48));
        option.setPaddingRelative(dp(8), dp(4), dp(8), dp(4));
        option.setChecked(checked);
        option.setOnClickListener(v -> action.run());
        return option;
    }

    MaterialSwitch toggle(int label, boolean checked) {
        MaterialSwitch toggle = new MaterialSwitch(context);
        toggle.setText(label);
        toggle.setTextSize(17);
        toggle.setTextColor(context.getColor(R.color.ink));
        toggle.setMinHeight(dp(56));
        toggle.setChecked(checked);
        return toggle;
    }

    MaterialButton button(String label, boolean primary, Runnable action) {
        int style = primary ? com.google.android.material.R.attr.materialButtonStyle
                : com.google.android.material.R.attr.materialButtonOutlinedStyle;
        MaterialButton button = new MaterialButton(context, null, style);
        button.setText(label);
        button.setCornerRadius(dp(12));
        button.setMinHeight(dp(52));
        button.setMinimumHeight(dp(52));
        button.setPaddingRelative(dp(12), dp(8), dp(12), dp(8));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    LinearLayout option(String title, String caption, Runnable action) {
        LinearLayout line = row();
        line.setMinimumHeight(dp(64));
        line.setPadding(0, dp(10), 0, dp(10));
        LinearLayout labels = column(0);
        labels.addView(text(title, 17, R.color.ink));
        if (caption != null) add(labels, text(caption, 14, R.color.secondary_text), 2);
        share(line, labels);
        ImageView next = new ImageView(context);
        next.setImageResource(R.drawable.next);
        line.addView(next);
        clickable(line, action);
        return line;
    }

    void clickable(View view, Runnable action) {
        TypedValue ripple = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        view.setForeground(androidx.appcompat.content.res.AppCompatResources.getDrawable(context, ripple.resourceId));
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
    }

    void divider(LinearLayout group) {
        View line = new View(context);
        line.setBackgroundResource(R.color.line);
        group.addView(line, MATCH_PARENT, dp(1));
    }
}
