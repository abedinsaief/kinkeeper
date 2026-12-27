package app.kinkeeper;

import android.content.Intent;

public class MainActivity extends Screen {
    @Override protected void onResume() {
        super.onResume();
        column.removeAllViews();
        button("+ New family tree", () -> ask("Tree name", "", name -> {
            db.insert("tree", "name", name);
            recreate();
        }));
        for (String[] t : db.rows("SELECT id, name FROM tree ORDER BY name COLLATE NOCASE"))
            button(t[1], () -> startActivity(new Intent(this, TreeActivity.class)
                .putExtra("id", Long.parseLong(t[0]))));
    }
}
