package app.kinkeeper;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import java.util.*;

public class PersonActivity extends Screen {
    private static final String[] FIELDS = {"name", "gender", "born", "died", "place", "notes"};
    private static final String[] HINTS = {"Full name", "Gender", "Born (date)", "Died (date)", "Place", "Notes"};
    private long id, tree;
    private final EditText[] inputs = new EditText[FIELDS.length];
    private LinearLayout form;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        id = getIntent().getLongExtra("id", 0);
        render();
    }

    private void render() {
        column.removeAllViews();
        String[] p = db.rows("SELECT name, gender, born, died, place, notes, tree FROM person WHERE id=?", id).get(0);
        tree = Long.parseLong(p[6]);
        setTitle(p[0]);
        for (int i = 0; i < FIELDS.length; i++) {
            inputs[i] = new EditText(this);
            inputs[i].setHint(HINTS[i]);
            inputs[i].setText(p[i]);
            column.addView(inputs[i]);
        }
        button("Save details", () -> { save(); render(); toast("Saved"); });

        label("Relationships (tap to open, long press to remove)");
        for (String[] r : db.relations(id)) {
            Button b = button(r[1], () -> {
                save();
                startActivity(new Intent(this, PersonActivity.class).putExtra("id", Long.parseLong(r[2])));
            });
            b.setOnLongClickListener(v -> {
                confirm("Remove this relationship?", () -> {
                    db.delete("rel", Long.parseLong(r[0]));
                    save();
                    render();
                });
                return true;
            });
        }
        button("+ Add relationship", this::chooseType);

        label("Photos (long press to delete)");
        button("+ Add photos", () -> {
            save();
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 1);
        });
        for (String[] f : db.rows("SELECT id, file FROM photo WHERE person=?", id)) {
            ImageView image = new ImageView(this);
            image.setImageBitmap(Photos.thumbnail(db.photoFile(f[1])));
            image.setAdjustViewBounds(true);
            image.setPadding(0, 8, 0, 8);
            image.setOnLongClickListener(v -> {
                confirm("Delete this photo?", () -> {
                    db.deletePhoto(Long.parseLong(f[0]));
                    save();
                    render();
                });
                return true;
            });
            column.addView(image);
        }

        button("Delete person", () -> confirm("Delete this person?", () -> {
            db.deletePerson(id);
            id = 0;
            finish();
        }));
    }

    private void save() {
        if (id == 0) return;
        List<Object> pairs = new ArrayList<>();
        for (int i = 0; i < FIELDS.length; i++) {
            String v = inputs[i].getText().toString().trim();
            if (i == 0 && v.isEmpty()) continue;
            pairs.add(FIELDS[i]);
            pairs.add(v);
        }
        db.update("person", id, pairs.toArray());
    }

    @Override protected void onPause() {
        super.onPause();
        // Deleted from another screen: nothing to save.
        if (!db.rows("SELECT id FROM person WHERE id=?", id).isEmpty()) save();
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (db.rows("SELECT id FROM person WHERE id=?", id).isEmpty()) finish();
        else render();
    }

    private void chooseType() {
        save();
        String[] types = {"Parent", "Child", "Spouse", "Former spouse", "Sibling", "Other (type your own)"};
        new AlertDialog.Builder(this).setTitle("The relative is this person's...").setItems(types, (d, i) -> {
            if (i == 5) ask("Relative is ... of this person (e.g. Godfather)", "", t -> chooseRelative(t));
            else chooseRelative(types[i]);
        }).show();
    }

    private void chooseRelative(String type) {
        List<String[]> others = db.rows(
            "SELECT id, name FROM person WHERE tree=? AND id<>? ORDER BY name COLLATE NOCASE", tree, id);
        String[] names = new String[others.size() + 1];
        names[0] = "+ New person";
        for (int i = 0; i < others.size(); i++) names[i + 1] = others.get(i)[1];
        new AlertDialog.Builder(this).setTitle(type).setItems(names, (d, i) -> {
            if (i == 0) ask("Full name", "", n -> link(type, db.insert("person", "tree", tree, "name", n)));
            else link(type, Long.parseLong(others.get(i - 1)[0]));
        }).show();
    }

    private void link(String type, long relative) {
        if (type.equals("Child")) add(id, relative, "Parent of");
        else if (type.equals("Parent")) add(relative, id, "Parent of");
        else add(relative, id, type);
        render();
    }

    private void add(long a, long b, String type) {
        if (db.rows("SELECT id FROM rel WHERE a=? AND b=? AND type=?", a, b, type).isEmpty())
            db.insert("rel", "a", a, "b", b, "type", type);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
        else uris.add(data.getData());
        long person = id;
        toast("Adding photos...");
        new Thread(() -> {
            int failed = 0;
            for (Uri u : uris) {
                try {
                    db.insert("photo", "person", person, "file", Photos.save(this, u));
                } catch (Exception | OutOfMemoryError e) {
                    failed++;
                }
            }
            int f = failed;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                save();
                render();
                if (f > 0) toast(f + " photo(s) could not be added");
            });
        }).start();
    }
}
