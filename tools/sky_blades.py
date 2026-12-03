"""The Wind Grimoire's summoned swords (Stellar Half addon): the Zephyr Edge (Gale side), the Meridian Spike (Stellar side)
and the Twin Sky Blade (Twin Sky). Each is a 3D item model built from thin sections like the Heartline (tools/overdrive_assets.py),
with its own 32x32 texture and a flat GUI icon. Glowing parts use Forge's per-element light (forge_data); see-through parts
need the model's "render_type": translucent.
python3 tools/sky_blades.py [--preview DIR]   (writes textures and models; --preview also draws look-preview sheets)"""
import argparse, json, math, os
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "iron_spell_grimoire")
TEX = os.path.join(ROOT, "textures", "item")
MD = os.path.join(ROOT, "models", "item")
GLOW = {"block_light": 15, "sky_light": 15}

def face(u0, v0, u1, v1, rot=0):
    f = {"uv": [u0, v0, u1, v1], "texture": "#0"}
    if rot: f["rotation"] = rot
    return f

def box(uv):
    u0, v0, u1, v1 = uv
    return {d: face(u0, v0, u1, v1) for d in ("north", "south", "east", "west", "up", "down")}

def el(fr, to, faces, rot=None, name=None, glow=False):
    e = {"from": [round(x, 4) for x in fr], "to": [round(x, 4) for x in to], "faces": faces}
    if rot: e["rotation"] = rot
    if name: e["name"] = name
    if glow: e["forge_data"] = dict(GLOW)
    return e

def blade_faces(u0, u1, y0, y1, B0, B1):
    """A blade section's faces: the flat sides carry the blade's texture column (u0..u1), the length runs down v."""
    vv = lambda y: round(16 * (y - B0) / (B1 - B0), 3)
    return {"east": face(u0, vv(y0), u1, vv(y1)), "west": face(u1, vv(y0), u0, vv(y1)), "north": face(u1 - 0.5, vv(y0), u1, vv(y1)),
            "south": face(u1 - 0.5, vv(y0), u1, vv(y1)), "up": face(u0, 0, u1, 0.5), "down": face(u0, 0, u1, 0.5)}

# ------------------------------------------------------------------ shared layout (1.139.0): every sword has the same grip and guard
POM0, GRIP0, GRIP1, GUARD1 = 3.7, 4.6, 10.8, 12.0   # pommel from POM0, grip GRIP0..GRIP1, guard GRIP1..GUARD1, blade from GUARD1
FRAMES = 8

def cross4(cx, cy, cz, r, uv, name, glow=True, t=None):
    """A flat four-point star in the blade's plane (y and z), seen from both faces."""
    t = t if t is not None else max(0.06, r * 0.22)
    return [el([cx - t, cy - r, cz - t], [cx + t, cy + r, cz + t], box(uv), name=name + "v", glow=glow),
            el([cx - t, cy - t, cz - r], [cx + t, cy + t, cz + r], box(uv), name=name + "h", glow=glow)]

def grip_bands(uv_wrap, uv_band, name, glow_band=False, width=0.95):
    h = width / 2
    els = [el([8 - h, GRIP0, 8 - h], [8 + h, GRIP1, 8 + h], {**box(uv_wrap), "east": face(*uv_wrap), "west": face(*uv_wrap)}, name=name + "_wrap")]
    for i, y in enumerate((GRIP0 + 0.3, GRIP0 + 1.8, GRIP0 + 3.3, GRIP0 + 4.8, GRIP1 - 0.45)):
        els.append(el([8 - h - 0.07, y, 8 - h - 0.07], [8 + h + 0.07, y + 0.4, 8 + h + 0.07], box(uv_band), name=f"{name}_band{i}", glow=glow_band))
    return els

# ---- Zephyr Edge: one curved single-edged blade of pressed wind, a vortex-ring guard, a pale wood grip with green cord
ZE_BLADE, ZE_RIM, ZE_WOOD, ZE_CORD, ZE_RING = (0, 0, 4, 16), (4, 0, 5, 16), (5, 0, 6, 16), (6, 0, 7, 16), (7, 0, 8, 16)

def tex_zephyr_frames():
    frames = []
    for f in range(FRAMES):
        a = np.zeros((32, 32, 4), np.uint8)
        for y in range(32):   # the blade: pale green, see-through, bright streaks drifting up toward the point
            t = y / 31
            for x in range(8):
                streak = 1.0 if (x + int(y * 0.35) + (FRAMES - f)) % 4 == 0 else 0.0
                base = np.array([95, 215, 150]) * (1 - t) + np.array([190, 248, 220]) * t
                a[y, x, :3] = np.clip(base + streak * 45, 0, 255)
                a[y, x, 3] = 165 + int(70 * streak)
        for y in range(32):   # the edge: a bright rim, a pulse running up it
            k = 0.8 + 0.2 * math.sin((y / 32 + f / FRAMES) * 2 * math.pi * 2)
            a[y, 8:10] = (int(235 * k), 255, int(245 * k), 255)
        for y in range(32):   # pale wood, with its grain
            for x in range(10, 12):
                g = 12 if (y + x) % 5 == 0 else 0
                a[y, x] = (214 - g, 190 - g, 146 - g, 255)
        a[:, 12:14] = (52, 160, 98, 255)    # green cord
        k = 0.8 + 0.2 * math.sin(f / FRAMES * 2 * math.pi)
        a[:, 14:16] = (int(185 * k), int(250 * k), int(220 * k), 235)   # the vortex ring, breathing
        frames.append(a)
    return np.concatenate(frames, axis=0)

def tex_zephyr(): return Image.fromarray(tex_zephyr_frames()[:32], "RGBA")

def zephyr(longer=False):
    B0, B1, P0 = GUARD1, 30.6, 27.6
    def spine(y): t = (y - B0) / (B1 - B0); return 8.75 + 1.0 * t * t   # the back of the blade, bending back toward the point
    def width(y):
        t = (y - B0) / (B1 - B0)
        w = 1.35 - 0.2 * t
        if y > P0: w *= max(0.0, 1 - ((y - P0) / (B1 - P0)) ** 1.25)   # one clean curved point
        return w
    cuts = [B0 + (P0 - B0) * i / 22 for i in range(22)] + [P0 + (B1 - P0) * i / 10 for i in range(11)]
    els = []
    for i, (y0, y1) in enumerate(zip(cuts, cuts[1:])):
        ym = (y0 + y1) / 2
        w, s = width(ym), spine(ym)
        if w < 0.04: continue
        rim = min(0.16, w * 0.4)
        els.append(el([7.89, y0, s - w + rim], [8.11, y1, s], blade_faces(0, 4, y0, y1, B0, B1), name=f"blade{i}", glow=True))
        els.append(el([7.92, y0, s - w], [8.08, y1, s - w + rim], box(ZE_RIM), name=f"edge{i}", glow=True))   # the cutting edge, bright
    # the guard: a small, clear vortex ring round the blade's foot, on a pale collar
    els.append(el([7.5, GRIP1, 7.5], [8.5, GUARD1, 8.5], box(ZE_WOOD), name="collar"))
    for i in range(14):
        a = i * 2 * math.pi / 14
        cx, cz, cy = 8 + math.cos(a) * 1.55, 8 + math.sin(a) * 1.55, 11.4 + 0.22 * math.sin(a * 2 + 0.6)
        els.append(el([cx - 0.24, cy - 0.17, cz - 0.24], [cx + 0.24, cy + 0.17, cz + 0.24], box(ZE_RING), name=f"vortex{i}", glow=True))
    els += grip_bands(ZE_WOOD, ZE_CORD, "grip")   # pale wood, green cord bands
    els.append(el([7.45, POM0, 7.45], [8.55, GRIP0, 8.55], box(ZE_WOOD), name="pommel"))
    els.append(el([7.62, POM0 - 0.35, 7.62], [8.38, POM0, 8.38], box(ZE_CORD), name="pommel_cap"))
    return els

# ---- Meridian Spike: night-glass shards with gold edges and glowing star points, a guard of four stars, a midnight cloth grip
ME_BLADE, ME_EDGE, ME_GOLD, ME_CLOTH, ME_STAR = (0, 0, 4, 16), (4, 0, 5, 16), (5, 0, 6, 16), (6, 0, 7, 16), (7, 0, 8, 16)

def tex_meridian_frames():
    r = np.random.default_rng(7)
    stars = [(int(r.integers(0, 8)), int(r.integers(0, 32)), r.random() * 6.28, r.random() < 0.45) for _ in range(24)]
    frames = []
    for f in range(FRAMES):
        a = np.zeros((32, 32, 4), np.uint8)
        for y in range(32):
            for x in range(8):
                ridge = 1 - abs(x - 3.5) / 4
                a[y, x] = (int(16 + 14 * ridge), int(22 + 18 * ridge), int(70 + 45 * ridge), 240)
        for (x, y, ph, blue) in stars:   # small bright points of starlight inside the glass, twinkling
            k = 0.55 + 0.45 * math.sin(ph + f * 2 * math.pi / FRAMES)
            c = np.array((175, 215, 255)) if blue else np.array((255, 255, 255))
            a[y, x, :3] = (c * (0.45 + 0.55 * k)).astype(np.uint8); a[y, x, 3] = 255
            if k > 0.8:   # the brightest throw a tiny cross of light
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < 8 and 0 <= yy < 32: a[yy, xx, :3] = np.maximum(a[yy, xx, :3], (c * 0.45).astype(np.uint8))
        glint = int((f / FRAMES) * 40) - 4
        for y in range(32):   # gold edges, a glint running up them
            g = max(0.0, 1 - abs((31 - y) - glint) / 3)
            a[y, 8:10] = (int(240 + 15 * g), int(196 + 59 * g), int(92 + 150 * g), 255)
        a[:, 10:12] = (232, 186, 80, 255)   # gold
        for y in range(32):   # midnight cloth, a fine weave
            for x in range(12, 14): a[y, x] = (24, 28, 64, 255) if (x + y) % 2 else (32, 36, 80, 255)
        k = 0.82 + 0.18 * math.sin(f / FRAMES * 2 * math.pi)
        a[:, 14:16] = (int(255 * k), int(250 * k), int(235 * k), 255)   # star light
        frames.append(a)
    return np.concatenate(frames, axis=0)

def tex_meridian(): return Image.fromarray(tex_meridian_frames()[:32], "RGBA")

def meridian():
    B0, B1, P0 = GUARD1, 30.0, 27.0
    els = []
    shards = [(B0, 15.4), (15.5, 18.9), (19.0, 22.4), (22.5, 25.9), (26.0, B1)]   # night-glass shards, one over another
    for i, (y0, y1) in enumerate(shards):
        w0 = 0.95 - 0.05 * i
        cuts = [y0 + (y1 - y0) * j / 4 for j in range(5)]
        for j, (a, b) in enumerate(zip(cuts, cuts[1:])):
            ym = (a + b) / 2
            w = w0 if i < 4 else w0 * max(0.0, 1 - (ym - y0) / (y1 - y0)) ** 0.9   # the last is the point
            if w < 0.05: continue
            els.append(el([7.8, a, 8 - w], [8.2, b, 8 + w], blade_faces(0, 4, a, b, B0, B1), name=f"shard{i}_{j}", glow=True))
            for sgn in (-1, 1):
                z0 = 8 + sgn * w
                els.append(el([7.86, a, min(z0, z0 + sgn * 0.12)], [8.14, b, max(z0, z0 + sgn * 0.12)], box(ME_EDGE), name=f"edge{i}_{j}{sgn}", glow=True))
    els.append(el([7.96, B0, 7.96], [8.04, B1 - 0.8, 8.04], box(ME_EDGE), name="spine", glow=True))   # a gold thread through the shards
    # the guard: a gold bar with four clear stars on it - two at its ends, one each side of the blade's foot
    els.append(el([7.4, GRIP1, 8 - 2.0], [8.6, GUARD1, 8 + 2.0], box(ME_GOLD), name="guard"))
    for i, (dx, dz) in enumerate(((0, 2.45), (0, -2.45), (0.85, 0), (-0.85, 0))):
        els += cross4(8 + dx, 11.4, 8 + dz, 0.62, ME_STAR, f"gs{i}", t=0.14)
        els.append(el([8 + dx - 0.2, 11.2, 8 + dz - 0.2], [8 + dx + 0.2, 11.6, 8 + dz + 0.2], box(ME_STAR), name=f"gsc{i}", glow=True))
    els += grip_bands(ME_CLOTH, ME_GOLD, "grip")   # midnight cloth wrap, gold bands
    els.append(el([7.42, POM0, 7.42], [8.58, GRIP0, 8.58], box(ME_GOLD), name="pommel"))
    return els

# ---- Twin Sky Blade: the sky-window sword (the owner's concept D)
TW_SKY, TW_WIND, TW_RIM, TW_GOLD, TW_STEEL, TW_GRIP, TW_STAR, TW_GEM, TW_MID, TW_FEATHER = (
    (0, 0, 4, 16), (4, 0, 5, 16), (5, 0, 6, 16), (6, 0, 7, 16), (7, 0, 8, 16), (8, 0, 9, 16), (9, 0, 10, 16), (10, 0, 11, 16), (11, 0, 12, 16), (12, 0, 13, 16))

def tex_twin_frames():
    """The window's night sky: a stream of wind flowing up through it, carrying white and blue stars (8 frames)."""
    r = np.random.default_rng(31)
    stars = [(int(r.integers(0, 8)), int(r.integers(0, 32)), r.random() < 0.5) for _ in range(22)]
    frames = []
    for f in range(FRAMES):
        a = np.zeros((32, 32, 4), np.uint8)
        a[:, 0:8] = (10, 12, 34, 255)
        for y in range(32):   # the wind stream: a wavy band of green light, moving up
            yy = (y + f * 4) % 32
            cx = 3.5 + 2.2 * math.sin(yy / 32 * 2 * math.pi * 2)
            for x in range(8):
                d = abs(x - cx)
                if d < 1.6: a[y, x, :3] = np.maximum(a[y, x, :3], (np.array((110, 235, 185)) * (1 - d / 1.6) + np.array((10, 12, 34)) * (d / 1.6)).astype(np.uint8))
        for (x, y, blue) in stars:   # stars carried up with it
            yy = (y - f * 4) % 32
            a[yy, x, :3] = (165, 205, 255) if blue else (255, 255, 255)
        a[:, 8:10] = (118, 222, 168, 255)    # wind edge
        a[:, 10:12] = (226, 255, 236, 255)   # its bright rim
        a[:, 12:14] = (240, 196, 92, 255)    # gold
        a[:, 14:16] = (176, 186, 200, 255)   # steel
        for y in range(32):   # twisted grip: green and midnight, slanting
            for x in range(16, 18): a[y, x] = (60, 170, 110, 255) if ((y + (x - 16)) // 2) % 2 == 0 else (18, 22, 52, 255)
        k = 0.75 + 0.25 * math.sin(f / FRAMES * 2 * math.pi)
        a[:, 18:20] = (255, 255, int(230 * k), 255)   # star white
        a[:, 20:22] = (int(190 * k), int(225 * k), 255, 255)   # blue-white gem
        a[:, 22:24] = (20, 24, 58, 255)      # midnight
        a[:, 24:26] = (150, 240, 195, 230)   # wind feathers
        frames.append(a)
    return np.concatenate(frames, axis=0)

def tex_twin(): return Image.fromarray(tex_twin_frames()[:32], "RGBA")

def twin():
    els = []
    B0, P0, B1, W = GUARD1, 27.4, 30.8, 1.45
    WIN0, WIN1, WH, TR = 13.4, 25.6, 0.56, 0.15   # the window: y range, half-width, steel trim width
    def wid(y): return W if y <= P0 else W * max(0.0, 1 - (y - P0) / (B1 - P0)) ** 0.9
    cuts = [B0 + (P0 - B0) * i / 10 for i in range(10)] + [P0 + (B1 - P0) * i / 8 for i in range(9)]
    for c in (WIN0, WIN1): cuts.append(c)
    cuts = sorted(set(round(c, 4) for c in cuts))
    for i, (y0, y1) in enumerate(zip(cuts, cuts[1:])):
        ym = (y0 + y1) / 2
        w = wid(ym)
        if w < 0.06: continue
        inwin = WIN0 <= ym <= WIN1
        inner = WH + TR if inwin else 0.2
        inner = min(inner, w * 0.5)
        # the wind edge (-z) with its bright rim, the gold edge (+z)
        rim = min(0.14, (w - inner) * 0.4)
        els.append(el([7.86, y0, 8 - w + rim], [8.14, y1, 8 - inner], box(TW_WIND), name=f"wind{i}", glow=True))
        els.append(el([7.9, y0, 8 - w], [8.1, y1, 8 - w + rim], box(TW_RIM), name=f"rim{i}", glow=True))
        els.append(el([7.86, y0, 8 + inner], [8.14, y1, 8 + w], box(TW_GOLD), name=f"gold{i}", glow=True))
        if inwin:   # steel trim round the window
            for sg in (-1, 1):
                a, b = 8 + sg * WH, 8 + sg * (WH + TR)
                els.append(el([7.82, y0, min(a, b)], [8.18, y1, max(a, b)], box(TW_STEEL), name=f"trim{i}{sg}"))
        else:   # the steel ridge down the centre
            els.append(el([7.8, y0, 8 - inner], [8.2, y1, 8 + inner], box(TW_STEEL), name=f"ridge{i}"))
    for k, y in enumerate((WIN0, WIN1)):   # trim across the window's ends
        els.append(el([7.82, y - 0.12, 8 - WH], [8.18, y + 0.12, 8 + WH], box(TW_STEEL), name=f"trim_end{k}"))
    els.append(el([7.995, WIN0, 8 - WH], [8.005, WIN1, 8 + WH], {"east": face(0, 0, 4, 16), "west": face(4, 0, 0, 16)}, name="sky", glow=True))   # the night sky in the window
    els += cross4(8, B1 + 0.45, 8, 0.75, TW_STAR, "tip", t=0.12)   # a small four-point star at the tip
    # the crossguard: a wide gold bar; wind feathers on the wind side, star crystals on the gold side; a gem in the middle
    els.append(el([7.45, GRIP1, 8 - 3.2], [8.55, GUARD1, 8 + 3.2], box(TW_GOLD), name="guard"))
    for k, (ang, ln, yb) in enumerate(((45, 1.5, 11.5), (22.5, 1.8, 11.2), (0, 1.4, 10.95))):   # swept feathers, curling up off the bar's end
        z0 = 8 - 3.1
        els.append(el([7.7, yb, z0 - ln], [8.3, yb + 0.32, z0 + 0.1], box(TW_FEATHER),
                      rot={"angle": ang, "axis": "x", "origin": [8, yb, z0]} if ang else None, name=f"feather{k}", glow=True))
    for k, (dz, dy, s, uv) in enumerate(((3.45, 0.7, 0.72, TW_GOLD), (4.25, -0.05, 0.6, TW_MID), (3.35, -0.7, 0.55, TW_GOLD))):   # star crystals, gold and midnight
        z, y = 8 + dz, 11.4 + dy
        els.append(el([8 - s * 0.8, y - s, z - s], [8 + s * 0.8, y + s, z + s], box(uv), rot={"angle": 45, "axis": "x", "origin": [8, y, z]}, name=f"crystal{k}", glow=uv == TW_GOLD))
    els.append(el([7.3, 11.0, 7.6], [8.7, 11.8, 8.4], box(TW_GEM), name="gem", glow=True))
    els += grip_bands(TW_GRIP, TW_GOLD, "grip")   # twisted green and midnight, gold bands
    for k in range(5):   # the pommel: a gold crescent opening downward, a small star in it
        a = math.pi * (0.15 + 0.7 * k / 4)
        z, y = 8 + math.cos(a) * 0.75, POM0 - 0.15 - math.sin(a) * 0.55 + 0.55
        els.append(el([7.55, y - 0.28, z - 0.28], [8.45, y + 0.28, z + 0.28], box(TW_GOLD), name=f"crescent{k}"))
    els.append(el([7.62, POM0 + 0.05, 7.62], [8.38, GRIP0, 8.38], box(TW_GOLD), name="pommel_neck"))
    els += cross4(8, POM0 - 0.35, 8, 0.28, TW_STAR, "pstar", t=0.08)
    return els

BIGGER = {"zephyr_edge": 1.15, "meridian_spike": 1.15, "twin_sky_blade": 1.15}   # the same size in hand, so a swap looks smooth

DISPLAY = {
    "thirdperson_righthand": {"rotation": [40, 0, 0], "translation": [0, 1.0, 0.5], "scale": [0.95, 0.95, 0.95]},
    "thirdperson_lefthand": {"rotation": [40, 0, 0], "translation": [0, 1.0, 0.5], "scale": [0.95, 0.95, 0.95]},
    "firstperson_righthand": {"rotation": [0, 0, -12], "translation": [1.5, 0.2, 0.5], "scale": [0.48, 0.48, 0.48]},
    "firstperson_lefthand": {"rotation": [0, 0, 12], "translation": [1.5, 0.2, 0.5], "scale": [0.48, 0.48, 0.48]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.8, 0.8, 0.8]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    # the inventory icon is the model itself: its flat side to you, the point up and to the right (Rz(-45) after Ry(-90))
    "gui": {"rotation": [-90, -45, -90], "translation": [-6.1, -6.1, 0], "scale": [0.75, 0.75, 0.75]},
    "fixed": {"rotation": [-90, -45, -90], "translation": [-6.1, -6.1, 0], "scale": [0.75, 0.75, 0.75]},
}

def display(k):
    """The hand transforms, grown by k (the Twin Sky Blade and the Meridian Spike are held bigger)."""
    d = json.loads(json.dumps(DISPLAY))
    for v in ("thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand", "firstperson_lefthand"):
        d[v]["scale"] = [round(x * k, 3) for x in d[v]["scale"]]
    return d


SWORDS = {"zephyr_edge": (zephyr, tex_zephyr), "meridian_spike": (meridian, tex_meridian), "twin_sky_blade": (twin, tex_twin)}

def icon(name):
    """A flat 16x16 icon: the blade drawn diagonally in the sword's own colours."""
    t = np.asarray(SWORDS[name][1]())
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    blade, edge, grip, guard = {"zephyr_edge": ((120, 225, 165, 255), (235, 255, 245, 255), (190, 250, 220, 255), (175, 245, 210, 255)),
                                "meridian_spike": ((30, 42, 110, 255), (240, 196, 92, 255), (255, 236, 170, 255), (255, 240, 190, 255)),
                                "twin_sky_blade": ((30, 42, 110, 255), (130, 235, 175, 255), (200, 245, 225, 255), (255, 240, 190, 255))}[name]
    d.line((5, 10, 14, 1), fill=blade, width=2); d.line((6, 10, 15, 1), fill=edge, width=1)
    for i, (x, y) in enumerate(((2, 13), (3, 12), (4, 11))): d.point((x + (i % 2), y), fill=grip); d.point((x, y + (i % 2)), fill=grip)   # a grip of wind or stars, broken
    d.point((4, 9), fill=guard); d.point((6, 11), fill=guard); d.point((5, 10), fill=guard)
    if name != "zephyr_edge": d.point((14, 1), fill=(255, 250, 220, 255)); d.point((15, 0), fill=(255, 250, 220, 255))
    return im

def write():
    for name, (geo, tex) in SWORDS.items():
        frames = {"zephyr_edge": tex_zephyr_frames, "meridian_spike": tex_meridian_frames, "twin_sky_blade": tex_twin_frames}[name]()   # all animated
        Image.fromarray(frames, "RGBA").save(os.path.join(TEX, name + ".png"))
        json.dump({"animation": {"frametime": 3, "interpolate": True}}, open(os.path.join(TEX, name + ".png.mcmeta"), "w"))
        model = {"credit": "Iron Spell Grimoire - " + name + " (tools/sky_blades.py)", "render_type": "minecraft:translucent",
                 "textures": {"0": "iron_spell_grimoire:item/" + name, "particle": "iron_spell_grimoire:item/" + name},
                 "elements": geo(), "display": display(BIGGER[name])}
        for e in model["elements"]:
            for v in e["from"] + e["to"]:
                assert -16 <= v <= 32, (name, e.get("name"), v)   # Minecraft rejects item models outside -16..32
        json.dump(model, open(os.path.join(MD, name + "_3d.json"), "w"), indent=1)
        json.dump({"parent": "iron_spell_grimoire:item/" + name + "_3d"}, open(os.path.join(MD, name + ".json"), "w"), indent=1)
    # the G wheel's sword pictures: each sword itself, drawn from its model, on the diagonal
    for name, icon_name in (("zephyr_edge", "wind_zephyr_edge"), ("meridian_spike", "star_meridian_spike"), ("twin_sky_blade", "sky_twin_blade")):
        geo, tex = SWORDS[name]
        big = render(geo(), tex(), 256, 90, 0, bg=(0, 0, 0), zoom=1.45).rotate(-45, resample=Image.BICUBIC, fillcolor=(0, 0, 0))
        a = np.asarray(big.convert("RGB")).astype(int)
        rgba = np.dstack([a, np.where(a.sum(axis=2) > 12, 255, 0)]).astype(np.uint8)
        Image.fromarray(rgba, "RGBA").resize((64, 64), Image.LANCZOS).save(os.path.join(ROOT, "textures", "gui", "spell_icons", icon_name + ".png"))

# ------------------------------------------------------------------ a preview of the 3D models (no game needed)
NORM = {"east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0), "south": (0, 0, 1), "north": (0, 0, -1)}

def corners(fr, to, d):
    x0, y0, z0 = fr; x1, y1, z1 = to
    # four corners in uv order: (u0,v0), (u1,v0), (u1,v1), (u0,v1) - Minecraft's face orientation
    return {"north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[d]

def rot_pts(pts, r):
    if not r: return pts
    o = np.array(r["origin"], float); a = math.radians(r["angle"]); c, s = math.cos(a), math.sin(a)
    out = []
    for p in pts:
        q = np.array(p, float) - o
        x, y, z = q
        if r["axis"] == "x": q = np.array([x, y * c - z * s, y * s + z * c])
        elif r["axis"] == "y": q = np.array([x * c + z * s, y, -x * s + z * c])
        else: q = np.array([x * c - y * s, x * s + y * c, z])
        out.append(tuple(q + o))
    return out

def render(els, tex, size, yaw, pitch, bg=(24, 26, 34), zoom=1.0, cy0=19.0):
    tex = np.asarray(tex).astype(float); TS = tex.shape[0] / 16.0
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    def view(p):
        x, y, z = p[0] - 8, p[1] - cy0, p[2] - 8
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return x, y, z
    quads = []
    light = np.array([0.4, 0.8, 0.45]); light /= np.linalg.norm(light)
    for e in els:
        glow = "forge_data" in e
        for d, f in e["faces"].items():
            pts = rot_pts(corners(e["from"], e["to"], d), e.get("rotation"))
            n = np.array(rot_pts([NORM[d]], {**e["rotation"], "origin": [0, 0, 0]})[0] if e.get("rotation") else NORM[d], float)
            shade = 1.0 if glow else 0.55 + 0.45 * max(0, float(n @ light))
            u0, v0, u1, v1 = f["uv"]
            nu = max(1, int(round(abs(u1 - u0) * TS))); nv = max(1, int(round(abs(v1 - v0) * TS)))
            P = [np.array(p) for p in pts]
            for i in range(nu):
                for j in range(nv):
                    a0, a1, b0, b1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
                    def at(a, b): top = P[0] + (P[1] - P[0]) * a; bot = P[3] + (P[2] - P[3]) * a; return top + (bot - top) * b
                    q = [view(at(a0, b0)), view(at(a1, b0)), view(at(a1, b1)), view(at(a0, b1))]
                    tu = (u0 + (u1 - u0) * (i + 0.5) / nu) * TS; tv = (v0 + (v1 - v0) * (j + 0.5) / nv) * TS
                    c = tex[min(tex.shape[0] - 1, int(tv)), min(tex.shape[1] - 1, int(tu))]
                    if c[3] < 8: continue
                    quads.append((sum(p[2] for p in q) / 4, q, c[:3] * shade, c[3] / 255, glow))
    quads.sort(key=lambda t: -t[0])
    img = np.zeros((size, size, 3)); img[:] = bg
    scale = size / 31.0 * zoom
    for _, q, col, alpha, glow in quads:
        pts = [(size / 2 + p[0] * scale, size / 2 - p[1] * scale) for p in q]
        m = Image.new("L", (size, size), 0)
        ImageDraw.Draw(m).polygon(pts, fill=255)
        mk = np.asarray(m) > 0
        if glow: col = np.minimum(255, col * 1.15)
        img[mk] = img[mk] * (1 - alpha) + col * alpha
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))

def preview(out):
    os.makedirs(out, exist_ok=True)
    S = 460
    rows = []
    for name, (geo, tex) in SWORDS.items():
        els, t = geo(), tex()
        row = Image.new("RGB", (S * 4 + 140, S), (24, 26, 34))
        for i, (yaw, pitch) in enumerate(((90, 0), (35, 15))):
            row.paste(render(els, t, S, yaw, pitch), (i * S, 0))
        row.paste(render(els, t, S, 55, 20, zoom=2.6, cy0=9.5), (2 * S, 0))    # close: the grip and guard
        row.paste(render(els, t, S, 70, 10, zoom=2.4, cy0=28.0), (3 * S, 0))   # close: toward the point
        # the slot: 16 px, the model at 0.75 on the diagonal (30 units long -> about 22 px corner to corner)
        big = render(els, t, 256, 90, 0, zoom=31 / 30 * 0.75 * 16 / 11.3).rotate(-45, resample=Image.BICUBIC, fillcolor=(24, 26, 34))
        ic = big.resize((128, 128), Image.LANCZOS)
        row.paste(ic, (S * 4 + 6, 86))
        small = big.resize((32, 32), Image.LANCZOS).resize((96, 96), Image.NEAREST)   # as it shows in a slot at GUI scale 2
        row.paste(small, (S * 4 + 22, 240))
        ImageDraw.Draw(row).text((6, 6), name.replace("_", " ").title() + "  -  side / three-quarter / grip close-up / point close-up / icon", fill=(230, 230, 230))
        rows.append(row)
    sheet = Image.new("RGB", (rows[0].width, S * len(rows)))
    for i, r in enumerate(rows): sheet.paste(r, (0, i * S))
    sheet.save(os.path.join(out, "sky_blades.png"))

if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("--preview", default=""); a = ap.parse_args()
    if a.preview: preview(a.preview)
    else: write(); print("sky blades written")
