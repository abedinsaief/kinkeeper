package app.kinkeeper;

import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.text.*;
import java.io.*;
import java.util.List;

/** A4 pages (595 x 842 points). */
class PdfWriter {
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private float y;
    private int number;

    static void write(OutputStream out, String title, List<Entry> people) throws IOException {
        PdfWriter w = new PdfWriter();
        try {
            w.newPage();
            w.text(title, 22, true);
            for (Entry e : people) {
                if (w.y > 700) w.newPage();
                w.y += 12;
                w.text(e.name, 16, true);
                for (String line : e.lines) w.text(line, 11, false);
                for (File f : e.photos) w.photo(f);
            }
            w.doc.finishPage(w.page);
            w.doc.writeTo(out);
        } finally {
            w.doc.close();
        }
    }

    private void newPage() {
        if (page != null) doc.finishPage(page);
        page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, ++number).create());
        y = 40;
    }

    private void text(String s, float size, boolean bold) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        StaticLayout layout = StaticLayout.Builder.obtain(s, 0, s.length(), p, 515).build();
        // Draw line by line so long notes can run onto the next page.
        for (int i = 0; i < layout.getLineCount(); i++) {
            float h = layout.getLineBottom(i) - layout.getLineTop(i);
            if (y + h > 802) newPage();
            page.getCanvas().drawText(s, layout.getLineStart(i), layout.getLineVisibleEnd(i),
                40, y + layout.getLineBaseline(i) - layout.getLineTop(i), p);
            y += h;
        }
    }

    private void photo(File f) {
        Bitmap b = BitmapFactory.decodeFile(f.getPath());
        if (b == null) return;
        float scale = 220f / Math.max(b.getWidth(), b.getHeight());
        float w = b.getWidth() * scale, h = b.getHeight() * scale;
        if (y + h + 8 > 802) newPage();
        page.getCanvas().drawBitmap(b, null, new RectF(40, y + 8, 40 + w, y + 8 + h),
            new Paint(Paint.FILTER_BITMAP_FLAG));
        y += h + 8;
    }
}
