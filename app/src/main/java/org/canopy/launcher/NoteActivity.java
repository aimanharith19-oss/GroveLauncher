package org.canopy.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** A sheet to write or edit a note, opened from a note's notification or the Quick Settings tile. */
public class NoteActivity extends Activity {
    private long id;
    private EditText field;
    private boolean deleted;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.Palette p = Ui.palette(this);
        id = getIntent().getLongExtra("id", 0);
        Notes.Note n = id != 0 ? Notes.find(Notes.all(this), id) : null;
        if (n == null) id = 0;

        int side = Ui.side(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(side, Ui.dp(this, 24), side, Ui.dp(this, 20));
        box.setBackground(Ui.edge(this, p.raised, Ui.TOP));
        box.addView(Ui.title(this, id == 0 ? "New note" : "Note"));
        field = Ui.field(this);
        field.setHint("Write something… (first line is the title)");
        field.setTextSize(17);
        field.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        field.setMinLines(4);
        field.setGravity(Gravity.TOP | Gravity.START);
        if (n != null) { field.setText(n.text); field.setSelection(field.length()); }
        box.addView(field, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this);
        if (id != 0) {
            TextView del = Ui.button(this, "Delete", false);
            del.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View v) {
                Ui.dialog(NoteActivity.this).setTitle("Delete this note?").setMessage("It's removed from the feed and the notification shade.")
                        .setPositiveButton("Delete", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) { deleted = true; Notes.delete(NoteActivity.this, id, false); finish(); }
                        }).setNegativeButton("Cancel", null).show();
            } });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
            dlp.rightMargin = Ui.dp(this, 10);
            row.addView(del, dlp);
        }
        TextView done = Ui.button(this, "Done", true);
        done.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View v) { finish(); } });
        row.addView(done, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
        box.addView(row);

        LinearLayout root = new LinearLayout(this);
        root.setGravity(Gravity.BOTTOM);
        root.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View v) { finish(); } });
        box.setClickable(true);
        root.addView(box, new LinearLayout.LayoutParams(-1, -2));
        Ui.edgeToEdge(getWindow());
        // the sheet stays above the navigation bar, and above the keyboard while you type
        root.setOnApplyWindowInsetsListener(aboveKeyboard());
        setContentView(root);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        field.requestFocus();
    }

    @Override protected void onPause() {
        super.onPause();
        if (deleted) return;
        if (field == null) return;
        String text = field.getText().toString();
        List<Notes.Note> l = Notes.all(this);
        Notes.Note n = id != 0 ? Notes.find(l, id) : null;
        if (n == null) {
            if (text.trim().isEmpty()) return;
            id = Notes.add(this, text, false).id;
        } else if (!n.text.equals(text)) {
            n.text = text;
            n.notify = true;
            Notes.save(this, l, false);
        }
    }

    private static android.view.View.OnApplyWindowInsetsListener aboveKeyboard() {
        return new android.view.View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(android.view.View v, android.view.WindowInsets in) {
                v.setPadding(0, 0, 0, in.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime()).bottom);
                return in;
            }
        };
    }
}
