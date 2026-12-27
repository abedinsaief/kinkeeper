package app.kinkeeper;

import android.app.*;
import android.os.Bundle;
import android.widget.*;
import java.util.function.Consumer;

/** Shared base: a scrolling column of controls. */
public abstract class Screen extends Activity {
    Db db;
    LinearLayout column;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = new Db(this);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);
    }

    Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        column.addView(b);
        return b;
    }

    TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(18);
        t.setPadding(0, 24, 0, 8);
        column.addView(t);
        return t;
    }

    void ask(String title, String current, Consumer<String> done) {
        EditText input = new EditText(this);
        input.setText(current);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
            .setPositiveButton("Save", (d, w) -> {
                String s = input.getText().toString().trim();
                if (!s.isEmpty()) done.accept(s);
            })
            .setNegativeButton("Cancel", null).show();
    }

    void confirm(String question, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(question)
            .setPositiveButton("Delete", (d, w) -> yes.run())
            .setNegativeButton("Cancel", null).show();
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
