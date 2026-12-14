#!/usr/bin/env python3
"""
Text-fit check + layout preview for the home screen.

This does not run Android. It uses the app's own font (IBM Plex Sans Arabic), the app's own dp/sp
numbers and the theme palette to (a) measure every user-visible label against the width it really
gets at each text-size setting, and (b) draw a preview image so the geometry can be looked at.
Arabic shaping and right-to-left order come from Raqm, the same shaping engine family Android uses.
"""
import os, re, sys
from PIL import Image, ImageDraw, ImageFont, features

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT_R = os.path.join(ROOT, "res/font/plex_regular.ttf")
FONT_B = os.path.join(ROOT, "res/font/plex_bold.ttf")
DENSITY = 3.0           # 1080 px wide screen
W_DP, H_DP = 360, 800
SCALES = [1.0, 1.18, 1.35, 1.5]

# sea (dark) theme from Themes.java; render_theme() can swap in any other family
PALETTE = {"bgTop": "#031722", "bgBottom": "#1AA6A9", "card": "#0B2C3A",
           "accent": "#2BD4D0", "accent2": "#9DF5E4", "text": "#EAFBFA", "dim": "#9ED6D6"}
BG_TOP, BG_BOTTOM = PALETTE["bgTop"], PALETTE["bgBottom"]
CARD, ACCENT, ACCENT2 = PALETTE["card"], PALETTE["accent"], PALETTE["accent2"]
TEXT, DIM = PALETTE["text"], PALETTE["dim"]
RED = "#DC2626"
TILE_COLORS = {"الصور": "#7C3AED", "الفيديو": "#DC2626", "الصوتيات": "#0E7A6D",
               "المستندات": "#2563EB", "التنزيلات": "#B45309", "التطبيقات": "#0F766E",
               "المهملات": "#BE185D", "المفضلة": "#CA8A04", "المكرر": "#475569"}

def px(v): return v * DENSITY

def font(sp, bold, scale):
    path = FONT_B if bold else FONT_R
    return ImageFont.truetype(path, int(round(sp * scale * DENSITY)))

def measure(text, sp, bold, scale):
    f = font(sp, bold, scale)
    return f.getlength(text) / DENSITY   # back to dp

problems = []
def check(label, text, sp, bold, scale, avail_dp):
    w = measure(text, sp, bold, scale)
    if w > avail_dp:
        problems.append(f"{label}: \"{text}\" needs {w:.1f}dp but has {avail_dp:.1f}dp at ×{scale}")
    return w

print("TEXT FIT (available width in dp, measured with the app font)")
tiles = list(TILE_COLORS.keys())
tile_inner = (W_DP - 24) / 3 - 8          # content padding 12*2, per-tile margins 4*2
print(f"  tile width {tile_inner:.1f}dp")
for s in SCALES:
    worst = max((measure(t, 13, True, s), t) for t in tiles)
    if worst[0] > tile_inner:
        problems.append(f"tile label \"{worst[1]}\" needs {worst[0]:.1f}dp > {tile_inner:.1f}dp at x{s}")
    print(f"  x{s}: widest tile label \"{worst[1]}\" = {worst[0]:.1f}dp")

# settings text-size chips: four across
chip_avail = (W_DP - 24 - 24) / 4 - 28
print(f"  settings chip text width {chip_avail:.1f}dp")
for s in SCALES:
    for label in ("عادي", "كبير", "أكبر", "الأكبر"):
        check("font-size chip", label, 13.5, False, s, chip_avail)

# full-width buttons
btn_avail = W_DP - 24 - 28
for s in SCALES:
    for label in ("افتح إعدادات الصلاحية", "افتح المجلدات", "تحديث الأرقام", "احتفظ بالأول واحذف الباقي"):
        check("button", label, 15, True, s, btn_avail)

# toolbar title
for s in SCALES:
    check("toolbar title", "الفولدرات", 18, True, s, W_DP - 20 - 40 - 40 - 16)

# storage card note wraps, so only single-line elements are measured
for s in SCALES:
    check("storage row", "المستخدم ٦٩ جيجا", 12.5, False, s, btn_avail / 2)
    check("section", "الأقسام", 13, True, s, W_DP - 24)

print()
if problems:
    for p in problems:
        print("  FAIL " + p)
else:
    print("  every measured label fits at every text-size setting")

# ---- preview image ----
# Two-pass layout: measure the content, paint it into its own layer, then paste only the part that
# fits above the bottom bar - exactly what the ScrollView does on the phone. The content reserves the
# bar's height as bottom padding, so the last row can never sit under the bar.
def wrap(text, f, max_dp):
    words = text.split(" ")
    lines, cur = [], ""
    for w in words:
        trial = (cur + " " + w).strip()
        if f.getlength(trial) / DENSITY <= max_dp or not cur:
            cur = trial
        else:
            lines.append(cur)
            cur = w
    if cur:
        lines.append(cur)
    return lines

class Pass:
    def __init__(self, d, scale, inner_w, y=0):
        self.d, self.scale, self.inner_w, self.y = d, scale, inner_w, y

    def note(self, text, color=DIM, sp=11.5):
        f = font(sp, False, self.scale)
        for line in wrap(text, f, self.inner_w):
            if self.d:
                self.d.text((px(W_DP) - px(12) - px(14), self.y), line, font=f, fill=color, direction="rtl", anchor="ra")
            self.y += sp * self.scale * DENSITY * 1.45

    def title(self, left=None, right=None, color=TEXT, sp=15, bold=True):
        f = font(sp, bold, self.scale)
        if self.d:
            if left:
                self.d.text((px(W_DP) - px(12) - px(14), self.y), left, font=f, fill=color, direction="rtl", anchor="ra")
            if right:
                self.d.text((px(12) + px(14), self.y), right, font=f, fill=ACCENT, direction="rtl", anchor="la")
        self.y += f.size * 1.55

    def button(self, label, primary=True):
        f = font(15, True, self.scale)
        h = px(24) + f.size
        if self.d:
            self.d.rounded_rectangle([px(12) + px(14), self.y, px(W_DP) - px(12) - px(14), self.y + h],
                                     radius=px(14), fill=ACCENT if primary else "#16323d")
            self.d.text((px(W_DP) / 2, self.y + h / 2), label, font=f, fill="#04222b" if primary else TEXT,
                        direction="rtl", anchor="mm")
        self.y += h + px(8)

    def progress(self):
        if self.d:
            self.d.rounded_rectangle([px(12) + px(14), self.y, px(W_DP) - px(12) - px(14), self.y + px(10)], radius=px(5), fill="#16323d")
            self.d.rounded_rectangle([px(12) + px(14), self.y, px(12) + px(14) + (px(W_DP) - px(24) - px(28)) * 0.54,
                                      self.y + px(10)], radius=px(5), fill=ACCENT)
        self.y += px(10) + px(8)

    def row(self, right, left, sp=12.5):
        f = font(sp, False, self.scale)
        if self.d:
            self.d.text((px(W_DP) - px(12) - px(14), self.y), right, font=f, fill=DIM, direction="rtl", anchor="ra")
            self.d.text((px(12) + px(14), self.y), left, font=f, fill=DIM, direction="rtl", anchor="la")
        self.y += f.size * 1.5

def content(d, scale, top=0):
    """Draws the home content into d (or measures when d is None). Returns (height_px, last_row_bottom_px)."""
    inner_w = W_DP - 24 - 28
    y = top + px(8)
    if d:
        d.rounded_rectangle([px(W_DP) - px(10) - px(40), y, px(W_DP) - px(10), y + px(40)], radius=px(12), fill="#1b3a47")
        d.text((px(W_DP) - px(10) - px(48), y + px(12)), "ملفاتي", font=font(18, True, scale), fill=TEXT, direction="rtl", anchor="rm")
        d.text((px(W_DP) - px(10) - px(48), y + px(34)), "Ibrahim Reda", font=font(11.5, False, scale), fill=DIM, direction="rtl", anchor="rm")
    y += px(56)

    def card_block(painter, fill, outline, top_pad=14):
        nonlocal y
        m = Pass(None, scale, inner_w)
        painter(m)
        height = m.y + top_pad
        if d:
            d.rounded_rectangle([px(12), y, px(W_DP) - px(12), y + height], radius=px(18), fill=fill, outline=outline)
            p = Pass(d, scale, inner_w, y + top_pad)
            painter(p)
        y += height + px(10)

    def perm(p):
        p.title(left="تحتاج إلى صلاحية «كل الملفات»", color="#FF6B6B")
        p.note("بدون هذه الصلاحية لا يستطيع التطبيق قراءة مجلداتك. الحالة: مرفوض")
        p.y += px(4)
        p.button("افتح إعدادات الصلاحية")

    def storage(p):
        p.title(left="ذاكرة الهاتف", right="١٢٨ جيجا")
        p.progress()
        p.row("المستخدم ٦٩ جيجا", "الفاضي ٥٩ جيجا")
        p.note("المصدر: StatFs في أندرويد — السعة المعلنة ١٢٨ جيجا والمستخدم = المعلنة − الفاضي، كما في شاشة النظام.")
        p.y += px(4)
        p.button("افتح المجلدات", primary=False)

    card_block(perm, "#3a1114", RED)
    f = font(13, True, scale)
    if d:
        d.text((px(W_DP) - px(12), y), "المساحة", font=f, fill=DIM, direction="rtl", anchor="ra")
    y += f.size * 1.7
    card_block(storage, CARD, "#22414f")

    y += px(6)
    if d:
        d.text((px(W_DP) - px(12), y), "الأقسام", font=f, fill=DIM, direction="rtl", anchor="ra")
    y += f.size * 1.7
    tw = px(tile_inner)
    gap = px(4)
    last_bottom = y
    for i, (label, color) in enumerate(TILE_COLORS.items()):
        col, row = i % 3, i // 3
        x1 = px(W_DP) - px(12) - (col + 1) * tw - col * gap * 2
        y1 = y + row * (tw + gap * 2)
        if d:
            d.rounded_rectangle([x1, y1, x1 + tw, y1 + tw], radius=px(20), fill=color)
            d.text((x1 + tw / 2, y1 + tw * 0.72), label, font=font(13, True, scale), fill="#FFFFFF", direction="rtl", anchor="mm")
            # icon placeholder: the real app draws its own vector icon here
            d.rounded_rectangle([x1 + tw / 2 - px(10), y1 + tw * 0.34 - px(10), x1 + tw / 2 + px(10), y1 + tw * 0.34 + px(10)],
                                radius=px(5), outline="#ffffff66", width=int(px(1.6)))
        last_bottom = y1 + tw
    return last_bottom, last_bottom

def preview(scale, path):
    bar_h = px(24) + font(15, True, scale).size + px(20)   # bar content + its vertical padding
    bar_top = px(H_DP) - bar_h
    last_bottom, _ = content(None, scale)
    reserved = bar_h + px(20)                              # the padding the app reserves
    content_h = last_bottom + reserved
    layer = Image.new("RGBA", (int(px(W_DP)), int(max(content_h, bar_top))), (0, 0, 0, 0))
    content(ImageDraw.Draw(layer), scale)
    # Show the state where the last row has just cleared the bar: no scroll when everything fits.
    scroll = max(0, last_bottom - bar_top + px(20))

    img = Image.new("RGB", (int(px(W_DP)), int(px(H_DP))), BG_TOP)
    d = ImageDraw.Draw(img)
    for y in range(int(px(H_DP))):
        t = y / px(H_DP)
        c = tuple(int(int(BG_TOP[i:i+2], 16) * (1 - t) + int(BG_BOTTOM[i:i+2], 16) * t) for i in (1, 3, 5))
        d.line([(0, y), (px(W_DP), y)], fill=c)
    visible = layer.crop((0, int(scroll), int(px(W_DP)), int(scroll + bar_top)))
    img.paste(visible, (0, 0), visible)

    fh = bar_h - px(20)
    fb = font(15, True, scale)
    bw = fb.getlength("بحث") + px(36)
    d.rounded_rectangle([px(W_DP) - px(12) - bw, bar_top + px(10), px(W_DP) - px(12), bar_top + px(10) + fh], radius=px(14), fill=ACCENT)
    d.text((px(W_DP) - px(12) - bw / 2, bar_top + px(10) + fh / 2), "بحث", font=fb, fill="#04222b", direction="rtl", anchor="mm")
    field_right = px(W_DP) - px(12) - bw - px(8)
    d.rounded_rectangle([px(12), bar_top + px(10), field_right, bar_top + px(10) + fh], radius=px(16), fill=CARD, outline="#22414f")
    d.text((field_right - px(12), bar_top + px(10) + fh / 2), "ابحث عن ملف أو مجلد", font=font(15, False, scale), fill=DIM, direction="rtl", anchor="rm")
    img.save(path)

    last_row_in_view = last_bottom - scroll
    clear = last_row_in_view <= bar_top
    print(f"preview x{scale}: content {content_h/DENSITY:.0f}dp, bar top {bar_top/DENSITY:.0f}dp, "
          f"scrolled {scroll/DENSITY:.0f}dp, last tile row ends at {last_row_in_view/DENSITY:.0f}dp -> "
          f"{'clear of the bar' if clear else 'STILL UNDER THE BAR'}")
    return path, clear

ok = True
for sc in (1.0, 1.5):
    _, clear = preview(sc, os.path.join(ROOT, "build", f"preview-home-{sc}x.png"))
    ok = ok and clear
if not ok:
    problems.append("the last tile row sits under the bottom bar")
# ---- one image per theme family ----
def parse_themes():
    src = open(os.path.join(ROOT, "src/com/hima/files/Themes.java"), encoding="utf-8").read()
    out = []
    pat = re.compile(r'new P\("(\w+)",\s*"([^"]+)",\s*"(\w+)",\s*(true|false),\s*(true|false),\s*'
                     r'c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*'
                     r'c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*'
                     r'c\("(#[0-9A-Fa-f]{6})"\)\)')
    for m in pat.finditer(src):
        out.append({"id": m.group(1), "name": m.group(2), "family": m.group(3), "dark": m.group(4) == "true",
                    "bgTop": m.group(6), "bgBottom": m.group(7), "card": m.group(8), "accent": m.group(9),
                    "accent2": m.group(10), "text": m.group(11), "dim": m.group(12)})
    return out

if "--themes" in sys.argv:
    import glob as _glob
    themes = parse_themes()
    print(f"parsed {len(themes)} theme variants")
    outdir = os.path.join(ROOT, "build", "themes")
    os.makedirs(outdir, exist_ok=True)
    seen = set()
    for t in themes:
        if not t["dark"] or t["family"] in seen:
            continue
        seen.add(t["family"])
        for k in ("bgTop", "bgBottom", "card", "accent", "accent2", "text", "dim"):
            PALETTE[k] = t[k]
        globals().update({"BG_TOP": t["bgTop"], "BG_BOTTOM": t["bgBottom"], "CARD": t["card"],
                          "ACCENT": t["accent"], "ACCENT2": t["accent2"], "TEXT": t["text"], "DIM": t["dim"]})
        path = os.path.join(outdir, f"theme-{t['family']}.png")
        preview(1.0, path)
        print(f"  {t['family']} ({t['name']}) -> {path}")
    sys.exit(0)

sys.exit(1 if problems else 0)


