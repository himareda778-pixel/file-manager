import com.hima.files.core.*;

import java.util.*;

/** Plain-JVM tests for the parts that can be proven without a phone. Run: ./tests/run.sh */
public final class CoreTests {
    private static int pass = 0, fail = 0;

    public static void main(String[] a) {
        storageMath();
        arabicNumbers();
        sorting();
        pathSafety();
        uniqueNames();
        duplicateScanBounds();
        System.out.println("\n" + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static void ok(String name, boolean cond, String detail) {
        if (cond) { pass++; System.out.println("  PASS " + name); }
        else { fail++; System.out.println("  FAIL " + name + " — " + detail); }
    }

    static void eq(String name, Object want, Object got) {
        ok(name, Objects.equals(want, got), "want=" + want + " got=" + got);
    }

    static void storageMath() {
        System.out.println("StorageMath");
        // A 128 GB phone reports about 119 GiB of usable filesystem.
        long fsTotal = (long) (119.2 * StorageMath.GIB);
        eq("128 GB phone advertises 128", 128L, StorageMath.advertisedGb(fsTotal));
        eq("advertised bytes are decimal", 128_000_000_000L, StorageMath.advertisedBytes(fsTotal));
        long free = (long) (48.5 * StorageMath.GIB);
        long used = StorageMath.usedBytes(fsTotal, free);
        ok("used = advertised - free", Math.abs(used - (128_000_000_000L - free)) <= 1, "used=" + used);
        float f = StorageMath.usedFraction(fsTotal, free);
        ok("fraction inside 0..1", f > 0.5f && f < 0.8f, "f=" + f);
        eq("64 GB card advertises 64", 64L, StorageMath.advertisedGb((long) (59.5 * StorageMath.GIB)));
        eq("32 GB card advertises 32", 32L, StorageMath.advertisedGb((long) (29.8 * StorageMath.GIB)));
        eq("zero total is safe", 0L, StorageMath.advertisedGb(0));
        eq("zero total fraction", 0f, StorageMath.usedFraction(0, 0));
        ok("free larger than total never goes negative", StorageMath.usedBytes(fsTotal, fsTotal * 2) == 0, "negative");
        // The old bug: 137 GB shown for a 128 GB phone.
        ok("never reports 137 GB for a 128 GB phone", StorageMath.advertisedGb(fsTotal) != 137, "137 again");
    }

    static void arabicNumbers() {
        System.out.println("ArabicNum");
        eq("digits", "١٢٣", ArabicNum.digits("123"));
        eq("decimal separator", "١٢٫٥", ArabicNum.digits("12.5"));
        eq("bytes", "٥١٢ بايت", ArabicNum.size(512));
        eq("kilo", "٢ كيلو", ArabicNum.size(2048));
        eq("mega", "١٫٥ ميجا", ArabicNum.size((long) (1.5 * 1024 * 1024)));
        eq("giga", "١٫٠٠ جيجا", ArabicNum.size(1024L * 1024 * 1024));
        eq("capacity whole units", "١٢٨ جيجا", ArabicNum.capacity(128_000_000_000L));
        eq("percent", "٥٠٪", ArabicNum.percent(0.5f));
        eq("percent clamps", "١٠٠٪", ArabicNum.percent(5f));
    }

    static void sorting() {
        System.out.println("SortSpec");
        eq("default is newest first", "DATE:desc", SortSpec.parse(null).store());
        eq("parse roundtrip", "NAME:asc", SortSpec.parse("NAME:asc").store());
        eq("toggle flips", "DATE:asc", SortSpec.parse("DATE:desc").toggled().store());
        eq("switch to name is A-Z", true, SortSpec.parse("DATE:desc").with(SortSpec.By.NAME).ascending);

        List<Row> rows = new ArrayList<>(Arrays.asList(
                new Row("b.txt", false, 10, 100),
                new Row("folderA", true, 0, 50),
                new Row("a.txt", false, 30, 200)));
        rows.sort(new SortSpec(SortSpec.By.DATE, false).comparator());
        eq("folders first, newest first", "folderA", rows.get(0).name);
        eq("then newest file", "a.txt", rows.get(1).name);
        rows.sort(new SortSpec(SortSpec.By.NAME, true).comparator());
        eq("name A-Z keeps folder first", "folderA", rows.get(0).name);
        eq("name A-Z files", "a.txt", rows.get(1).name);
        rows.sort(new SortSpec(SortSpec.By.SIZE, false).comparator());
        eq("size biggest first", "a.txt", rows.get(1).name);
    }

    static final class Row implements SortSpec.Row {
        final String name; final boolean dir; final long size, date;
        Row(String n, boolean d, long s, long dt) { name = n; dir = d; size = s; date = dt; }
        public boolean isDir() { return dir; }
        public String sortName() { return name; }
        public long sortSize() { return size; }
        public long sortDate() { return date; }
        public String sortType() { return name.substring(name.indexOf('.') + 1); }
    }

    static void pathSafety() {
        System.out.println("PathGuard");
        ok("inside root", PathGuard.inside("/storage/emulated/0", "/storage/emulated/0/DCIM/a.jpg"), "not inside");
        ok("root itself", PathGuard.inside("/storage/emulated/0", "/storage/emulated/0"), "root rejected");
        ok("escape blocked", !PathGuard.inside("/storage/emulated/0", "/storage/emulated/0/../other/x"), "escape allowed");
        ok("sibling prefix blocked", !PathGuard.inside("/storage/emulated/0/DCIM", "/storage/emulated/0/DCIM2/x"), "prefix bug");
        eq("safe name trims", "photos", PathGuard.safeName("  photos  "));
        eq("safe name strips separators", "ab", PathGuard.safeName("a/b"));
        eq("dots rejected", null, PathGuard.safeName(".."));
        eq("empty rejected", null, PathGuard.safeName("   "));
        eq("slash only rejected", null, PathGuard.safeName("///"));
        ok("long name bounded", PathGuard.safeName(repeat("x", 500)).getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 200, "too long");
    }

    static String repeat(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }

    static void uniqueNames() {
        System.out.println("UniqueName");
        Set<String> existing = new HashSet<>(Arrays.asList("report.pdf", "photo.jpg"));
        eq("free name kept", "new.pdf", UniqueName.pick("new.pdf", existing));
        eq("duplicate gets (2)", "report (2).pdf", UniqueName.pick("report.pdf", existing));
        existing.add("report (2).pdf");
        eq("next duplicate gets (3)", "report (3).pdf", UniqueName.pick("report.pdf", existing));
        eq("no extension", "notes (2)", UniqueName.pick("notes", new HashSet<>(Arrays.asList("notes"))));
        eq("case insensitive", "Photo (2).jpg", UniqueName.pick("Photo.jpg", new HashSet<>(Arrays.asList("photo.jpg"))));
    }

    static void duplicateScanBounds() {
        System.out.println("DupScan");
        // A fake tree with a cycle: /a -> /a/loop -> /a
        final Map<String, List<String>> tree = new HashMap<>();
        tree.put("/a", Arrays.asList("/a/loop", "/a/f1", "/a/f2"));
        tree.put("/a/loop", Arrays.asList("/a"));
        tree.put("/a/f1", Collections.<String>emptyList());
        tree.put("/a/f2", Collections.<String>emptyList());
        DupScan.Tree t = new DupScan.Tree() {
            public String id(String p) { return p; }
            public List<String> children(String p) { return tree.getOrDefault(p, Collections.<String>emptyList()); }
            public boolean isDir(String p) { return !p.endsWith("/f1") && !p.endsWith("/f2"); }
            public long size(String p) { return 10; }
        };
        DupScan.Result r = DupScan.find(t, "/a", new DupScan.Limits(64, 1000, 5000), System.currentTimeMillis());
        ok("cycle visited once", r.visitedDirs == 2, "visited=" + r.visitedDirs);
        ok("two same-size files grouped", r.groups.size() == 1 && r.groups.get(0).size() == 2, "groups=" + r.groups.size());

        // Depth cap stops a deep chain.
        final Map<String, List<String>> deep = new HashMap<>();
        for (int i = 0; i < 50; i++) deep.put("/d" + i, Arrays.asList("/d" + (i + 1)));
        DupScan.Tree t2 = new DupScan.Tree() {
            public String id(String p) { return p; }
            public List<String> children(String p) { return deep.getOrDefault(p, Collections.<String>emptyList()); }
            public boolean isDir(String p) { return deep.containsKey(p); }
            public long size(String p) { return 1; }
        };
        DupScan.Result r2 = DupScan.find(t2, "/d0", new DupScan.Limits(5, 1000, 5000), System.currentTimeMillis());
        ok("depth cap marks truncated", r2.truncated, "not truncated");
        ok("depth cap stops walking", r2.visitedDirs <= 7, "visited=" + r2.visitedDirs);

        // Deadline stops a huge tree.
        DupScan.Result r3 = DupScan.find(t2, "/d0", new DupScan.Limits(64, 100000, -1), System.currentTimeMillis());
        ok("deadline marks timed out", r3.timedOut, "neither flag set");
    }
}
