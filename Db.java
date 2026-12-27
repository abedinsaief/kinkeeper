package app.kinkeeper;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.io.File;
import java.util.*;

class Db extends SQLiteOpenHelper {
    private final Context context;

    Db(Context c) {
        super(c.getApplicationContext(), "kin.db", null, 1);
        context = c.getApplicationContext();
    }

    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE tree(id INTEGER PRIMARY KEY, name TEXT)");
        d.execSQL("CREATE TABLE person(id INTEGER PRIMARY KEY, tree INTEGER, name TEXT, gender TEXT,"
            + " born TEXT, died TEXT, place TEXT, notes TEXT)");
        // For "Parent of", a is the parent of b. Custom types read "a is <type> of b".
        d.execSQL("CREATE TABLE rel(id INTEGER PRIMARY KEY, a INTEGER, b INTEGER, type TEXT)");
        d.execSQL("CREATE TABLE photo(id INTEGER PRIMARY KEY, person INTEGER, file TEXT)");
    }

    @Override public void onUpgrade(SQLiteDatabase d, int from, int to) { }

    /** Each row is returned as strings, in the order of the selected columns. */
    List<String[]> rows(String sql, Object... args) {
        String[] a = new String[args.length];
        for (int i = 0; i < a.length; i++) a[i] = String.valueOf(args[i]);
        List<String[]> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, a)) {
            while (c.moveToNext()) {
                String[] r = new String[c.getColumnCount()];
                for (int i = 0; i < r.length; i++) r[i] = c.isNull(i) ? "" : c.getString(i);
                out.add(r);
            }
        }
        return out;
    }

    long insert(String table, Object... pairs) {
        return getWritableDatabase().insertOrThrow(table, null, values(pairs));
    }

    void update(String table, long id, Object... pairs) {
        getWritableDatabase().update(table, values(pairs), "id=" + id, null);
    }

    private static ContentValues values(Object[] pairs) {
        ContentValues v = new ContentValues();
        for (int i = 0; i < pairs.length; i += 2) v.put((String) pairs[i], String.valueOf(pairs[i + 1]));
        return v;
    }

    void delete(String table, long id) {
        getWritableDatabase().delete(table, "id=" + id, null);
    }

    File photoFile(String name) {
        return new File(context.getFilesDir(), name);
    }

    void deletePhoto(long id) {
        for (String[] r : rows("SELECT file FROM photo WHERE id=?", id)) photoFile(r[0]).delete();
        delete("photo", id);
    }

    void deletePerson(long id) {
        for (String[] r : rows("SELECT id FROM photo WHERE person=?", id)) deletePhoto(Long.parseLong(r[0]));
        getWritableDatabase().delete("rel", "a=" + id + " OR b=" + id, null);
        delete("person", id);
    }

    void deleteTree(long id) {
        for (String[] r : rows("SELECT id FROM person WHERE tree=?", id)) deletePerson(Long.parseLong(r[0]));
        delete("tree", id);
    }

    /** Returns {relationship id, sentence, other person id}. */
    List<String[]> relations(long person) {
        List<String[]> out = new ArrayList<>();
        for (String[] r : rows("SELECT r.id, r.a, r.b, r.type, x.name, y.name FROM rel r"
                + " JOIN person x ON x.id=r.a JOIN person y ON y.id=r.b WHERE r.a=? OR r.b=?", person, person)) {
            boolean first = Long.parseLong(r[1]) == person;
            String other = first ? r[5] : r[4], type = r[3], text;
            if (type.equals("Parent of")) text = (first ? "Child: " : "Parent: ") + other;
            else if (type.equals("Spouse") || type.equals("Former spouse") || type.equals("Sibling"))
                text = type + ": " + other;
            else text = first ? type + " of " + other : other + " is " + type + " of this person";
            out.add(new String[]{r[0], text, first ? r[2] : r[1]});
        }
        return out;
    }

    List<Entry> report(long tree) {
        List<Entry> out = new ArrayList<>();
        for (String[] p : rows("SELECT id, name, gender, born, died, place, notes FROM person"
                + " WHERE tree=? ORDER BY name COLLATE NOCASE", tree)) {
            Entry e = new Entry();
            e.name = p[1];
            String[] labels = {"Gender", "Born", "Died", "Place", "Notes"};
            for (int i = 0; i < labels.length; i++)
                if (!p[i + 2].isEmpty()) e.lines.add(labels[i] + ": " + p[i + 2]);
            for (String[] r : relations(Long.parseLong(p[0]))) e.lines.add(r[1]);
            for (String[] f : rows("SELECT file FROM photo WHERE person=?", p[0])) e.photos.add(photoFile(f[0]));
            out.add(e);
        }
        return out;
    }
}
