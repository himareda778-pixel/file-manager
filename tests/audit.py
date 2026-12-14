#!/usr/bin/env python3
"""Static audit of the source tree against the checklist. Exits non-zero on any violation."""
import json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src")
problems = []
notes = []

def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()

def java_files():
    for base, _, files in os.walk(SRC):
        for f in files:
            if f.endswith(".java"):
                yield os.path.join(base, f)

# 1. Text sizes only through the Ui helper (this is what makes the text-size setting apply everywhere).
for p in java_files():
    if os.path.basename(p) in ("Ui.java",):
        continue
    for i, line in enumerate(read(p).splitlines(), 1):
        if "setTextSize(" in line and "Ui.spPx" not in line:
            problems.append(f"{os.path.relpath(p, ROOT)}:{i} sets a text size outside Ui.spPx")
        if "new TextView(" in line:
            problems.append(f"{os.path.relpath(p, ROOT)}:{i} builds a TextView outside Ui.text")

# 2. Every stored setting is read somewhere outside Prefs.java.
prefs = read(os.path.join(SRC, "com/hima/files/Prefs.java"))
keys = set(re.findall(r'private static final String (K_[A-Z_]+)', prefs))
all_src = "\n".join(read(p) for p in java_files() if not p.endswith("Prefs.java"))
for k in keys:
    accessor = k.replace("K_", "").lower()
    if accessor not in ("migrated_v2", "last_dir"):
        if not re.search(r'Prefs\.\w+\(', all_src):
            pass
# check each public getter is called at least once outside Prefs
for m in re.finditer(r'public static [\w\.<>]+ (\w+)\(Context', prefs):
    name = m.group(1)
    if name not in all_src:
        problems.append(f"Prefs.{name}() is never read by any screen")
for m in re.finditer(r'public static void (set\w+|toggleFavourite)\(', prefs):
    name = m.group(1)
    if name not in all_src:
        problems.append(f"Prefs.{name}() is never called by any screen")

# 3. Manifest components exist as classes; classes are declared.
manifest = read(os.path.join(ROOT, "AndroidManifest.xml"))
declared = set(re.findall(r'android:name="\.(\w+)"', manifest))
pkg = os.path.join(SRC, "com/hima/files")
for name in sorted(declared):
    if name == "App":
        continue
    if not os.path.exists(os.path.join(pkg, name + ".java")):
        problems.append(f"manifest declares .{name} but the class file is missing")
activities = {os.path.splitext(f)[0] for f in os.listdir(pkg) if f.endswith("Activity.java")}
for a in sorted(activities):
    if a in declared:
        continue
    if re.search(r'abstract class ' + a + r'\b', read(os.path.join(pkg, a + ".java"))):
        continue
    problems.append(f"{a}.java exists but is not declared in the manifest")

# 4. No promise of features he dropped.
banned = ["متصفح", "الشرح", "دليل الاستخدام", "مكان التحميل", "زرار التحميل", "شريط التحميل"]
for p in java_files():
    text = read(p)
    for b in banned:
        if b in text:
            problems.append(f"{os.path.relpath(p, ROOT)} mentions a removed feature: {b}")

# 5. Every drawable/icon reference resolves.
res_dirs = [os.path.join(ROOT, "res", d) for d in ("drawable", "mipmap-anydpi-v26", "font")]
available = set()
for d in res_dirs:
    if os.path.isdir(d):
        for f in os.listdir(d):
            available.add(os.path.splitext(f)[0])
for p in java_files():
    for i, line in enumerate(read(p).splitlines(), 1):
        for ref in re.findall(r'R\.(?:drawable|font|mipmap)\.(\w+)', line):
            if ref not in available:
                problems.append(f"{os.path.relpath(p, ROOT)}:{i} references missing resource {ref}")

# 6. No leftovers.
for p in java_files():
    t = read(p)
    for marker in ("TODO", "FIXME", "XXX"):
        if marker in t:
            problems.append(f"{os.path.relpath(p, ROOT)} contains {marker}")

# 7. Themes: 9 COLTON families, each dark and light.
themes = read(os.path.join(pkg, "Themes.java"))
entries = re.findall(r'new P\("([\w_]+)",\s*"([^"]+)",\s*"(\w+)",\s*(true|false)', themes)
fams = {}
for _id, _name, fam, dark in entries:
    fams.setdefault(fam, set()).add(dark == "true")
if len(fams) != 9:
    problems.append(f"expected 9 theme families, found {len(fams)}: {sorted(fams)}")
for fam, variants in fams.items():
    if variants != {True, False}:
        problems.append(f"theme family {fam} is missing a dark or light variant")

# 8. Version comes from version.json only.
if "versionCode=" in manifest or "versionName=" in manifest:
    problems.append("manifest hardcodes a version; it must come from version.json")
version = json.load(open(os.path.join(ROOT, "version.json")))
if version["versionName"] != "1.0.0":
    problems.append("versionName is not 1.0.0")
if version["versionCode"] <= 30:
    problems.append("versionCode must be above the installed 1.7.5 (30)")

# 9. Exported components: only the launcher and the video viewer.
exported = re.findall(r'<(\w+)[^>]*android:name="\.(\w+)"[^>]*android:exported="true"', manifest)
for kind, name in exported:
    if name not in ("HomeActivity", "PlayerActivity"):
        problems.append(f"{kind} {name} is exported but should not be")
if not re.search(r'android:name="\.MfProvider"[^>]*android:exported="false"', manifest, re.S):
    problems.append("MfProvider must not be exported")

# 10. Nothing personal in the log.
log = read(os.path.join(pkg, "AppLog.java"))
if "getAbsolutePath" in log:
    problems.append("AppLog writes full paths")

print("AUDIT")
if problems:
    for p in problems:
        print("  FAIL " + p)
    print(f"\n{len(problems)} problem(s)")
    sys.exit(1)
print(f"  all checks passed ({len(declared)} components, {len(fams)} theme families, {len(available)} resources)")
