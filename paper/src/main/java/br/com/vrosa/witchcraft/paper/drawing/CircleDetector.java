package br.com.vrosa.witchcraft.paper.drawing;

import br.com.vrosa.airbrush.platform.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class CircleDetector {

    private static final int MIN_SEGMENTS = 8;
    private static final double MIN_RADIUS = 0.25;
    private static final double MAX_RADIUS_DEVIATION = 0.30;
    private static final double JOINT_EPSILON = 1.0e-3;
    private static final int NEAR_DEPTH = 4;

    record Segment(@NotNull Vec3 from, @NotNull Vec3 to, double width) {
    }

    private CircleDetector() {
    }

    static boolean isCircle(@NotNull List<Segment> segments) {
        final int n = segments.size();
        if (n < MIN_SEGMENTS) return false;

        final int e = n * 2;
        final var pos = new Vec3[e];
        final var width = new double[e];
        for (int i = 0; i < n; i++) {
            final var s = segments.get(i);
            pos[2 * i] = s.from();
            pos[2 * i + 1] = s.to();
            width[2 * i] = width[2 * i + 1] = s.width();
        }

        final int[] node = clusterCoincident(pos);
        final int baseCount = distinctCount(node);
        final var basePos = new Vec3[baseCount];
        final var baseWidth = new double[baseCount];
        for (int i = 0; i < e; i++) {
            basePos[node[i]] = pos[i];
            baseWidth[node[i]] = Math.max(baseWidth[node[i]], width[i]);
        }

        final var adjacency = adjacency(node, baseCount, n);
        final var near = nearPairs(adjacency, baseCount);
        final int[] merge = mergeRevisits(basePos, baseWidth, near, baseCount);

        final var corePoints = cyclicCore(node, merge, baseCount, n, pos);
        if (corePoints.size() < MIN_SEGMENTS) return false;

        final Vec3 center = centroid(corePoints);
        final double radius = meanRadius(corePoints, center);
        return radius >= MIN_RADIUS && radiusDeviation(corePoints, center, radius) <= MAX_RADIUS_DEVIATION;
    }

    private static int[] clusterCoincident(@NotNull Vec3[] pos) {
        final int e = pos.length;
        final var parent = unionFind(e);
        for (int i = 0; i < e; i++) {
            for (int j = i + 1; j < e; j++) {
                if (pos[i].distanceSquared(pos[j]) <= JOINT_EPSILON * JOINT_EPSILON) union(parent, i, j);
            }
        }
        final var label = new int[e];
        final var node = new int[e];
        int count = 0;
        for (int i = 0; i < e; i++) {
            final int root = find(parent, i);
            if (label[root] == 0) label[root] = ++count;
            node[i] = label[root] - 1;
        }
        return node;
    }

    private static @NotNull List<List<Integer>> adjacency(int @NotNull [] node, int baseCount, int n) {
        final var adjacency = new ArrayList<List<Integer>>(baseCount);
        for (int b = 0; b < baseCount; b++) adjacency.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            final int a = node[2 * i];
            final int b = node[2 * i + 1];
            adjacency.get(a).add(b);
            adjacency.get(b).add(a);
        }
        return adjacency;
    }

    private static @NotNull Set<Long> nearPairs(@NotNull List<List<Integer>> adjacency, int baseCount) {
        final var near = new HashSet<Long>();
        final var depth = new int[baseCount];
        final var queue = new ArrayDeque<Integer>();
        for (int source = 0; source < baseCount; source++) {
            Arrays.fill(depth, -1);
            depth[source] = 0;
            queue.add(source);
            while (!queue.isEmpty()) {
                final int current = queue.poll();
                if (current != source) near.add(pack(source, current, baseCount));
                if (depth[current] == NEAR_DEPTH) continue;
                for (final int next : adjacency.get(current)) {
                    if (depth[next] < 0) {
                        depth[next] = depth[current] + 1;
                        queue.add(next);
                    }
                }
            }
        }
        return near;
    }

    private static int[] mergeRevisits(@NotNull Vec3[] basePos, double @NotNull [] baseWidth,
                                       @NotNull Set<Long> near, int baseCount) {
        final var merge = unionFind(baseCount);
        for (int u = 0; u < baseCount; u++) {
            for (int v = u + 1; v < baseCount; v++) {
                if (near.contains(pack(u, v, baseCount))) continue;
                final double tol = (baseWidth[u] + baseWidth[v]) / 2 + JOINT_EPSILON;
                if (basePos[u].distanceSquared(basePos[v]) <= tol * tol) union(merge, u, v);
            }
        }
        return merge;
    }

    private static @NotNull List<Vec3> cyclicCore(int @NotNull [] node, int @NotNull [] merge,
                                                  int baseCount, int n, @NotNull Vec3[] pos) {
        final var degree = new int[baseCount];
        final var incident = new ArrayList<List<Integer>>(baseCount);
        for (int b = 0; b < baseCount; b++) incident.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            final int a = find(merge, node[2 * i]);
            final int b = find(merge, node[2 * i + 1]);
            degree[a]++;
            degree[b]++;
            incident.get(a).add(i);
            incident.get(b).add(i);
        }

        final var dead = new boolean[baseCount];
        final var active = new boolean[n];
        Arrays.fill(active, true);
        final var queue = new ArrayDeque<Integer>();
        for (int b = 0; b < baseCount; b++) {
            if (find(merge, b) == b && degree[b] <= 1) queue.add(b);
        }
        while (!queue.isEmpty()) {
            final int root = queue.poll();
            if (dead[root]) continue;
            dead[root] = true;
            for (final int edge : incident.get(root)) {
                if (!active[edge]) continue;
                active[edge] = false;
                final int a = find(merge, node[2 * edge]);
                final int other = a == root ? find(merge, node[2 * edge + 1]) : a;
                if (--degree[other] <= 1 && !dead[other]) queue.add(other);
            }
        }

        final var core = new ArrayList<Vec3>();
        for (int i = 0; i < pos.length; i++) {
            if (!dead[find(merge, node[i])]) core.add(pos[i]);
        }
        return core;
    }

    private static long pack(int a, int b, int baseCount) {
        return (long) Math.min(a, b) * baseCount + Math.max(a, b);
    }

    private static int[] unionFind(int size) {
        final var parent = new int[size];
        for (int i = 0; i < size; i++) parent[i] = i;
        return parent;
    }

    private static int find(int @NotNull [] parent, int index) {
        if (parent[index] != index) parent[index] = find(parent, parent[index]);
        return parent[index];
    }

    private static void union(int @NotNull [] parent, int a, int b) {
        final int rootA = find(parent, a);
        final int rootB = find(parent, b);
        if (rootA != rootB) parent[rootA] = rootB;
    }

    private static int distinctCount(int @NotNull [] node) {
        int max = -1;
        for (final int id : node) max = Math.max(max, id);
        return max + 1;
    }

    private static @NotNull Vec3 centroid(@NotNull List<Vec3> points) {
        double x = 0, y = 0, z = 0;
        for (final var p : points) {
            x += p.x();
            y += p.y();
            z += p.z();
        }
        final int n = points.size();
        return new Vec3(x / n, y / n, z / n);
    }

    private static double meanRadius(@NotNull List<Vec3> points, @NotNull Vec3 center) {
        double sum = 0;
        for (final var p : points) sum += Math.sqrt(p.distanceSquared(center));
        return sum / points.size();
    }

    private static double radiusDeviation(@NotNull List<Vec3> points, @NotNull Vec3 center, double radius) {
        double sumSquared = 0;
        for (final var p : points) {
            final double diff = Math.sqrt(p.distanceSquared(center)) - radius;
            sumSquared += diff * diff;
        }
        return Math.sqrt(sumSquared / points.size()) / radius;
    }
}
