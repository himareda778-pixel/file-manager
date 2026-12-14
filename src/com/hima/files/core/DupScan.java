package com.hima.files.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bounded duplicate-file scan (mistakes log defect 10: the old scan hung on a symlink loop).
 * Every walk is bounded three ways at once: a visited set on canonical ids, a depth cap and a
 * deadline. The tree is reached through {@link Tree} so the bounds are proven in a unit test
 * against a fake tree that contains a cycle.
 */
public final class DupScan {

    public interface Tree {
        String id(String path);
        List<String> children(String path);
        boolean isDir(String path);
        long size(String path);
    }

    public static final class Limits {
        public final int maxDepth;
        public final int maxEntries;
        public final long deadlineMs;

        public Limits(int maxDepth, int maxEntries, long deadlineMs) {
            this.maxDepth = maxDepth;
            this.maxEntries = maxEntries;
            this.deadlineMs = deadlineMs;
        }

        public static Limits defaults() {
            return new Limits(64, 200_000, 60_000L);
        }
    }

    public static final class Result {
        public final List<List<String>> groups = new ArrayList<>();
        public int visitedDirs;
        public int files;
        public boolean truncated;
        public boolean timedOut;
    }

    private DupScan() {}

    public static Result find(Tree tree, String root, Limits limits, long startMs) {
        Result r = new Result();
        Set<String> seen = new HashSet<>();
        Map<Long, List<String>> bySize = new HashMap<>();
        Deque<String[]> queue = new ArrayDeque<>();
        queue.add(new String[]{root, "0"});
        seen.add(tree.id(root));
        while (!queue.isEmpty()) {
            String[] cur = queue.poll();
            String dir = cur[0];
            int depth = Integer.parseInt(cur[1]);
            if (depth > limits.maxDepth) { r.truncated = true; continue; }
            if (System.currentTimeMillis() - startMs > limits.deadlineMs) { r.timedOut = true; break; }
            if (r.files > limits.maxEntries) { r.truncated = true; break; }
            r.visitedDirs++;
            for (String child : tree.children(dir)) {
                if (tree.isDir(child)) {
                    String id = tree.id(child);
                    if (!seen.add(id)) continue;
                    queue.add(new String[]{child, Integer.toString(depth + 1)});
                } else {
                    long size = tree.size(child);
                    if (size <= 0) continue;
                    r.files++;
                    List<String> bucket = bySize.get(size);
                    if (bucket == null) { bucket = new ArrayList<>(); bySize.put(size, bucket); }
                    bucket.add(child);
                }
            }
        }
        for (Map.Entry<Long, List<String>> e : bySize.entrySet()) {
            if (e.getValue().size() > 1) r.groups.add(e.getValue());
        }
        return r;
    }
}
