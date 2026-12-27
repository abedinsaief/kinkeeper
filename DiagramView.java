package app.kinkeeper;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import java.util.*;
import java.util.function.LongConsumer;

/** Draws a Diagram. Drag to move, pinch to zoom, tap a person to open them. */
class DiagramView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final GestureDetector drag;
    private final ScaleGestureDetector pinch;
    private Diagram diagram = new Diagram();
    private Map<Long, String[]> labels = new HashMap<>();
    private float scale = 1, dx, dy;
    private boolean fitted;

    DiagramView(Context c, LongConsumer open) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2);
        stroke.setColor(0xFF52606D);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(14);
        drag = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float x, float y) {
                dx -= x; dy -= y;
                invalidate();
                return true;
            }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                long id = hit((e.getX() - dx) / scale, (e.getY() - dy) / scale);
                if (id != 0) open.accept(id);
                return true;
            }
        });
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float next = Math.max(0.05f, Math.min(8, scale * d.getScaleFactor()));
                float k = next / scale;
                dx = d.getFocusX() - (d.getFocusX() - dx) * k;
                dy = d.getFocusY() - (d.getFocusY() - dy) * k;
                scale = next;
                invalidate();
                return true;
            }
        });
    }

    void show(Diagram d, Map<Long, String[]> names) {
        diagram = d;
        labels = names;
        fitted = false;
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        if (!pinch.isInProgress()) drag.onTouchEvent(e);
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!fitted && getWidth() > 0) {
            float w = diagram.right - diagram.left + 40, h = diagram.bottom - diagram.top + 40;
            float density = getResources().getDisplayMetrics().density;
            scale = Math.min(density, Math.min(getWidth() / w, getHeight() / h));
            dx = (getWidth() - (diagram.right + diagram.left) * scale) / 2;
            dy = (getHeight() - (diagram.bottom + diagram.top) * scale) / 2;
            fitted = true;
        }
        canvas.translate(dx, dy);
        canvas.scale(scale, scale);
        draw(canvas, diagram, labels);
    }

    /** Also used for the PDF export. */
    void draw(Canvas canvas, Diagram d, Map<Long, String[]> names) {
        for (Diagram.Line l : d.lines) {
            stroke.setPathEffect(l.dashed ? new DashPathEffect(new float[]{8, 6}, 0) : null);
            Path p = new Path();
            p.moveTo(l.x1, l.y1);
            p.lineTo(l.x2, l.y2);
            canvas.drawPath(p, stroke);
        }
        stroke.setPathEffect(null);
        for (Diagram.Box b : d.boxes) {
            fill.setColor(color(names.get(b.id)));
            RectF r = new RectF(b.x, b.y, b.x + Diagram.W, b.y + Diagram.H);
            canvas.drawRoundRect(r, 10, 10, fill);
            canvas.drawRoundRect(r, 10, 10, stroke);
            label(canvas, names.get(b.id), r.centerX(), r.centerY(), Diagram.W - 10);
        }
        for (Diagram.Wedge w : d.wedges) {
            fill.setColor(color(names.get(w.id)));
            if (w.inner == 0) {
                canvas.drawCircle(0, 0, w.outer, fill);
                canvas.drawCircle(0, 0, w.outer, stroke);
                label(canvas, names.get(w.id), 0, 0, w.outer * 1.8f);
                continue;
            }
            RectF in = new RectF(-w.inner, -w.inner, w.inner, w.inner);
            RectF out = new RectF(-w.outer, -w.outer, w.outer, w.outer);
            Path p = new Path();
            p.arcTo(out, w.start, w.sweep, true);
            p.arcTo(in, w.start + w.sweep, -w.sweep);
            p.close();
            canvas.drawPath(p, fill);
            canvas.drawPath(p, stroke);
            float angle = w.start + w.sweep / 2, mid = (w.inner + w.outer) / 2;
            canvas.save();
            canvas.rotate(angle);
            canvas.translate(mid, 0);
            // Wide wedges read across the ring, narrow ones along the radius.
            boolean across = w.sweep > 30;
            if (across) canvas.rotate(90);
            else if (angle > 90 && angle < 270) canvas.rotate(180);
            float room = across ? (float) (mid * Math.toRadians(w.sweep)) : 110;
            label(canvas, names.get(w.id), 0, 0, Math.min(room, 160) - 8);
            canvas.restore();
        }
    }

    private static int color(String[] n) {
        String g = n == null || n.length < 3 ? "" : n[2].trim().toLowerCase();
        if (g.startsWith("m")) return 0xFFD6E9FF;
        if (g.startsWith("f")) return 0xFFFFE0EC;
        return 0xFFEDEFF2;
    }

    private void label(Canvas canvas, String[] n, float x, float y, float width) {
        if (n == null) return;
        String name = TextUtils.ellipsize(n[0], text, width, TextUtils.TruncateAt.END).toString();
        if (n[1].isEmpty()) canvas.drawText(name, x, y + 5, text);
        else {
            canvas.drawText(name, x, y - 3, text);
            canvas.drawText(TextUtils.ellipsize(n[1], text, width, TextUtils.TruncateAt.END).toString(), x, y + 15, text);
        }
    }

    private long hit(float x, float y) {
        for (Diagram.Box b : diagram.boxes)
            if (x >= b.x && x <= b.x + Diagram.W && y >= b.y && y <= b.y + Diagram.H) return b.id;
        float r = (float) Math.hypot(x, y);
        float a = (float) Math.toDegrees(Math.atan2(y, x));
        if (a < 0) a += 360;
        for (Diagram.Wedge w : diagram.wedges)
            if (r >= w.inner && r <= w.outer && a >= w.start && a <= w.start + w.sweep) return w.id;
        return 0;
    }
}
