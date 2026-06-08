package br.com.vrosa.witchcraft.tree;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Procedural Silverwood: an ancient gnarled olive with a braided trunk, root
 * buttresses, many forking limbs and sparse-but-defined leaf clumps on the
 * crown tips. Pure Java, deterministic from {@code seed}.
 *
 * <p>Per-voxel {@code tone} (0 dark .. 3 silver) is handed to the
 * {@link BlockPlacer}, which owns the block palette. Geometry is built at a
 * fixed ~42-block "design" size and uniformly scaled by {@code n / NATIVE_N}.
 */
public final class TreeGenerator {

    private static final int NATIVE_N = 42;

    private static final int STRANDS = 7;
    private static final int TRUNK_H = 13;
    private static final double TWIST = 0.16;

    private static final int ROOTS = 8;
    private static final int MAIN_LIMBS = 7;
    private static final int FORK_MAX_DEPTH = 4;

    private static final double LEAF_MIN_HEIGHT_FRAC = 0.35;
    private static final double LEAF_R_MIN = 2.6;

    private static final int DARK = 0, MID = 1, LIGHT = 2, SILVER = 3;

    private static final double EPS = 1e-6;

    // 21 bits per signed axis, packed into a long.
    private static final int BITS = 21;
    private static final long MASK = (1L << BITS) - 1;
    private static final int HALF = 1 << (BITS - 1);

    private double scale;
    private long seedA, seedB;
    private Random rng;
    private Map<Long, Integer> buffer; // value = (tone << 3) | part.ordinal()

    /**
     * Generate one Silverwood and flush it to {@code placer}. {@code baseY} is
     * the floor the tree grows up from; {@code n} is the approximate height in
     * blocks (≈42 standard).
     */
    public void generate(BlockPlacer placer, int baseX, int baseY, int baseZ, int n, long seed) {
        if (n < 6) {
            n = 6;
        }
        this.scale = (double) n / NATIVE_N;
        this.seedA = seed;
        this.seedB = seed + 101L;
        this.rng = new Random(seed);
        this.buffer = new HashMap<>(1 << 16);

        final List<double[]> tops = buildTrunk();    // {cx, cy, cz, ang}
        final List<double[]> tips = buildLimbs(tops); // {x, y, z, depth}
        buildCanopy(tips);
        keepLargestComponent();

        flush(placer, baseX, baseY, baseZ);
    }

    private List<double[]> buildTrunk() {
        final List<double[]> tops = new ArrayList<>();
        final double[] phases = new double[STRANDS];
        for (int i = 0; i < STRANDS; i++) {
            phases[i] = i * 2.0 * Math.PI / STRANDS + 0.3 * rng.nextGaussian();
        }

        for (int i = 0; i < STRANDS; i++) {
            final double ph = phases[i];
            final double wobSeed = rng.nextDouble() * 100.0;
            for (int y = 0; y <= TRUNK_H; y++) {
                final double t = (double) y / TRUNK_H;
                final double[] ax = axis(y);
                final double flare = 4.2 * Math.pow(Math.max(0.0, 1.0 - y / 4.0), 1.4);
                final double orbit = 3.2 * Math.pow(1 - t, 0.8) + 1.8 + flare;
                final double ang = ph + TWIST * y;
                final double wob = (fbmA(wobSeed, y * 0.5, i * 3.1, 3, 0.4) - 0.5);
                final double cx = ax[0] + Math.cos(ang) * orbit + Math.cos(ang * 1.7) * wob;
                final double cz = ax[1] + Math.sin(ang) * orbit + Math.sin(ang * 1.7) * wob;
                final double rad = 3.0 * Math.pow(1 - t, 0.6) + 2.2
                        + 0.5 * fbmB(cx, y, cz, 2, 0.3);
                stampBark(cx, y, cz, rad, TreePart.TRUNK);
                if (y == TRUNK_H) {
                    tops.add(new double[]{cx, y, cz, ang});
                }
            }
        }

        // Solid central core so the converged bundle is never hollow.
        for (int y = 0; y <= TRUNK_H; y++) {
            final double t = (double) y / TRUNK_H;
            final double[] ax = axis(y);
            final double core = 2.8 * Math.pow(1 - t, 0.7) + 2.0;
            stampBark(ax[0], y, ax[1], core, TreePart.TRUNK);
        }

        buildRoots();
        return tops;
    }

    private void buildRoots() {
        for (int i = 0; i < ROOTS; i++) {
            double ang = i * 2.0 * Math.PI / ROOTS + 0.25 * rng.nextGaussian();
            final double length = 5.0 + rng.nextDouble() * 3.0;
            final double[] ax = axis(2.5);
            double x = ax[0], z = ax[1];
            double y = 3.0 + rng.nextDouble() * 2.0;
            final int steps = (int) length;
            double dirx = Math.cos(ang), dirz = Math.sin(ang);
            final double r = 3.0 + rng.nextDouble();
            for (int s = 0; s < steps; s++) {
                final double f = (double) s / steps;
                x += dirx;
                z += dirz;
                y = Math.max(0.0, y - 1.1);
                ang += 0.22 * (fbmA(x, y, z, 2, 0.4) - 0.5);
                dirx = Math.cos(ang);
                dirz = Math.sin(ang);
                final double rr = r * (1 - 0.55 * f) + 0.9;
                stampBark(x, y, z, rr, TreePart.ROOT);
            }
        }
    }

    private List<double[]> buildLimbs(List<double[]> tops) {
        final List<double[]> tips = new ArrayList<>();
        final List<Integer> order = new ArrayList<>();
        for (int i = 0; i < tops.size(); i++) {
            order.add(i);
        }
        shuffle(order);
        final int count = Math.min(MAIN_LIMBS, order.size());
        for (int k = 0; k < count; k++) {
            final double[] top = tops.get(order.get(k));
            final double ang = top[3];
            Vec3 out = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
            Vec3 d = new Vec3(out.x * 0.6, 1.25, out.z * 0.6).normalize();
            growBranch(new Vec3(top[0], top[1], top[2]), d,
                    15.0 + rng.nextDouble() * 5.0,
                    2.2 + rng.nextDouble() * 0.8,
                    0, tips);
        }
        return tips;
    }

    private void growBranch(Vec3 pos, Vec3 d, double length, double radius,
                            int depth, List<double[]> tips) {
        final int steps = (int) length;
        d = d.normalize();
        final int[] forks = {(int) (steps * 0.35), (int) (steps * 0.58), (int) (steps * 0.80)};
        for (int s = 0; s < steps; s++) {
            final double f = (double) s / steps;
            final double r = Math.max(0.6, radius * (1 - 0.74 * f));
            final TreePart part = r < 1.2 ? TreePart.TWIG : TreePart.BRANCH;
            stampBark(pos.x, pos.y, pos.z, r, part);

            final double nx = fbmA(pos.x, pos.y, pos.z, 3, 0.35) - 0.5;
            final double nz = fbmB(pos.x, pos.y, pos.z, 3, 0.35) - 0.5;
            final double ny = fbmA(pos.z, pos.x, pos.y, 3, 0.3) - 0.5;
            Vec3 turn = new Vec3(nx, ny * 0.6, nz).scale(0.95);
            d = d.add(turn).add(0, -0.04 * f, 0).normalize();
            pos = pos.add(d.scale(1.3));

            if (depth < FORK_MAX_DEPTH && steps > 4
                    && (s == forks[0] || s == forks[1] || s == forks[2])) {
                Vec3 ax = Vec3.cross(d, new Vec3(0, 1, 0));
                if (ax.len() < 1e-3) {
                    ax = new Vec3(1, 0, 0);
                }
                ax = rotate(ax.normalize(), d, rng.nextDouble() * 2.0 * Math.PI);
                final double a = (0.5 + rng.nextDouble() * 0.55) * (rng.nextBoolean() ? 1 : -1);
                final Vec3 nd = rotate(d, ax, a);
                growBranch(pos, nd, length * 0.55, r * 0.78, depth + 1, tips);
            }
        }
        tips.add(new double[]{pos.x, pos.y, pos.z, depth});
    }

    private void buildCanopy(List<double[]> tips) {
        if (tips.isEmpty()) {
            return;
        }
        double ymin = Double.POSITIVE_INFINITY, ymax = Double.NEGATIVE_INFINITY;
        for (final double[] tp : tips) {
            ymin = Math.min(ymin, tp[1]);
            ymax = Math.max(ymax, tp[1]);
        }
        final double thr = ymin + LEAF_MIN_HEIGHT_FRAC * (ymax - ymin);
        for (final double[] tp : tips) {
            if (tp[1] < thr) {
                continue;
            }
            final int depth = (int) tp[3];
            double r = 4.4 - 0.5 * depth + (rng.nextDouble() - 0.5) * 0.8;
            r = Math.max(LEAF_R_MIN, r);
            stampLeafClump(tp[0], tp[1], tp[2], r);
        }
    }

    // Stamp args are design-space; centers/radii are scaled here, and per-voxel
    // tone reads design coords (world / scale).
    private void stampBark(double cxD, double cyD, double czD, double rD, TreePart part) {
        final double cx = cxD * scale, cy = cyD * scale, cz = czD * scale, r = rD * scale;
        final int icx = (int) Math.round(cx), icy = (int) Math.round(cy), icz = (int) Math.round(cz);
        final int ri = (int) Math.ceil(r) + 1;
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dy = -ri; dy <= ri; dy++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    final int bx = icx + dx, by = icy + dy, bz = icz + dz;
                    final double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    final double rr = r * (0.84 + 0.32 * fbmA(bx / scale, (by / scale) * 1.3, bz / scale, 2, 0.25));
                    if (d <= rr) {
                        putBark(bx, by, bz, part);
                    }
                }
            }
        }
    }

    /** Bark tone: near-vertical grooves (dark) + silver cords (light) over mid. */
    private void putBark(int bx, int by, int bz, TreePart part) {
        final double xD = bx / scale, yD = by / scale, zD = bz / scale;
        final double[] ax = axis(yD);
        final double ang = Math.atan2(zD - ax[1], xD - ax[0]);
        final double spiral = 0.5 + 0.5 * Math.sin(ang * STRANDS - yD * TWIST * STRANDS);
        final double groove = fbmB(xD * 0.55, yD * 0.45, zD * 0.55, 3, 0.3);
        final int tone;
        if (spiral < 0.24 || groove < 0.26) {
            tone = DARK;
        } else {
            tone = fbmA(xD, yD, zD, 3, 0.22) > 0.5 ? LIGHT : MID;
        }
        put(bx, by, bz, part, tone);
    }

    private void stampLeafClump(double cxD, double cyD, double czD, double rD) {
        final double cx = cxD * scale, cy = cyD * scale, cz = czD * scale, r = rD * scale;
        final int icx = (int) Math.round(cx), icy = (int) Math.round(cy), icz = (int) Math.round(cz);
        final int ri = (int) Math.ceil(r) + 1;
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dy = -ri; dy <= ri; dy++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    final int bx = icx + dx, by = icy + dy, bz = icz + dz;
                    final double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    final double surf = r * (0.80 + 0.34 * fbmA(bx / scale, (by / scale) * 1.2, bz / scale, 3, 0.5));
                    if (d > surf) {
                        continue;
                    }
                    final double local = dy / Math.max(1.0, r);          // -1 base .. +1 top
                    final double sh = fbmB(bx / scale, by / scale, bz / scale, 2, 0.6) - 0.5;
                    final double v = 0.5 + 0.34 * local + 0.28 * sh;
                    final int tone = v > 0.66 ? SILVER : v > 0.42 ? LIGHT : v > 0.20 ? MID : DARK;
                    put(bx, by, bz, TreePart.LEAF, tone);
                }
            }
        }
    }

    /** Central axis horizontal offset {x, z} at design height y (gentle sway). */
    private static double[] axis(double y) {
        return new double[]{1.6 * Math.sin(y * 0.18) + 0.8, 1.2 * Math.sin(y * 0.13 + 1.0)};
    }

    // Higher part priority wins an overlap, so LEAF never paints over wood.
    private void put(int x, int y, int z, TreePart part, int tone) {
        final long key = pack(x, y, z);
        final Integer cur = buffer.get(key);
        if (cur == null || part.priority() > (TreePart.values()[cur & 7]).priority()) {
            buffer.put(key, (tone << 3) | part.ordinal());
        }
    }

    /** Drop floating debris: keep only the 6-connected component that has the most blocks. */
    private void keepLargestComponent() {
        final Set<Long> seen = new HashSet<>(buffer.size() * 2);
        List<Long> best = new ArrayList<>();
        final int[][] nbr = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (final Long start : buffer.keySet()) {
            if (seen.contains(start)) {
                continue;
            }
            final List<Long> comp = new ArrayList<>();
            final ArrayDeque<Long> stack = new ArrayDeque<>();
            stack.push(start);
            seen.add(start);
            while (!stack.isEmpty()) {
                final long p = stack.pop();
                comp.add(p);
                final int px = unpackX(p), py = unpackY(p), pz = unpackZ(p);
                for (final int[] nb : nbr) {
                    final long q = pack(px + nb[0], py + nb[1], pz + nb[2]);
                    if (buffer.containsKey(q) && !seen.contains(q)) {
                        seen.add(q);
                        stack.push(q);
                    }
                }
            }
            if (comp.size() > best.size()) {
                best = comp;
            }
        }
        final Set<Long> keep = new HashSet<>(best);
        buffer.keySet().retainAll(keep);
    }

    private void flush(BlockPlacer placer, int baseX, int baseY, int baseZ) {
        for (final Map.Entry<Long, Integer> e : buffer.entrySet()) {
            final long key = e.getKey();
            final int v = e.getValue();
            placer.set(baseX + unpackX(key), baseY + unpackY(key), baseZ + unpackZ(key),
                    TreePart.values()[v & 7], v >> 3);
        }
    }

    private double fbmA(double x, double y, double z, int octaves, double freq) {
        return fbm(x, y, z, octaves, freq, seedA);
    }

    private double fbmB(double x, double y, double z, int octaves, double freq) {
        return fbm(x, y, z, octaves, freq, seedB);
    }

    private static double fbm(double x, double y, double z, int octaves, double freq, long seed) {
        double amp = 1.0, total = 0.0, norm = 0.0, f = freq;
        for (int i = 0; i < octaves; i++) {
            total += amp * valueNoise(x * f, y * f, z * f, seed);
            norm += amp;
            amp *= 0.5;
            f *= 2.0;
        }
        return total / norm;
    }

    private static double valueNoise(double x, double y, double z, long seed) {
        final int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        final double fx = smooth(x - x0), fy = smooth(y - y0), fz = smooth(z - z0);

        final double c000 = hash01(x0, y0, z0, seed);
        final double c100 = hash01(x0 + 1, y0, z0, seed);
        final double c010 = hash01(x0, y0 + 1, z0, seed);
        final double c110 = hash01(x0 + 1, y0 + 1, z0, seed);
        final double c001 = hash01(x0, y0, z0 + 1, seed);
        final double c101 = hash01(x0 + 1, y0, z0 + 1, seed);
        final double c011 = hash01(x0, y0 + 1, z0 + 1, seed);
        final double c111 = hash01(x0 + 1, y0 + 1, z0 + 1, seed);

        final double x00 = lerp(c000, c100, fx), x10 = lerp(c010, c110, fx);
        final double x01 = lerp(c001, c101, fx), x11 = lerp(c011, c111, fx);
        final double y0v = lerp(x00, x10, fy), y1v = lerp(x01, x11, fy);
        return lerp(y0v, y1v, fz);
    }

    private static double smooth(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double hash01(int x, int y, int z, long seed) {
        long h = seed;
        h = h * 0x9E3779B97F4A7C15L + x * 0xC2B2AE3D27D4EB4FL;
        h ^= (h >>> 29);
        h = h * 0x165667B19E3779F9L + y * 0x27D4EB2F165667C5L;
        h ^= (h >>> 32);
        h = h * 0x9E3779B97F4A7C15L + z * 0xD6E8FEB86659FD93L;
        h ^= (h >>> 27);
        return (h >>> 11) * 0x1.0p-53;
    }

    private void shuffle(List<Integer> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            final int j = rng.nextInt(i + 1);
            final int tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }

    /** Rodrigues rotation of {@code v} around unit axis {@code k} by {@code ang}. */
    private static Vec3 rotate(Vec3 v, Vec3 k, double ang) {
        k = k.normalize();
        final double c = Math.cos(ang), si = Math.sin(ang);
        return v.scale(c).add(Vec3.cross(k, v).scale(si)).add(k.scale(Vec3.dot(k, v) * (1.0 - c)));
    }

    private static long pack(int x, int y, int z) {
        return (((long) (x + HALF) & MASK) << (2 * BITS))
                | (((long) (y + HALF) & MASK) << BITS)
                | ((long) (z + HALF) & MASK);
    }

    private static int unpackX(long p) {
        return (int) ((p >>> (2 * BITS)) & MASK) - HALF;
    }

    private static int unpackY(long p) {
        return (int) ((p >>> BITS) & MASK) - HALF;
    }

    private static int unpackZ(long p) {
        return (int) (p & MASK) - HALF;
    }

    private static final class Vec3 {
        final double x, y, z;

        Vec3(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        Vec3 add(Vec3 o) {
            return new Vec3(x + o.x, y + o.y, z + o.z);
        }

        Vec3 add(double dx, double dy, double dz) {
            return new Vec3(x + dx, y + dy, z + dz);
        }

        Vec3 scale(double s) {
            return new Vec3(x * s, y * s, z * s);
        }

        double len() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        Vec3 normalize() {
            final double l = len();
            return l < EPS ? new Vec3(0, 1, 0) : new Vec3(x / l, y / l, z / l);
        }

        static Vec3 cross(Vec3 a, Vec3 b) {
            return new Vec3(
                    a.y * b.z - a.z * b.y,
                    a.z * b.x - a.x * b.z,
                    a.x * b.y - a.y * b.x);
        }

        static double dot(Vec3 a, Vec3 b) {
            return a.x * b.x + a.y * b.y + a.z * b.z;
        }
    }

    public static void main(String[] args) {
        final int[] counts = new int[TreePart.values().length];
        final BlockPlacer counter = (x, y, z, part, tone) -> counts[part.ordinal()]++;

        final long start = System.nanoTime();
        new TreeGenerator().generate(counter, 0, 0, 0, NATIVE_N, 7L);
        final double ms = (System.nanoTime() - start) / 1e6;

        int total = 0;
        for (final TreePart p : TreePart.values()) {
            System.out.printf("%-7s %d%n", p, counts[p.ordinal()]);
            total += counts[p.ordinal()];
        }
        System.out.printf("TOTAL   %d  (%.1f ms)%n", total, ms);
    }
}
