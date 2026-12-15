#!/usr/bin/env python3
"""
Text-fit check + layout preview for the home screen.

This does not run Android. It uses the app's own font (IBM Plex Sans Arabic), the app's own dp/sp
numbers and the theme palette to (a) measure every user-visible label against the width it really
gets at each text-size setting, and (b) draw a preview image so the geometry can be looked at.
Arabic shaping and right-to-left order come from Raqm, the same shaping engine family Android uses.
"""
import os, re, sys, math
from PIL import ImageChops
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

# ---- rendering: glass surfaces + animated backdrop ----
# The numbers come from the app itself: palettes from Themes.java, glass from Glass.java, gradient
# stops and ribbons from Backdrop.java. Nothing here is a hand-picked colour.
def app_constants():
    src = open(os.path.join(ROOT, "src/com/hima/files/Glass.java"), encoding="utf-8").read()
    out = {}
    for name in ("WEIGHT", "CARD_ALPHA", "CARD_SHEEN", "CARD_BORDER", "TILE_ALPHA", "TILE_SHEEN", "TILE_BORDER"):
        m = re.search(name + r'\s*=\s*([0-9.]+)f', src)
        out[name] = float(m.group(1)) if m else 0.0
    bsrc = open(os.path.join(ROOT, "src/com/hima/files/Backdrop.java"), encoding="utf-8").read()
    m = re.search(r'STOPS\s*=\s*\{([^}]*)\}', bsrc)
    out["STOPS"] = [float(x.strip().rstrip("f")) for x in m.group(1).split(",") if x.strip()]
    out["BLOOM_AT"] = float(re.search(r'BLOOM_AT\s*=\s*([0-9.]+)f', bsrc).group(1))
    out["BLOOM_ALPHA"] = float(re.search(r'BLOOM_ALPHA\s*=\s*([0-9.]+)f', bsrc).group(1))
    out["BLOOM_RADIUS"] = float(re.search(r'BLOOM_RADIUS\s*=\s*([0-9.]+)f', bsrc).group(1))
    m = re.search(r'BANDS\s*=\s*\{(.*?)\};', bsrc, re.S)
    bands = []
    for row in re.findall(r'\{([^}]*)\}', m.group(1)):
        bands.append([float(x.strip().rstrip("f")) for x in row.split(",")])
    out["BANDS"] = bands
    # the app applies WEIGHT inside Glass.surface; mirror it here so an image never lies
    w = out.get("WEIGHT", 1.0)
    for key in ("CARD_ALPHA", "TILE_ALPHA"):
        out[key] = 1.0 - (1.0 - out[key]) / w
    for key in ("CARD_SHEEN", "CARD_BORDER", "TILE_SHEEN", "TILE_BORDER"):
        out[key] = out[key] * w
    return out

C = app_constants()

def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))

def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))

def draw_backdrop(size, pal, phase):
    W, H = size
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    top, bottom = rgb(pal["bgTop"]), rgb(pal["bgBottom"])
    stops = C["STOPS"]
    for y in range(H):
        f = y / H
        for i in range(len(stops) - 1):
            if stops[i] <= f <= stops[i + 1]:
                t = (f - stops[i]) / max(1e-6, stops[i + 1] - stops[i])
                d.line([(0, y), (W, y)], fill=mix(mix(bottom, top, 1 - stops[i]), mix(bottom, top, 1 - stops[i + 1]), t))
                break
    # bloom
    r = int(H * C["BLOOM_RADIUS"])
    g = Image.radial_gradient("L").resize((r * 2, r * 2)).point(lambda v: 255 - v)
    g = g.point(lambda v: int(v * C["BLOOM_ALPHA"]))
    bloom = Image.new("RGB", (r * 2, r * 2), rgb(pal["accent"]))
    box = (int(W * 0.68) - r, int(H * C["BLOOM_AT"]) - r)
    img.paste(bloom, box, g)
    # ribbons
    for i, b in enumerate(C["BANDS"]):
        y0, amp, length, speed, off, alpha = b
        base, a = H * y0, H * amp
        col = rgb(pal["accent"] if i % 2 == 0 else pal["accent2"])
        # soft band: alpha fades in above the curve and out below it, like Backdrop's 3-stop gradient
        layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ld = ImageDraw.Draw(layer)
        top_y, bot_y = base - a, base + a * 2.2
        for y in range(max(0, int(top_y)), min(H, int(bot_y))):
            t = (y - top_y) / max(1e-6, bot_y - top_y)
            if t < 0.34:
                fa = alpha * (t / 0.34)
            else:
                fa = alpha * (1 - (t - 0.34) / 0.66)
            ld.line([(0, y), (W, y)], fill=col + (int(fa),))
        mask = Image.new("L", (W, H), 0)
        md = ImageDraw.Draw(mask)
        pts = [(0, base + a * 2.2)]
        for x in range(0, W + 12, 12):
            k = 2 * math.pi / (W * length)
            pts.append((x, base + a * math.sin(x * k + phase * speed * 6.28 + off)))
        pts += [(W, base + a * 2.2)]
        md.polygon(pts, fill=255)
        layer.putalpha(ImageChops.multiply(layer.getchannel("A"), mask))
        img = Image.alpha_composite(img.convert("RGBA"), layer).convert("RGB")
    return img

def glass(img, rect, radius, base, fill_a, sheen_a, border_a):
    W, H = img.size
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle(rect, radius=radius, fill=rgb(base) + (int(255 * fill_a),))
    img = Image.alpha_composite(img.convert("RGBA"), layer)
    y0, y1 = int(rect[1]), int(rect[3])
    sa = Image.new("L", (W, H), 0)
    sd = ImageDraw.Draw(sa)
    for y in range(y0, y1):
        t = (y - y0) / max(1, y1 - y0)
        sd.line([(rect[0], y), (rect[2], y)], fill=int(255 * sheen_a * (1 - t) ** 1.6))
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle(rect, radius=radius, fill=255)
    sa = ImageChops.multiply(sa, mask)
    sheen = Image.new("RGBA", (W, H), (255, 255, 255, 0))
    sheen.putalpha(sa)
    img = Image.alpha_composite(img, sheen)
    edge = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(edge).rounded_rectangle(rect, radius=radius,
                                           outline=(255, 255, 255, int(255 * border_a)),
                                           width=max(1, int(px(0.8))))
    return Image.alpha_composite(img, edge).convert("RGB")

class Pass:
    def __init__(self, img, d, scale, inner_w, y=0):
        self.img, self.d, self.scale, self.inner_w, self.y = img, d, scale, inner_w, y

    def note(self, text, color=None, sp=11.5):
        f = font(sp, False, self.scale)
        for line in wrap(text, f, self.inner_w):
            if self.d:
                self.d.text((px(W_DP) - px(12) - px(14), self.y), line, font=f,
                            fill=color or PALETTE["dim"], direction="rtl", anchor="ra")
            self.y += sp * self.scale * DENSITY * 1.45

    def title(self, left=None, right=None, color=None, sp=15, bold=True):
        f = font(sp, bold, self.scale)
        if self.d:
            if left:
                self.d.text((px(W_DP) - px(12) - px(14), self.y), left, font=f,
                            fill=color or PALETTE["text"], direction="rtl", anchor="ra")
            if right:
                self.d.text((px(12) + px(14), self.y), right, font=f, fill=PALETTE["accent"], direction="rtl", anchor="la")
        self.y += f.size * 1.55

    def button(self, label, primary=True):
        f = font(15, True, self.scale)
        h = px(24) + f.size
        if self.d:
            rect = [px(12) + px(14), self.y, px(W_DP) - px(12) - px(14), self.y + h]
            self.img = glass(self.img, rect, px(14), PALETTE["accent"] if primary else PALETTE["card"],
                             0.85 if primary else 0.35, 0.22, 0.28)
            self.d = ImageDraw.Draw(self.img)
            self.d.text((px(W_DP) / 2, self.y + h / 2), label, font=f,
                        fill=Ui_on(PALETTE["accent"]) if primary else PALETTE["text"],
                        direction="rtl", anchor="mm")
        self.y += h + px(8)

    def progress(self):
        if self.d:
            self.d.rounded_rectangle([px(12) + px(14), self.y, px(W_DP) - px(12) - px(14), self.y + px(10)],
                                     radius=px(5), fill=rgb(PALETTE["card"]))
            self.d.rounded_rectangle([px(12) + px(14), self.y,
                                      px(12) + px(14) + (px(W_DP) - px(24) - px(28)) * 0.54, self.y + px(10)],
                                     radius=px(5), fill=rgb(PALETTE["accent"]))
        self.y += px(10) + px(8)

    def row(self, right, left, sp=12.5):
        f = font(sp, False, self.scale)
        if self.d:
            self.d.text((px(W_DP) - px(12) - px(14), self.y), right, font=f, fill=PALETTE["dim"], direction="rtl", anchor="ra")
            self.d.text((px(12) + px(14), self.y), left, font=f, fill=PALETTE["dim"], direction="rtl", anchor="la")
        self.y += f.size * 1.5

def Ui_on(hexcolor):
    r, g, b = rgb(hexcolor)
    return "#141414" if (0.299 * r + 0.587 * g + 0.114 * b) > 150 else "#FFFFFF"

def wrap(text, f, max_dp):
    words, lines, cur = text.split(" "), [], ""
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

def home(scale, pal, phase, bar_h_dp):
    PALETTE.update(pal)
    img = draw_backdrop((int(px(W_DP)), int(px(H_DP))), pal, phase)
    d = ImageDraw.Draw(img)
    inner_w = W_DP - 24 - 28
    y = px(8)
    d.rounded_rectangle([px(W_DP) - px(10) - px(40), y, px(W_DP) - px(10), y + px(40)], radius=px(12),
                        fill=rgb(pal["card"]))
    d.text((px(W_DP) - px(10) - px(48), y + px(12)), "ملفاتي", font=font(18, True, scale), fill=pal["text"], direction="rtl", anchor="rm")
    d.text((px(W_DP) - px(10) - px(48), y + px(34)), "Ibrahim Reda", font=font(11.5, False, scale), fill=pal["dim"], direction="rtl", anchor="rm")
    y += px(56)

    def card_block(painter, base, fill_a, sheen, border, top_pad=14):
        nonlocal img, d, y
        m = Pass(img, None, scale, inner_w)
        painter(m)
        height = m.y + top_pad
        img = glass(img, [px(12), y, px(W_DP) - px(12), y + height], px(18), base, fill_a, sheen, border)
        d = ImageDraw.Draw(img)
        p = Pass(img, d, scale, inner_w, y + top_pad)
        painter(p)
        img, d = p.img, ImageDraw.Draw(p.img)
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

    card_block(perm, "#3a1114", C["CARD_ALPHA"], C["CARD_SHEEN"], C["CARD_BORDER"])
    f = font(13, True, scale)
    d.text((px(W_DP) - px(12), y), "المساحة", font=f, fill=pal["dim"], direction="rtl", anchor="ra")
    y += f.size * 1.7
    card_block(storage, pal["card"], C["CARD_ALPHA"], C["CARD_SHEEN"], C["CARD_BORDER"])

    y += px(6)
    d.text((px(W_DP) - px(12), y), "الأقسام", font=f, fill=pal["dim"], direction="rtl", anchor="ra")
    y += f.size * 1.7
    tw, gap = px(tile_inner), px(4)
    last_bottom = y
    for i, (label, color) in enumerate(TILE_COLORS.items()):
        col, row = i % 3, i // 3
        x1 = px(W_DP) - px(12) - (col + 1) * tw - col * gap * 2
        y1 = y + row * (tw + gap * 2)
        img = glass(img, [x1, y1, x1 + tw, y1 + tw], px(20), color,
                    C["TILE_ALPHA"], C["TILE_SHEEN"], C["TILE_BORDER"])
        d = ImageDraw.Draw(img)
        d.text((x1 + tw / 2, y1 + tw * 0.72), label, font=font(13, True, scale), fill="#FFFFFF", direction="rtl", anchor="mm")
        d.rounded_rectangle([x1 + tw / 2 - px(10), y1 + tw * 0.34 - px(10),
                             x1 + tw / 2 + px(10), y1 + tw * 0.34 + px(10)],
                            radius=px(5), outline="#ffffff88", width=int(px(1.6)))
        last_bottom = y1 + tw
    bar_top = px(H_DP) - bar_h_dp
    # bottom search bar, glass too
    fh = bar_h_dp - px(20)
    fb = font(15, True, scale)
    bw = fb.getlength("بحث") + px(36)
    img = glass(img, [px(W_DP) - px(12) - bw, bar_top + px(10), px(W_DP) - px(12), bar_top + px(10) + fh],
                px(14), pal["accent"], 0.85, 0.22, 0.28)
    d = ImageDraw.Draw(img)
    d.text((px(W_DP) - px(12) - bw / 2, bar_top + px(10) + fh / 2), "بحث", font=fb,
           fill=Ui_on(pal["accent"]), direction="rtl", anchor="mm")
    field_right = px(W_DP) - px(12) - bw - px(8)
    img = glass(img, [px(12), bar_top + px(10), field_right, bar_top + px(10) + fh],
                px(16), pal["card"], C["CARD_ALPHA"], C["CARD_SHEEN"], C["CARD_BORDER"])
    d = ImageDraw.Draw(img)
    d.text((field_right - px(12), bar_top + px(10) + fh / 2), "ابحث عن ملف أو مجلد",
           font=font(15, False, scale), fill=pal["dim"], direction="rtl", anchor="rm")
    return img, last_bottom

def parse_themes():
    src = open(os.path.join(ROOT, "src/com/hima/files/Themes.java"), encoding="utf-8").read()
    pat = re.compile(r'new P\("(\w+)",\s*"([^"]+)",\s*"(\w+)",\s*(true|false),\s*(true|false),\s*'
                     r'c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*'
                     r'c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*c\("(#[0-9A-Fa-f]{6})"\),\s*'
                     r'c\("(#[0-9A-Fa-f]{6})"\)\)')
    out = []
    for m in pat.finditer(src):
        out.append({"id": m.group(1), "name": m.group(2), "family": m.group(3), "dark": m.group(4) == "true",
                    "bgTop": m.group(6), "bgBottom": m.group(7), "card": m.group(8), "accent": m.group(9),
                    "accent2": m.group(10), "text": m.group(11), "dim": m.group(12)})
    return out

if "--themes" in sys.argv:
    outdir = os.path.join(ROOT, "build", "themes")
    os.makedirs(outdir, exist_ok=True)
    seen = set()
    for t in parse_themes():
        if not t["dark"] or t["family"] in seen:
            continue
        seen.add(t["family"])
        scale = 1.0
        bar_h = px(24) + font(15, True, scale).size + px(20)
        img, last = home(scale, t, 0.9, bar_h)
        path = os.path.join(outdir, f"theme-{t['family']}.png")
        img.save(path)
        print(f"  {t['family']} ({t['name']}) -> {path}")
    # a short animation: same screen, backdrop and ribbons moving, glass sheen on top
    sea = [t for t in parse_themes() if t["family"] == "sea" and t["dark"]][0]
    bar_h = px(24) + font(15, True, 1.0).size + px(20)
    frames = []
    for i in range(16):
        img, _ = home(1.0, sea, 0.0 + i * 0.10, bar_h)
        frames.append(img.resize((img.width // 2, img.height // 2), Image.LANCZOS))
    gif = os.path.join(outdir, "theme-sea-motion.gif")
    frames[0].save(gif, save_all=True, append_images=frames[1:], duration=90, loop=0, optimize=True)
    print(f"  motion -> {gif}")
    sys.exit(0)

sys.exit(1 if problems else 0)
