package org.canopy.launcher;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** A small pop-up to write or edit a note, opened from a note's notification or the Quick Settings tile. */
public class NoteActivity extends Activity {
    private long id;
    private EditText field;
    private boolean deleted;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.Palette p = Ui.palette(this);
        id = b != null ? b.getLong("id", 0) : getIntent().getLongExtra("id", 0); // turning the phone kept a new note but showed an empty one
        Notes.Note n = id != 0 ? Notes.find(Notes.all(this), id) : null;
        if (n == null) id = 0;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 12));
        box.setBackground(Ui.surface(this, p.thick | 0xFF000000, Ui.dp(this, 28))); // solid frosted panel: nothing shows through the text
        box.setElevation(Ui.dp(this, 16));
        if (android.os.Build.VERSION.SDK_INT >= 31) { // blur what's behind the pop-up
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            getWindow().getAttributes().setBlurBehindRadius(Ui.dp(this, 24));
        }
        TextView t = Ui.text(this, id == 0 ? "New note" : "Edit note", 18, p.text);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(t);
        field = new EditText(this);
        Ui.tintField(this, field);
        field.setTextColor(p.text);
        field.setHintTextColor(p.subtext);
        field.setHint("Write something… (first line is the title)");
        field.setMinLines(4);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setBackground(null);
        if (n != null) { field.setText(n.text); field.setSelection(field.length()); }
        box.addView(field, new LinearLayout.LayoutParams(-1, -2, 1)); // a long note scrolls inside; Done stays on screen
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        if (id != 0) {
            TextView del = Ui.text(this, "Delete", 15, 0xFFE5484D);
            del.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            del.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View v) {
                Ui.dialog(NoteActivity.this).setTitle("Delete this note?").setMessage("It's removed from the feed and the notification shade.")
                        .setPositiveButton("Delete", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) { deleted = true; Notes.delete(NoteActivity.this, id, false); finish(); }
                        }).setNegativeButton("Cancel", null).show();
            } });
            row.addView(del);
            row.addView(new android.view.View(this), new LinearLayout.LayoutParams(0, 1, 1f)); // Delete on the far left, away from Done
        }
        TextView done = Ui.text(this, "Done", 15, p.accent);
        done.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        done.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        done.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View v) { finish(); } });
        row.addView(done);
        box.addView(row);

        LinearLayout root = new LinearLayout(this);
        root.setGravity(Gravity.CENTER);
        root.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        root.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View v) { finish(); } });
        box.setClickable(true);
        root.addView(box, new LinearLayout.LayoutParams(-1, -2));
        root.setOnApplyWindowInsetsListener(new android.view.View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(android.view.View v, android.view.WindowInsets in) { // above the keyboard
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = in.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime());
                    int m = Ui.dp(NoteActivity.this, 20);
                    v.setPadding(i.left + m, i.top, i.right + m, i.bottom);
                }
                return in;
            }
        });
        setContentView(root);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        field.requestFocus();
        if (android.os.Build.VERSION.SDK_INT >= 33 && b == null && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("id", id);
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
            tellIfBlocked();
        } else if (!n.text.equals(text)) {
            n.text = text;
            n.notify = true;
            Notes.save(this, l, false);
            tellIfBlocked();
        }
    }

    private void tellIfBlocked() {
        String why = Notes.blocked(this);
        if (why != null) Ui.toast(this, "Note saved. " + why);
    }
}
