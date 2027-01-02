package io.github.joshjm.recalldrop;

import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

public final class CardsActivity extends Page {
    /** Kept in memory across configuration changes; never in saved state, where a large paste could overflow Binder. */
    public static final class Drafts extends ViewModel {
        private final MutableLiveData<Draft> reopen = new MutableLiveData<>();
    }

    private record Draft(boolean pasting, Card card, Bundle views) {}

    private ListView list;
    private MutableLiveData<Draft> reopen;
    private AlertDialog editor;
    private boolean pasting;
    private Card editing;
    private final ActivityResultLauncher<String[]> pickText = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) Decks.run(this, db -> Card.parse(read(uri)), cards -> {
                    if (isDestroyed() || isFinishing()) return;
                    new MaterialAlertDialogBuilder(this).setTitle("Import " + cards.size() + " cards?")
                            .setMessage("Cards will be added to My cards and available to review now.")
                            .setPositiveButton("Import", (d, i) -> save(cards))
                            .setNegativeButton("Cancel", null).show();
                }, this::message);
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("My cards", false);
        LinearLayout actions = ui.row();
        ui.share(actions, ui.button("Add card", true, () -> edit(null)));
        ui.share(actions, ui.button("Import text", false, this::importText));
        body.addView(actions);
        ui.add(body, ui.text("Saving a card switches reviews to My cards. Tap a card to edit it.", 15,
                R.color.secondary_text), 12);
        list = new ListView(this);
        ui.add(body, list, 16);
        ui.add(body, ui.text("Your own cards will appear here.", 17, R.color.ink), 16);
        list.setEmptyView(body.getChildAt(body.getChildCount() - 1));
        load();
        reopen = new ViewModelProvider(this).get(Drafts.class).reopen;
        reopen.observe(this, draft -> {
            if (draft == null) return;
            reopen.setValue(null);
            if (editorOpen()) return;
            if (draft.pasting()) importText();
            else edit(draft.card());
            editor.onRestoreInstanceState(draft.views());
        });
    }

    @Override protected void onDestroy() {
        if (editorOpen()) {
            if (isChangingConfigurations()) reopen.setValue(draft());
            editor.dismiss();
        }
        super.onDestroy();
    }

    private boolean editorOpen() { return editor != null && editor.isShowing(); }

    private Draft draft() { return new Draft(pasting, editing, editor.onSaveInstanceState()); }

    private void trackEditor(AlertDialog dialog, Card card, boolean paste) {
        editor = dialog;
        editing = card;
        pasting = paste;
        dialog.setOnDismissListener(d -> {
            if (editor == dialog) {
                editor = null;
                editing = null;
            }
        });
    }

    private void load() {
        Decks.run(this, Decks::personal, cards -> {
            List<String> labels = new ArrayList<>();
            for (Decks.Entry card : cards) {
                labels.add(card.oversized() ? "Too large · #" + card.id() + " · " + card.preview() : card.preview());
            }
            list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
            list.setOnItemClickListener((parent, v, position, id) -> {
                Decks.Entry entry = cards.get(position);
                if (entry.oversized()) {
                    confirmDelete(entry.id(), "Card #" + entry.id() + " is too large to review or edit. "
                            + "The original is still stored. Delete it only if you no longer need it.");
                } else {
                    Decks.run(this, db -> db.personalCard(entry.id()), card -> {
                        if (!isDestroyed() && !isFinishing()) edit(card);
                    }, this::message);
                }
            });
        }, this::message);
    }

    private void confirmDelete(long id, String detail) {
        new MaterialAlertDialogBuilder(this).setTitle("Delete this card?")
                .setMessage(detail)
                .setPositiveButton("Delete", (dialog, which) ->
                        Decks.run(this, db -> db.delete(id), count -> {
                            if (count == 0) message("Card not found.");
                            StudyNotification.refresh(this);
                            load();
                        }, this::message)).setNegativeButton("Cancel", null).show();
    }

    private EditText field(int id, String hint, String text) {
        EditText field = new EditText(this);
        field.setId(id);
        field.setHint(hint);
        field.setText(text);
        field.setMinHeight(ui.dp(56));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return field;
    }

    private void edit(Card card) {
        if (editorOpen()) return;
        LinearLayout fields = ui.column(20);
        EditText front = field(android.R.id.text1, "Front", card == null ? "" : card.front());
        EditText back = field(android.R.id.text2, "Back", card == null ? "" : card.back());
        fields.addView(front);
        ui.add(fields, back, 12);
        ui.add(fields, ui.text("For audio, add [sound:filename.mp3] to either side. Link the folder on the home screen.",
                14, R.color.secondary_text), 12);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(fields);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(card == null ? "New card" : "Edit card").setView(scroll)
                .setNegativeButton("Cancel", null).setPositiveButton("Save", null);
        if (card != null) builder.setNeutralButton("Delete", (d, i) ->
                confirmDelete(card.id(), "This also removes its review schedule."));
        trackEditor(builder.show(), card, false);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String question = front.getText().toString().trim();
            String answer = back.getText().toString().trim();
            if (question.isEmpty()) front.setError("Enter a question or sound.");
            else if (answer.isEmpty()) back.setError("Enter an answer or sound.");
            else {
                try {
                    Card.checkSize(question, answer, 0);
                } catch (IllegalArgumentException e) {
                    EditText larger = question.length() > answer.length() ? front : back;
                    larger.requestFocus();
                    larger.setError(e.getMessage());
                    return;
                }
                if (card == null) submit(db -> db.add(Collections.singletonList(new String[]{question, answer})));
                else submit(db -> db.edit(card.id(), question, answer));
            }
        });
    }

    private void importText() {
        if (editorOpen()) return;
        LinearLayout fields = ui.column(20);
        fields.addView(ui.text("One card per line. Separate front and back with a tab or |. Files must be UTF-8 (up to 1 million characters).",
                15, R.color.secondary_text));
        EditText input = field(android.R.id.text1, "Hello | Hola\nGoodbye | Adiós", "");
        input.setMaxLines(6);
        ui.add(fields, input, 12);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle("Import text").setView(fields)
                .setNeutralButton("Open file", (d, i) -> pickText.launch(new String[]{"text/*", "application/octet-stream"}))
                .setNegativeButton("Cancel", null).setPositiveButton("Import", null).show();
        trackEditor(dialog, null, true);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                List<String[]> cards = Card.parse(input.getText().toString());
                submit(db -> db.add(cards));
            } catch (IllegalArgumentException e) {
                input.setError(e.getMessage());
            }
        });
    }

    private void submit(Function<Decks, Integer> job) {
        Draft draft = draft();
        editor.dismiss();
        Decks.run(this, job, count -> {
            if (count == 0) reopen.setValue(draft);
            saved(count);
        }, error -> {
            reopen.setValue(draft);
            message(error);
        });
    }

    private String read(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IOException("Unavailable file");
            InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder());
            char[] buffer = new char[4096];
            StringBuilder text = new StringBuilder();
            int size;
            while ((size = reader.read(buffer)) != -1) {
                text.append(buffer, 0, size);
                if (text.length() > 1_000_000) throw new IllegalArgumentException("Split this file into smaller imports.");
            }
            return text.toString();
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read file. Choose a UTF-8 text file.", e);
        }
    }

    private void save(List<String[]> cards) {
        Decks.run(this, db -> db.add(cards), this::saved, this::message);
    }

    private void saved(int count) {
        if (count == 0) {
            message("Card not found.");
            return;
        }
        setSource(Card.PERSONAL);
        load();
        message(count == 1 ? "Card saved." : count + " cards imported.");
    }
}
