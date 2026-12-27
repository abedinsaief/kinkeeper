package app.kinkeeper;

import android.app.Activity;
import android.content.Intent;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.OutputStream;
import java.util.*;

public class DiagramActivity extends Activity {
    private Db db;
    private long tree;
    private DiagramView view;
    private Spinner type, person;
    private final List<Long> ids = new ArrayList<>();
    private final Map<Long, String[]> names = new HashMap<>();
    private Diagram diagram = new Diagram();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Tree diagram");
        db = new Db(this);
        tree = getIntent().getLongExtra("id", 0);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        type = new Spinner(this);
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Diagram.TYPES));
        person = new Spinner(this);
        Button save = new Button(this);
        save.setText("Save diagram as PDF");
        save.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf")
            .putExtra(Intent.EXTRA_TITLE, "Tree diagram.pdf"), 1));
        view = new DiagramView(this, id ->
            startActivity(new Intent(this, PersonActivity.class).putExtra("id", id)));
        column.addView(type);
        column.addView(person);
        column.addView(save);
        column.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(column);
        AdapterView.OnItemSelectedListener redraw = new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int position, long id) { render(); }
            public void onNothingSelected(AdapterView<?> p) { }
        };
        type.setOnItemSelectedListener(redraw);
        person.setOnItemSelectedListener(redraw);
    }

    @Override protected void onResume() {
        super.onResume();
        int chosen = person.getSelectedItemPosition();
        ids.clear();
        names.clear();
        List<String> list = new ArrayList<>();
        for (String[] p : db.rows("SELECT id, name, gender, born, died FROM person WHERE tree=?"
                + " ORDER BY name COLLATE NOCASE", tree)) {
            long id = Long.parseLong(p[0]);
            ids.add(id);
            list.add(p[1]);
            String dates = p[3].isEmpty() && p[4].isEmpty() ? "" : p[3] + " - " + p[4];
            names.put(id, new String[]{p[1], dates, p[2]});
        }
        person.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, list));
        if (chosen >= 0 && chosen < ids.size()) person.setSelection(chosen);
        render();
    }

    private void render() {
        int t = type.getSelectedItemPosition(), p = person.getSelectedItemPosition();
        person.setVisibility(t >= 2 ? View.VISIBLE : View.GONE);
        diagram = new Diagram();
        for (long id : ids) diagram.person(id);
        for (String[] r : db.rows("SELECT r.a, r.b, r.type FROM rel r JOIN person p ON p.id=r.a WHERE p.tree=?", tree))
            diagram.link(Long.parseLong(r[0]), Long.parseLong(r[1]), r[2]);
        diagram.layout(Math.max(0, t), p >= 0 && p < ids.size() ? ids.get(p) : 0);
        view.show(diagram, names);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        // The screen may have been recreated, so rebuild the diagram first.
        if (ids.isEmpty()) onResume();
        float w = diagram.right - diagram.left + 40, h = diagram.bottom - diagram.top + 40;
        // PDF pages are limited to 14400 points per side.
        float scale = Math.min(1, 14400 / Math.max(w, h));
        PdfDocument doc = new PdfDocument();
        try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(
                (int) Math.ceil(w * scale), (int) Math.ceil(h * scale), 1).create());
            page.getCanvas().scale(scale, scale);
            page.getCanvas().translate(20 - diagram.left, 20 - diagram.top);
            view.draw(page.getCanvas(), diagram, names);
            doc.finishPage(page);
            doc.writeTo(out);
            Toast.makeText(this, "Diagram saved", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not save: " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            doc.close();
        }
    }
}
