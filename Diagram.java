package app.kinkeeper;

import java.util.*;

/** Pure layout code: turns people and links into boxes, lines or fan wedges. */
public class Diagram {
    public static final String[] TYPES = {"Whole family (top down)", "Whole family (left to right)",
        "Descendants of a person", "Ancestors of a person", "Hourglass (ancestors and descendants)",
        "Fan chart (ancestors)"};
    public static final float W = 150, H = 56;

    public static class Box { public long id; public float x, y; }
    public static class Line { public float x1, y1, x2, y2; public boolean dashed; }
    public static class Wedge { public long id; public float start, sweep, inner, outer; }

    public final List<Box> boxes = new ArrayList<>();
    public final List<Line> lines = new ArrayList<>();
    public final List<Wedge> wedges = new ArrayList<>();
    /** Bounds of everything drawn. */
    public float left, top, right, bottom;

    private final Set<Long> people = new LinkedHashSet<>();
    private final Map<Long, List<Long>> parents = new HashMap<>(), children = new HashMap<>(),
        partners = new HashMap<>(), siblings = new HashMap<>();
    private final Set<String> former = new HashSet<>();

    public void person(long id) { people.add(id); }

    public void link(long a, long b, String type) {
        if (type.equals("Parent of")) { put(children, a, b); put(parents, b, a); }
        else if (type.equals("Spouse") || type.equals("Former spouse")) {
            put(partners, a, b); put(partners, b, a);
            if (type.equals("Former spouse")) former.add(key(a, b));
        } else if (type.equals("Sibling")) { put(siblings, a, b); put(siblings, b, a); }
    }

    private static void put(Map<Long, List<Long>> m, long k, long v) {
        m.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
    }

    private static List<Long> get(Map<Long, List<Long>> m, long k) {
        return m.getOrDefault(k, Collections.emptyList());
    }

    private static String key(long a, long b) { return Math.min(a, b) + ":" + Math.max(a, b); }

    public void layout(int type, long focus) {
        boxes.clear(); lines.clear(); wedges.clear();
        if (people.isEmpty()) { left = top = right = bottom = 0; return; }
        if (!people.contains(focus)) focus = people.iterator().next();
        if (type == 5) { fan(focus); return; }
        Set<Long> shown = new LinkedHashSet<>();
        if (type < 2) shown.addAll(people);
        if (type == 2 || type == 4) {
            Set<Long> down = walk(focus, children);
            shown.addAll(down);
            for (long id : down) shown.addAll(get(partners, id));
        }
        if (type == 3 || type == 4) shown.addAll(walk(focus, parents));
        generations(shown, type == 1);
    }

    private Set<Long> walk(long start, Map<Long, List<Long>> next) {
        Set<Long> seen = new LinkedHashSet<>();
        Deque<Long> todo = new ArrayDeque<>();
        todo.add(start);
        while (!todo.isEmpty()) {
            long id = todo.pop();
            if (seen.add(id)) todo.addAll(get(next, id));
        }
        return seen;
    }

    private void generations(Set<Long> shown, boolean sideways) {
        // Parents sit one level above children; partners and siblings share a level.
        Map<Long, Integer> level = new LinkedHashMap<>();
        for (long root : shown) {
            if (level.containsKey(root)) continue;
            List<Long> group = new ArrayList<>();
            Deque<Long> todo = new ArrayDeque<>();
            level.put(root, 0);
            todo.add(root);
            while (!todo.isEmpty()) {
                long id = todo.poll();
                group.add(id);
                int l = level.get(id);
                visit(get(partners, id), l, shown, level, todo);
                visit(get(siblings, id), l, shown, level, todo);
                visit(get(children, id), l + 1, shown, level, todo);
                visit(get(parents, id), l - 1, shown, level, todo);
            }
            int min = 0;
            for (long id : group) min = Math.min(min, level.get(id));
            for (long id : group) level.put(id, level.get(id) - min);
        }
        TreeMap<Integer, List<Long>> rows = new TreeMap<>();
        for (Map.Entry<Long, Integer> e : level.entrySet())
            rows.computeIfAbsent(e.getValue(), x -> new ArrayList<>()).add(e.getKey());

        float size = sideways ? H : W, gap = 30, step = sideways ? W + 70 : H + 70;
        Map<Long, Float> across = new HashMap<>();
        for (List<Long> row : rows.values()) {
            // Order each row by where the parents are, keeping partners together.
            Map<Long, Float> want = new HashMap<>();
            float edge = 0;
            for (long id : row) {
                float sum = 0;
                int n = 0;
                for (long p : get(parents, id)) if (across.containsKey(p)) { sum += across.get(p); n++; }
                if (n > 0) want.put(id, sum / n);
            }
            List<Long> sorted = new ArrayList<>(row);
            sorted.sort(Comparator.comparing(id -> want.getOrDefault(id, Float.MAX_VALUE)));
            Set<Long> ordered = new LinkedHashSet<>();
            for (long id : sorted) {
                if (ordered.add(id))
                    for (long s : get(partners, id)) if (row.contains(s)) ordered.add(s);
            }
            for (long id : ordered) {
                float pos = Math.max(edge, want.getOrDefault(id, edge));
                across.put(id, pos);
                edge = pos + size + gap;
            }
        }
        Map<Long, Box> at = new HashMap<>();
        for (Map.Entry<Long, Integer> e : level.entrySet()) {
            Box b = new Box();
            b.id = e.getKey();
            float a = across.get(b.id), d = e.getValue() * step;
            b.x = sideways ? d : a;
            b.y = sideways ? a : d;
            boxes.add(b);
            at.put(b.id, b);
        }
        for (Box b : boxes) {
            for (long c : get(children, b.id)) {
                Box k = at.get(c);
                if (k == null) continue;
                if (sideways) {
                    float mid = k.x - 35;
                    line(b.x + W, b.y + H / 2, mid, b.y + H / 2, false);
                    line(mid, b.y + H / 2, mid, k.y + H / 2, false);
                    line(mid, k.y + H / 2, k.x, k.y + H / 2, false);
                } else {
                    float mid = k.y - 35;
                    line(b.x + W / 2, b.y + H, b.x + W / 2, mid, false);
                    line(b.x + W / 2, mid, k.x + W / 2, mid, false);
                    line(k.x + W / 2, mid, k.x + W / 2, k.y, false);
                }
            }
            for (long s : get(partners, b.id)) {
                Box o = at.get(s);
                if (o != null && b.id < o.id)
                    line(b.x + W / 2, b.y + H / 2, o.x + W / 2, o.y + H / 2, former.contains(key(b.id, s)));
            }
        }
        left = top = 0;
        for (Box b : boxes) {
            right = Math.max(right, b.x + W);
            bottom = Math.max(bottom, b.y + H);
        }
    }

    private static void visit(List<Long> next, int l, Set<Long> shown, Map<Long, Integer> level, Deque<Long> todo) {
        for (long id : next)
            if (shown.contains(id) && !level.containsKey(id)) {
                level.put(id, l);
                todo.add(id);
            }
    }

    private void line(float x1, float y1, float x2, float y2, boolean dashed) {
        Line l = new Line();
        l.x1 = x1; l.y1 = y1; l.x2 = x2; l.y2 = y2; l.dashed = dashed;
        lines.add(l);
    }

    /** Half circle: the chosen person in the middle, each ring one generation back. */
    private void fan(long focus) {
        Wedge centre = new Wedge();
        centre.id = focus; centre.start = 0; centre.sweep = 360; centre.outer = 80;
        wedges.add(centre);
        ring(focus, 1, 180, 180);
        float r = 80;
        for (Wedge w : wedges) r = Math.max(r, w.outer);
        left = top = -r; right = r; bottom = 80;
    }

    private void ring(long id, int depth, float start, float sweep) {
        if (depth > 4) return;
        List<Long> p = get(parents, id);
        for (int i = 0; i < Math.min(2, p.size()); i++) {
            Wedge w = new Wedge();
            w.id = p.get(i);
            w.sweep = sweep / 2;
            w.start = start + i * sweep / 2;
            w.inner = 80 + (depth - 1) * 110;
            w.outer = w.inner + 110;
            wedges.add(w);
            ring(w.id, depth + 1, w.start, w.sweep);
        }
    }
}
