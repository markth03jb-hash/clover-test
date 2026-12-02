"""The Stellar Half of the Wind Grimoire (its Star side): the book's Stellar covers, leather, trim and item icon, and the
Star Double's starfield overlay (drawn glowing over a darkened copy of its challenger's own skin).
python3 tools/stellar_assets.py [--preview DIR]   (writes the textures; --preview also writes look-preview sheets)"""
import argparse, math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "iron_spell_grimoire", "textures")
BOOK = os.path.join(ROOT, "item", "spell_book_models")
GOLD, PALE_GOLD, NIGHT, DEEP = (232, 190, 92), (255, 236, 170), (14, 20, 58), (6, 9, 30)
SKYLINE = (150, 190, 255)


def rng(seed): return np.random.default_rng(seed)


def night(w, h, seed, top=NIGHT, bottom=DEEP):
    r = rng(seed)
    y = np.linspace(0, 1, h)[:, None, None]
    base = np.array(top)[None, None, :] * (1 - y) + np.array(bottom)[None, None, :] * y
    base = np.repeat(base, w, axis=1)
    noise = r.normal(0, 1, (h // 4 + 1, w // 4 + 1))
    noise = np.kron(noise, np.ones((4, 4)))[:h, :w]
    base = base * (1 + 0.08 * noise[:, :, None])
    return Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), "RGB")


def glow_dot(img, x, y, r, col, a=1.0):
    layer = Image.new("RGB", img.size, (0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((x - r * 3, y - r * 3, x + r * 3, y + r * 3), fill=tuple(int(c * 0.35 * a) for c in col))
    layer = layer.filter(ImageFilter.GaussianBlur(r * 1.5))
    d = ImageDraw.Draw(layer)
    d.ellipse((x - r, y - r, x + r, y + r), fill=tuple(int(min(255, c * a + 60)) for c in col))
    return Image.fromarray(np.clip(np.asarray(img, dtype=np.int32) + np.asarray(layer, dtype=np.int32), 0, 255).astype(np.uint8))


def specks(img, n, seed, gold_share=0.35, big=1.4):
    r = rng(seed)
    w, h = img.size
    for _ in range(n):
        x, y = r.uniform(0, w), r.uniform(0, h)
        col = GOLD if r.random() < gold_share else (210, 220, 255)
        img = glow_dot(img, x, y, r.uniform(0.4, big), col, r.uniform(0.4, 1.0))
    return img


def star_shape(d, cx, cy, long, short, col, width=0.22):
    """An eight-point star: four long rays and four short ones."""
    pts = []
    for i in range(16):
        a = i * math.pi / 8 - math.pi / 2
        rad = (long if i % 4 == 0 else short if i % 4 == 2 else long * width)
        pts.append((cx + math.cos(a) * rad, cy + math.sin(a) * rad))
    d.polygon(pts, fill=col)


def frame(d, w, h, col):
    for inset, wd in ((10, 2), (16, 1)):
        d.rectangle((inset, inset, w - 1 - inset, h - 1 - inset), outline=col, width=wd)
    for cx, cy in ((22, 22), (w - 23, 22), (22, h - 23), (w - 23, h - 23)):
        star_shape(d, cx, cy, 9, 5, col)


def cover(seed, front):
    w, h = 256, 384
    img = specks(night(w, h, seed), 140 if front else 90, seed + 1)
    d = ImageDraw.Draw(img)
    frame(d, w, h, GOLD)
    cx, cy = 128, 168
    # the constellation round the seal: small stars joined by pale lines
    r = rng(seed + 7)
    ring = [(cx + math.cos(a) * rad, cy + math.sin(a) * rad) for a, rad in
            ((i * 2 * math.pi / 7 + r.uniform(-0.2, 0.2), r.uniform(84, 100)) for i in range(7))]
    for i in range(7):
        a, b = ring[i], ring[(i + 1) % 7]
        if i != 3: d.line((a, b), fill=SKYLINE + (0,), width=1)
    for (x, y) in ring: img = glow_dot(img, x, y, 1.6, PALE_GOLD)
    d = ImageDraw.Draw(img)
    # the seal: two gold rings with ticks, an eight-point star in it
    d.ellipse((cx - 70, cy - 70, cx + 70, cy + 70), outline=GOLD, width=2)
    d.ellipse((cx - 58, cy - 58, cx + 58, cy + 58), outline=GOLD, width=1)
    for i in range(32):
        a = i * math.pi / 16
        r0, r1 = (58, 64) if i % 4 else (55, 70)
        d.line((cx + math.cos(a) * r0, cy + math.sin(a) * r0, cx + math.cos(a) * r1, cy + math.sin(a) * r1), fill=GOLD, width=1)
    if front:
        glow = Image.new("RGB", (w, h), (0, 0, 0))
        star_shape(ImageDraw.Draw(glow), cx, cy, 54, 30, (150, 110, 40))
        glow = glow.filter(ImageFilter.GaussianBlur(7))
        img = Image.fromarray(np.clip(np.asarray(img, dtype=np.int32) + np.asarray(glow, dtype=np.int32), 0, 255).astype(np.uint8))
        d = ImageDraw.Draw(img)
        star_shape(d, cx, cy, 50, 28, GOLD)
        star_shape(d, cx, cy, 36, 18, PALE_GOLD)
        star_shape(d, cx, cy, 14, 8, (255, 252, 235))
    else:
        star_shape(d, cx, cy, 30, 16, GOLD)
        star_shape(d, cx, cy, 12, 7, PALE_GOLD)
    # the name plate
    d.rounded_rectangle((82, 318, 174, 334), radius=6, outline=GOLD, width=2)
    for x in (100, 128, 156): star_shape(d, x, 326, 4, 2, PALE_GOLD)
    return img


def leather(seed):
    img = specks(night(64, 64, seed, (16, 22, 64), (10, 14, 44)), 26, seed + 2, 0.55, 0.7)
    return img.convert("RGB")


def trim():
    a = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            t = ((x + y * 0.5) % 8) / 8
            c = np.array(PALE_GOLD) * (1 - t) + np.array((170, 185, 235)) * t
            a[y, x] = c * (0.92 + 0.08 * ((x // 4) % 2))
    return Image.fromarray(a.astype(np.uint8), "RGB")


def icon():
    """The Wind Grimoire's own icon, recoloured: greens to midnight and gold."""
    src = Image.open(os.path.join(ROOT, "item", "wind_grimoire.png")).convert("RGBA")
    a = np.asarray(src).astype(float)
    out = a.copy()
    r, g, b, al = a[..., 0], a[..., 1], a[..., 2], a[..., 3]
    green = (g > r + 8) & (g > b - 30) & (al > 0)
    lum = (0.3 * r + 0.59 * g + 0.11 * b) / 255
    for (lo, hi, col) in ((0, 0.18, DEEP), (0.18, 0.4, (30, 44, 120)), (0.4, 0.62, (70, 100, 200)), (0.62, 1.01, GOLD)):
        m = green & (lum >= lo) & (lum < hi)
        out[m, 0], out[m, 1], out[m, 2] = col
    pale = (al > 0) & (r > 180) & (g > 180) & (b > 180)
    out[pale, 0], out[pale, 1], out[pale, 2] = PALE_GOLD
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def double_overlay(seed):
    """The Star Double's glowing layer (64x64, the player skin layout): gold star specks and constellation lines over
    the body, burning white-gold eyes. Drawn full-bright over the challenger's skin, which is darkened to night blue."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    r = rng(seed)
    # the regions of the skin the body parts use (head, body, arms, legs - inner layer)
    regions = [(0, 8, 32, 16), (16, 20, 40, 32), (40, 20, 56, 32), (32, 52, 48, 64), (0, 20, 16, 32), (16, 52, 32, 64)]
    for (x0, y0, x1, y1) in regions:
        for _ in range((x1 - x0) * (y1 - y0) // 34):
            x, y = r.integers(x0, x1), r.integers(y0, y1)
            d.point((x, y), fill=(255, 230, 150, 255) if r.random() < 0.6 else (200, 215, 255, 220))
    # a constellation across the chest (body front 20..28 x 20..32)
    pts = [(21, 22), (24, 24), (27, 22), (25, 27), (22, 30), (26, 31)]
    for a, b in ((0, 1), (1, 2), (1, 3), (3, 4), (3, 5)): d.line((pts[a], pts[b]), fill=(150, 190, 255, 200))
    for p in pts: d.point(p, fill=(255, 245, 210, 255))
    # the eyes (head front 8..16 x 8..16, eye row 12)
    for x in range(8, 16): d.point((x, 12), fill=(0, 0, 0, 0))   # clear specks from the eye row
    for x in (9, 10, 13, 14): d.point((x, 12), fill=(255, 250, 225, 255))
    return img


# ------------------------------------------------------------------ the six Star pages' icons (64x64, drawn at 4x)
def glow_star(img, x, y, long, col=GOLD, core=(255, 252, 235)):
    g = Image.new("RGB", img.size, (0, 0, 0))
    star_shape(ImageDraw.Draw(g), x, y, long * 1.25, long * 0.65, tuple(int(c * 0.6) for c in col))
    g = g.filter(ImageFilter.GaussianBlur(long * 0.35))
    img = Image.fromarray(np.clip(np.asarray(img, dtype=np.int32) + np.asarray(g, dtype=np.int32), 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(img)
    star_shape(d, x, y, long, long * 0.5, col)
    star_shape(d, x, y, long * 0.45, long * 0.22, core)
    return img


def page_icon(kind):
    S = 256
    yy, xx = np.mgrid[0:S, 0:S]
    rad = np.hypot(xx - S / 2, yy - S / 2) / (S / 2)
    base = (np.array((34, 46, 110))[None, None, :] * (1 - rad[..., None] * 0.8) + np.array(DEEP)[None, None, :] * rad[..., None] * 0.8)
    img = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), "RGB")
    img = specks(img, 40, sum(map(ord, kind)), 0.4, 2.0)
    d = ImageDraw.Draw(img)
    if kind == "star_seed":
        for i, (x, y, l) in enumerate(((70, 170, 30), (128, 80, 36), (186, 170, 30))):
            d.arc((40, 40, 216, 216), 200 + i * 40, 230 + i * 40, fill=(150, 190, 255), width=4)
            img = glow_star(img, x, y, l); d = ImageDraw.Draw(img)
    elif kind == "fixed_star":
        d.ellipse((48, 48, 208, 208), outline=GOLD, width=6)
        img = glow_star(img, 128, 128, 70)
    elif kind == "star_lance":
        for k in range(3):
            d.line((60 + k * 22, 220 - k * 6, 210, 50 + k * 22), fill=(255, 215, 120) if k == 1 else (200, 160, 80), width=10 if k == 1 else 5)
        img = glow_star(img, 70, 190, 40)
    elif kind == "linked_sky":
        pts = [(50, 80), (110, 50), (170, 95), (210, 60), (150, 180), (80, 200)]
        for a, b in ((0, 1), (1, 2), (2, 3), (2, 4), (4, 5), (5, 0)): d.line((pts[a], pts[b]), fill=(140, 180, 255), width=6)
        for x, y in pts: img = glow_star(img, x, y, 20)
    elif kind == "star_step":
        d.arc((40, 60, 220, 260), 200, 320, fill=(255, 215, 120), width=8)
        for i in range(4): d.line((40 + i * 14, 200 - i * 4, 70 + i * 14, 196 - i * 4), fill=(170, 190, 240), width=5)
        img = glow_star(img, 190, 80, 42)
    elif kind == "collapse_point":
        for i in range(12):
            a = i * math.pi / 6
            d.line((128 + math.cos(a) * 118, 128 + math.sin(a) * 118, 128 + math.cos(a) * 40, 128 + math.sin(a) * 40), fill=(255, 210, 120), width=5)
        for i in range(6):
            a = i * math.pi / 3 + 0.3
            img = glow_star(img, 128 + math.cos(a) * 100, 128 + math.sin(a) * 100, 12); d = ImageDraw.Draw(img)
        img = glow_star(img, 128, 128, 56)
    elif kind == "stellar_crown":   # Star Form: a halo of six stars round a crowned head of light
        d.ellipse((34, 70, 222, 150), outline=(150, 190, 255), width=5)
        d.polygon([(70, 200), (70, 140), (98, 170), (128, 118), (158, 170), (186, 140), (186, 200)], fill=(230, 190, 90), outline=GOLD)
        for i in range(6):
            a = i * math.pi / 3 + 0.25
            img = glow_star(img, 128 + math.cos(a) * 94, 110 + math.sin(a) * 40, 16); d = ImageDraw.Draw(img)
        img = glow_star(img, 128, 112, 26)
    d = ImageDraw.Draw(img)
    d.rectangle((2, 2, S - 3, S - 3), outline=GOLD, width=8)
    return img.resize((64, 64), Image.LANCZOS)


PAGES = ["star_seed", "fixed_star", "star_lance", "linked_sky", "star_step", "collapse_point", "stellar_crown"]


# ------------------------------------------------------------------ previews
def player_view(skin, back=False, scale=12):
    """A flat front (or back) view of a 64x64 player skin, inner layer then outer layer."""
    W, H = 16 * scale, 32 * scale
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    def part(box, at):
        im = skin.crop(box).resize(((box[2] - box[0]) * scale, (box[3] - box[1]) * scale), Image.NEAREST)
        out.alpha_composite(im, (at[0] * scale, at[1] * scale))
    if not back:
        inner = [((8, 8, 16, 16), (4, 0)), ((20, 20, 28, 32), (4, 8)), ((44, 20, 48, 32), (0, 8)), ((36, 52, 40, 64), (12, 8)), ((4, 20, 8, 32), (4, 20)), ((20, 52, 24, 64), (8, 20))]
        outer = [((40, 8, 48, 16), (4, 0)), ((20, 36, 28, 48), (4, 8)), ((44, 36, 48, 48), (0, 8)), ((52, 52, 56, 64), (12, 8)), ((4, 36, 8, 48), (4, 20)), ((4, 52, 8, 64), (8, 20))]
    else:
        inner = [((24, 8, 32, 16), (4, 0)), ((32, 20, 40, 32), (4, 8)), ((52, 20, 56, 32), (12, 8)), ((44, 52, 48, 64), (0, 8)), ((12, 20, 16, 32), (8, 20)), ((28, 52, 32, 64), (4, 20))]
        outer = [((56, 8, 64, 16), (4, 0)), ((32, 36, 40, 48), (4, 8)), ((52, 36, 56, 48), (12, 8)), ((60, 52, 64, 64), (0, 8)), ((12, 36, 16, 48), (8, 20)), ((12, 52, 16, 64), (4, 20))]
    for b, a in inner + outer: part(b, a)
    return out


def double_look(skin, overlay):
    s = np.asarray(skin.convert("RGBA")).astype(float)
    tint = np.array([0.22, 0.3, 0.75])
    dark = s.copy()
    lum = (0.3 * s[..., 0] + 0.59 * s[..., 1] + 0.11 * s[..., 2])[..., None]
    dark[..., :3] = np.clip(lum * tint * 0.9 + np.array([8, 10, 30]), 0, 255)
    o = np.asarray(overlay).astype(float)
    m = o[..., 3:4] / 255
    dark[..., :3] = dark[..., :3] * (1 - m) + o[..., :3] * m
    return Image.fromarray(dark.astype(np.uint8), "RGBA")


def star_fx(size=520, seed=3):
    """A mock of the in-game star (additive glow, soft rays) and a constellation with a lance, on the Rift's night."""
    h = size
    img = np.asarray(night(size * 2, h, seed, (12, 14, 40), (4, 5, 16))).astype(float)
    Y, X = np.mgrid[0:h, 0:size * 2]
    def add_star(cx, cy, s, a=1.0):
        nonlocal img
        d = np.hypot(X - cx, Y - cy)
        core = np.exp(-(d / (2.2 * s)) ** 2)
        halo = np.exp(-(d / (11 * s)) ** 2) * 0.45
        ang = np.arctan2(Y - cy, X - cx)
        rays = (np.abs(np.cos(2 * ang)) ** 60) * np.exp(-d / (30 * s)) * 0.9 + (np.abs(np.sin(2 * ang)) ** 80) * np.exp(-d / (16 * s)) * 0.5
        rays *= (d > 1)
        col_core, col_glow = np.array([255, 252, 238]), np.array([255, 200, 100])
        img += a * (core[..., None] * col_core + (halo + rays)[..., None] * col_glow)
    def add_line(p, q, col, wdt, a):
        nonlocal img
        px, py = p; qx, qy = q
        vx, vy = qx - px, qy - py
        t = np.clip(((X - px) * vx + (Y - py) * vy) / (vx * vx + vy * vy), 0, 1)
        d = np.hypot(X - (px + t * vx), Y - (py + t * vy))
        img += a * np.exp(-(d / wdt) ** 2)[..., None] * np.array(col)
    # left: one star, close up
    add_star(size * 0.5, h * 0.5, 6.0)
    # right: a constellation (Linked Sky) and a lance leaving one star
    pts = [(size * 1.15, h * 0.3), (size * 1.35, h * 0.22), (size * 1.6, h * 0.35), (size * 1.82, h * 0.25), (size * 1.5, h * 0.6), (size * 1.25, h * 0.7)]
    for a, b in ((0, 1), (1, 2), (2, 3), (2, 4), (4, 5), (5, 0)): add_line(pts[a], pts[b], (110, 160, 255), 2.2, 0.9)
    for p in pts: add_star(p[0], p[1], 2.4)
    add_line(pts[4], (size * 1.95, h * 0.85), (255, 215, 120), 3.0, 1.0)   # a Star Lance
    add_line(pts[4], (size * 1.95, h * 0.85), (255, 250, 230), 1.0, 1.0)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")


def main():
    ap = argparse.ArgumentParser(); ap.add_argument("--preview", default="")
    a = ap.parse_args()
    front, back = cover(11, True), cover(12, False)
    front.save(os.path.join(BOOK, "stellar_grimoire_front.png")); back.save(os.path.join(BOOK, "stellar_grimoire_back.png"))
    leather(13).save(os.path.join(BOOK, "stellar_grimoire_leather.png")); trim().save(os.path.join(BOOK, "stellar_grimoire_trim.png"))
    icon().save(os.path.join(ROOT, "item", "stellar_grimoire.png"))
    ov = double_overlay(21); ov.save(os.path.join(ROOT, "entity", "star_double_stars.png"))
    for k in PAGES: page_icon(k).save(os.path.join(ROOT, "gui", "spell_icons", k + ".png"))
    print("stellar textures written")
    if a.preview:
        os.makedirs(a.preview, exist_ok=True)
        # the book: Gale side vs Stellar side
        wind = Image.open(os.path.join(BOOK, "wind_grimoire_front.png")).convert("RGB")
        sheet = Image.new("RGB", (256 * 2 + 64 * 4 + 16 * 16 + 100, 384 + 40), (30, 30, 34))
        sheet.paste(wind, (0, 0)); sheet.paste(front, (276, 0))
        sheet.paste(leather(13).resize((256, 256), Image.NEAREST), (552, 0))
        sheet.paste(trim().resize((64, 64), Image.NEAREST), (552, 270))
        ic = icon().resize((192, 192), Image.NEAREST); sheet.paste(ic, (824, 0), ic)
        wi = Image.open(os.path.join(ROOT, "item", "wind_grimoire.png")).convert("RGBA").resize((96, 96), Image.NEAREST); sheet.paste(wi, (824, 220), wi)
        d = ImageDraw.Draw(sheet)
        for x, t in ((0, "Gale side (now)"), (276, "Stellar side - cover"), (552, "leather / trim"), (824, "icon (Stellar, Gale)")): d.text((x + 4, 392), t, fill=(220, 220, 220))
        sheet.save(os.path.join(a.preview, "stellar_book.png"))
        star_fx().save(os.path.join(a.preview, "stellar_star.png"))
        skin = Image.open(os.path.join(ROOT, "entity", "dante_mannequin.png")).convert("RGBA")
        dbl = double_look(skin, ov)
        row = Image.new("RGB", (16 * 12 * 4 + 120, 32 * 12 + 40), (12, 14, 30))
        for i, (im, bk) in enumerate(((skin, False), (dbl, False), (dbl, True))):
            v = player_view(im, bk); row.paste(v, (30 + i * (16 * 12 + 30), 10), v)
        d = ImageDraw.Draw(row)
        for i, t in enumerate(("your skin (stand-in)", "Star Double - front", "Star Double - back")): d.text((30 + i * (16 * 12 + 30), 32 * 12 + 18), t, fill=(220, 220, 230))
        row.save(os.path.join(a.preview, "stellar_double.png"))
        icons = Image.new("RGB", (6 * 140, 150), (20, 20, 26))
        for i, k in enumerate(PAGES): icons.paste(page_icon(k).resize((128, 128), Image.NEAREST), (6 + i * 140, 11))
        icons.save(os.path.join(a.preview, "stellar_icons.png"))


if __name__ == "__main__":
    main()
