package app.kinkeeper;

import android.content.Intent;
import android.net.Uri;
import android.text.*;
import android.widget.*;
import java.io.OutputStream;
import java.util.*;

public class TreeActivity extends Screen {
    private static final int PDF = 1, DOCX = 2;
    private long tree;
    private String name = "Family";

    @Override protected void onResume() {
        super.onResume();
        tree = getIntent().getLongExtra("id", 0);
        for (String[] r : db.rows("SELECT name FROM tree WHERE id=?", tree)) name = r[0];
        setTitle(name);
        column.removeAllViews();
        button("+ Add person", () -> ask("Full name", "", n ->
            open(db.insert("person", "tree", tree, "name", n))));
        button("View tree diagram", () ->
            startActivity(new Intent(this, DiagramActivity.class).putExtra("id", tree)));
        button("Export to PDF", () -> create(PDF, "application/pdf", ".pdf"));
        button("Export to Word (.docx)", () -> create(DOCX,
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", ".docx"));
        button("Rename tree", () -> ask("Tree name", name, n -> {
            db.update("tree", tree, "name", n);
            recreate();
        }));
        button("Delete tree", () -> confirm("Delete this tree, its people and photos?", () -> {
            db.deleteTree(tree);
            finish();
        }));

        EditText search = new EditText(this);
        search.setHint("Search people");
        column.addView(search);
        List<Button> people = new ArrayList<>();
        for (String[] p : db.rows("SELECT id, name FROM person WHERE tree=? ORDER BY name COLLATE NOCASE", tree))
            people.add(button(p[1], () -> open(Long.parseLong(p[0]))));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                String q = s.toString().toLowerCase();
                for (Button p : people)
                    p.setVisibility(p.getText().toString().toLowerCase().contains(q) ? VISIBLE : GONE);
            }
            public void afterTextChanged(Editable s) { }
        });
    }

    private static final int VISIBLE = android.view.View.VISIBLE, GONE = android.view.View.GONE;

    private void open(long person) {
        startActivity(new Intent(this, PersonActivity.class).putExtra("id", person));
    }

    private void create(int code, String mime, String extension) {
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(mime)
            .putExtra(Intent.EXTRA_TITLE, name.replaceAll("[\\\\/:*?\"<>|]", " ") + extension), code);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        long id = getIntent().getLongExtra("id", 0);
        toast("Exporting...");
        new Thread(() -> {
            String message = "Export saved";
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                String title = "Family tree";
                for (String[] r : db.rows("SELECT name FROM tree WHERE id=?", id)) title = r[0];
                if (code == PDF) PdfWriter.write(out, title, db.report(id));
                else DocxWriter.write(out, title, db.report(id), Photos::size);
            } catch (Exception | OutOfMemoryError e) {
                message = "Export failed: " + e.getMessage();
            }
            String m = message;
            runOnUiThread(() -> toast(m));
        }).start();
    }
}
