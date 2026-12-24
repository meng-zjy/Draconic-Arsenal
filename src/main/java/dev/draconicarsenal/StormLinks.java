package dev.draconicarsenal;

import java.util.Arrays;
import static dev.draconicarsenal.StormFlow.*;

/** A minimum spanning forest on up to five visible marks, plus three one-hop leaves. */
final class StormLinks {
    static final int TOTAL = MARKS + TEMP;
    private final int[] parent = new int[TOTAL];
    private final double[] best = new double[MARKS];
    private final int[] route = new int[TOTAL];
    private final int[] depth = new int[TOTAL];

    interface Cost { double between(int a, int b); }

    void build(int mask, Cost cost) {
        Arrays.fill(parent, NONE);
        Arrays.fill(best, Double.POSITIVE_INFINITY);
        while (mask != 0) {
            int next = Integer.numberOfTrailingZeros(mask);
            for (int i = next + 1; i < MARKS; i++) {
                if ((mask & (1 << i)) != 0 && best[i] < best[next]) next = i;
            }
            mask &= ~(1 << next);
            for (int i = 0; i < MARKS; ++i) {
                if ((mask & (1 << i)) == 0) continue;
                double d = cost.between(next, i);
                if (d < best[i]) {
                    best[i] = d;
                    parent[i] = next;
                }
            }
        }
    }

    void leaf(int extra, int from) {
        if (from < 0 || from >= MARKS) throw new IllegalArgumentException("Only main marks may branch");
        parent[MARKS + extra] = from;
    }

    int connected() {
        int mask = 0;
        for (int i = 0; i < TOTAL; i++) {
            if (parent[i] != NONE) mask |= (1 << parent[i]) | (1 << i);
        }
        return mask;
    }

    int packed() {
        int bits = 0;
        for (int i = 0; i < TOTAL; i++) bits |= (parent[i] + 1) << (4 * i);
        return bits;
    }

    static int parent(int packed, int slot) { return ((packed >>> (4 * slot)) & 15) - 1; }

    // Orient only the victim's component toward the bite. Temporary marks add light, never power.
    int orient(int root) {
        Arrays.fill(route, NONE);
        Arrays.fill(depth, 0);
        int visited = 1 << root, frontier = visited;
        while (frontier != 0) {
            int next = 0;
            for (int i = 0; i < TOTAL; i++) {
                int p = parent[i];
                if (p == NONE) continue;
                int to = (frontier & (1 << i)) != 0 ? i : p;
                int from = to == i ? p : i;
                if ((frontier & (1 << to)) != 0 && (visited & (1 << from)) == 0) {
                    route[from] = to;
                    depth[from] = depth[to] + 1;
                    next |= 1 << from;
                }
            }
            visited |= next;
            frontier = next;
        }
        return Integer.bitCount(visited & ((1 << MARKS) - 1));
    }

    int route(int index) { return route[index]; }
    int depth(int index) { return depth[index]; }
}
