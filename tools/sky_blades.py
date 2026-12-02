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

# ------------------------------------------------------------------ textures (32x32; the model's UVs are in 16ths)
FRAMES = 8

def tex_zephyr_frames():
    """Wind streaming up the blade toward the tip, the wind lines and the vortex shimmering."""
    frames = []
    for f in range(FRAMES):
        a = np.zeros((32, 32, 4), np.uint8)
        for y in range(32):   # the blade (u 0-4): green-white, see-through, bright streaks drifting up a little each frame
            t = y / 31
            for x in range(8):
                streak = 1.0 if (x + int(y * 0.35) + (FRAMES - f)) % 4 == 0 else 0.0
                base = np.array([95, 215, 150]) * (1 - t) + np.array([190, 248, 220]) * t
                a[y, x, :3] = np.clip(base + streak * 40, 0, 255)
                a[y, x, 3] = 150 + int(75 * streak)
        for y in range(32):   # u 4-5: the wind lines, a pulse running up them
            k = 0.75 + 0.25 * math.sin((y / 32 + f / FRAMES) * 2 * math.pi * 2)
            a[y, 8:10] = (int(240 * k), 255, int(248 * k), 230)
        for y in range(32):   # the grip stuff (u 5-8)
            for x in range(10, 16):
                a[y, x] = (205, 180, 135, 255) if (y // 2) % 3 else (60, 150, 95, 255)
        k = 0.8 + 0.2 * math.sin(f / FRAMES * 2 * math.pi)
        a[0:8, 16:20] = (int(175 * k), int(245 * k), int(210 * k), 210)   # the vortex, breathing
        a[8:16, 16:20] = (225, 235, 225, 255)
        frames.append(a)
    return np.concatenate(frames, axis=0)

def tex_zephyr(): return Image.fromarray(tex_zephyr_frames()[:32], "RGBA")

def tex_meridian_frames():
    """The stars in the glass twinkle, a glint runs up the gold edges, the tip star pulses."""
    r = np.random.default_rng(7)
    stars = [(r.integers(0, 8), r.integers(0, 32), r.random() * 6.28, r.random() < 0.6) for _ in range(26)]
    frames = []
    for f in range(FRAMES):
        a = np.zeros((32, 32, 4), np.uint8)
        for y in range(32):
            for x in range(8):
                ridge = 1 - abs(x - 3.5) / 4
                c = np.array([18, 26, 78]) * (1 - 0.35 * ridge) + np.array([40, 60, 150]) * 0.35 * ridge
                a[y, x, :3] = c; a[y, x, 3] = 225
        for (x, y, ph, gold) in stars:
            k = 0.5 + 0.5 * math.sin(ph + f * 2 * math.pi / FRAMES)
            c = (np.array((255, 236, 170)) if gold else np.array((200, 215, 255))) * (0.3 + 0.7 * k)
            a[y, x] = (*c.astype(np.uint8), 255)
        glint = int((f / FRAMES) * 40) - 4
        for y in range(32):   # gold edges with a glint running up them
            g = max(0.0, 1 - abs((31 - y) - glint) / 3)
            a[y, 8:10] = (int(240 + 15 * g), int(196 + 59 * g), int(92 + 150 * g), 255)
        for y in range(32):
            for x in range(10, 16):
                a[y, x] = (240, 196, 92, 255) if y % 5 == 0 else (22, 28, 60, 255)
        k = 0.82 + 0.18 * math.sin(f / FRAMES * 2 * math.pi)
        a[0:8, 16:20] = (int(255 * k), int(246 * k), int(205 * k), 255)   # the stars (tip, guard, grip, drifting): brightening and dimming, white-gold
        a[8:16, 16:20] = (232, 186, 80, 255)
        frames.append(a)
    return np.concatenate(frames, axis=0)

def tex_meridian(): return Image.fromarray(tex_meridian_frames()[:32], "RGBA")

def tex_twin():
    z, m = np.asarray(tex_zephyr()).copy(), np.asarray(tex_meridian())
    out = z.copy()
    out[:, 0:8] = z[:, 0:8]                        # the outer edge: wind
    out[:, 20:28] = m[:, 0:8]                      # u 10-14: the starry core
    out[:, 10:16] = m[:, 10:16]                    # the grip: navy and gold
    out[0:8, 16:20] = m[0:8, 16:20]
    out[8:16, 16:20] = m[8:16, 16:20]
    out[16:32, 16:20] = (240, 196, 92, 255)        # u 8-10, v 8-16: gold
    return Image.fromarray(out, "RGBA")

# ------------------------------------------------------------------ models
def ring(y, r, n, size, uv, name, glow=False, tilt=0.0):
    out = []
    for i in range(n):
        a = i * 2 * math.pi / n
        cx, cz = 8 + math.cos(a) * r, 8 + math.sin(a) * r
        out.append(el([cx - size, y - size + tilt * math.sin(a), cz - size], [cx + size, y + size + tilt * math.sin(a), cz + size], box(uv), name=f"{name}{i}", glow=glow))
    return out

def curved_blade(B0, B1, P0, wmax, bend, thick, uv, name, glow=False, zoff=0.0, wscale=1.0):
    def spine(y): t = (y - B0) / (B1 - B0); return 8.6 + bend * t * t + zoff
    def width(y):
        t = (y - B0) / (B1 - B0)
        w = (wmax - 0.25 * t) * wscale
        if y > P0: w *= max(0.0, 1 - ((y - P0) / (B1 - P0)) ** 1.3)
        return w
    cuts = [B0 + (P0 - B0) * i / 24 for i in range(24)] + [P0 + (B1 - P0) * i / 10 for i in range(11)]
    out = []
    for i, (y0, y1) in enumerate(zip(cuts, cuts[1:])):
        w = width((y0 + y1) / 2)
        if w < 0.03: continue
        s = spine((y0 + y1) / 2)
        out.append(el([8 - thick / 2, y0, s - w], [8 + thick / 2, y1, s], blade_faces(uv[0], uv[1], y0, y1, B0, B1), name=f"{name}{i}", glow=glow))
    return out

def helix(y0, y1, r, n, turns, size, uv, name, phase=0.0, glow=True):
    """Small pieces winding round an empty core - a grip of wind, not of wood."""
    out = []
    for i in range(n):
        t = i / (n - 1)
        a = phase + t * turns * 2 * math.pi
        cx, cz, y = 8 + math.cos(a) * r, 8 + math.sin(a) * r, y0 + (y1 - y0) * t
        out.append(el([cx - size, y - size * 1.6, cz - size], [cx + size, y + size * 1.6, cz + size], box(uv), name=f"{name}{i}", glow=glow))
    return out

def swirl(y, arms, n, r1, size, uv, name, lift=0.0):
    """A vortex: arms curling out from the centre."""
    out = []
    for a0 in range(arms):
        for i in range(n):
            t = (i + 1) / n
            a = a0 * 2 * math.pi / arms + t * 2.4
            cx, cz = 8 + math.cos(a) * r1 * t, 8 + math.sin(a) * r1 * t
            sz = size * (1.2 - 0.6 * t)
            out.append(el([cx - sz, y - sz + lift * t, cz - sz], [cx + sz, y + sz + lift * t, cz + sz], box(uv), name=f"{name}{a0}_{i}", glow=True))
    return out

def star(cx, cy, cz, r, uv, name, glow=True):
    """A little star of three crossed slivers."""
    t = max(0.05, r * 0.18)
    return [el([cx - r, cy - t, cz - t], [cx + r, cy + t, cz + t], box(uv), name=name + "a", glow=glow),
            el([cx - t, cy - r, cz - t], [cx + t, cy + r, cz + t], box(uv), name=name + "b", glow=glow),
            el([cx - t, cy - t, cz - r], [cx + t, cy + t, cz + r], box(uv), name=name + "c", glow=glow)]

def zephyr(longer=False):
    B0, B1 = 11.8, 31.2
    els = []
    els.append(el([7.62, 4.8, 7.62], [8.38, 11.2, 8.38], box((0, 0, 4, 16)), name="core", glow=True))   # a column of pressed air at the heart of the grip
    els += helix(4.8, 11.2, 0.62, 18, 2.4, 0.2, (8, 0, 10, 4), "windgrip_a", 0.0)                          # two streams of wind wound round it
    els += helix(4.8, 11.2, 0.62, 18, 2.4, 0.2, (4, 0, 5, 16), "windgrip_b", math.pi)
    els += swirl(11.5, 3, 6, 1.6, 0.2, (8, 0, 10, 4), "vortex", lift=0.4)                                  # the guard: a small vortex
    els += swirl(4.5, 2, 4, 0.8, 0.14, (4, 0, 5, 16), "wisp", lift=-0.9)                                   # a wisp curling off the end
    els += curved_blade(B0, B1, 28.2, 1.3, 0.9, 0.22, (0, 4), "blade", glow=True)   # one whole curved blade of pressed wind
    for k, (dx, y0, y1, z) in enumerate(((0.25, 17, 31.8, 8.3), (-0.25, 14, 30.5, 7.9), (0.32, 22, 31.9, 9.0), (-0.3, 25, 31.5, 8.7))):   # loose wind lines
        els.append(el([8 + dx - 0.03, y0, z], [8 + dx + 0.03, y1, z + 0.06], box((4, 0, 5, 16)), name=f"wind{k}", glow=True))
    for k, (y, z) in enumerate(((20, 9.9), (25, 10.1), (28.5, 9.8))):   # shreds of air torn off the edge
        els.append(el([7.94, y, z], [8.06, y + 1.2, z + 0.25], box((0, 0, 4, 16)), name=f"shred{k}", glow=True))
    return els

def meridian():
    B0, B1, P0 = 11.8, 29.5, 26.5
    els = [el([7.58, 5.0, 7.58], [8.42, 11.2, 8.42], box((0, 0, 4, 16)), name="core")]   # a night-glass core inside the grip
    for i, y in enumerate((5.6, 7.6, 9.6)):   # the grip: a constellation - stars joined by gold lines
        els += star(8, y, 8, 0.62, (8, 0, 10, 4), f"gripstar{i}")
    for i, (dx, dz) in enumerate(((0.45, 0), (-0.45, 0), (0, 0.45), (0, -0.45))):   # four gold lines running down it
        els.append(el([8 + dx - 0.07, 5.2, 8 + dz - 0.07], [8 + dx + 0.07, 11.0, 8 + dz + 0.07], box((4, 0, 5, 16)), name=f"gripline{i}", glow=True))
    els += star(8, 4.4, 8, 0.6, (8, 0, 10, 4), "pommel")
    els.append(el([7.45, 11.0, 7.1], [8.55, 12.0, 8.9], box((8, 4, 10, 8)), name="collar"))   # a gold collar: grip, guard and blade meet on it
    for i in range(10):   # the guard: a thin gold ring round the blade's foot, four stars on it
        a = i * 2 * math.pi / 10
        cx, cz = 8 + math.cos(a) * 1.5, 8 + math.sin(a) * 1.5
        els.append(el([cx - 0.12, 11.35, cz - 0.12], [cx + 0.12, 11.45, cz + 0.12], box((8, 4, 10, 8)), name=f"ring{i}", glow=True))
    for i, (dx, dz) in enumerate(((1.5, 0), (-1.5, 0), (0, 1.5), (0, -1.5))):
        els += star(8 + dx, 11.4, 8 + dz, 0.36, (8, 0, 10, 4), f"gs{i}")
    # the blade: shards of night-blue glass floating one above another with thin gaps, gold at their edges
    shards = [(11.9, 15.3), (15.3, 18.9), (18.9, 22.3), (22.3, 25.7), (25.7, 29.5)]
    for i, (y0, y1) in enumerate(shards):
        w0 = 0.9 - 0.06 * i
        cuts = [y0 + (y1 - y0) * j / 4 for j in range(5)]
        for j, (a, b) in enumerate(zip(cuts, cuts[1:])):
            ym = (a + b) / 2
            w = w0 if i < 4 else w0 * max(0.0, 1 - (ym - y0) / (y1 - y0)) ** 0.9   # the last shard is the point
            if w < 0.05: continue
            tilt = 0.0
            els.append(el([7.8, a, 8 - w + tilt], [8.2, b, 8 + w + tilt], blade_faces(0, 4, a, b, B0, B1), name=f"shard{i}_{j}"))
            for sgn in (-1, 1):
                z0 = 8 + sgn * w + tilt
                els.append(el([7.86, a, min(z0, z0 + sgn * 0.1)], [8.14, b, max(z0, z0 + sgn * 0.1)], box((4, 0, 5, 16)), name=f"edge{i}_{j}{sgn}", glow=True))
    els.append(el([7.97, 12.0, 7.97], [8.03, 29.0, 8.03], box((4, 0, 5, 16)), name="spine", glow=True))   # a gold line threading the shards
    els += star(8, B1 + 0.2, 8, 0.85, (8, 0, 10, 4), "tip")   # a bright star at the point
    for i, (y, z) in enumerate(((16.8, 9.5), (21.0, 6.4), (24.5, 9.3))):   # stray stars drifting beside the blade
        els += star(8, y, z, 0.2, (8, 0, 10, 4), f"drift{i}")
    return els

TW_CORE, TW_EDGE, TW_RIM, TW_GOLD, TW_WRAP, TW_CORD, TW_STAR = (0, 4), (4, 5), (5, 6), (6, 7), (7, 8), (8, 9), (9, 10)   # u ranges (16ths)

def twin():
    """The Twin Sky Blade, after the owner's concept art: straight; a midnight-glass core with twinkling stars and wind
    streaks spiralling up it; wind-green edges with a bright pale rim; a gold seam down the centre; a gold-white star at
    the tip; a gold four-point star for a guard, crossed by a clearly visible ring of green wind; a midnight grip with gold
    and green cord bands; a small gold star for a pommel."""
    els = []
    B0, P0, B1, W = 11.8, 26.6, 30.6, 1.2
    def wid(y): return W if y <= P0 else W * max(0.0, 1 - (y - P0) / (B1 - P0)) ** 0.85
    cuts = [B0 + (P0 - B0) * i / 6 for i in range(6)] + [P0 + (B1 - P0) * i / 8 for i in range(9)]
    for i, (y0, y1) in enumerate(zip(cuts, cuts[1:])):
        w = wid((y0 + y1) / 2)
        if w < 0.06: continue
        inner = max(0.0, w - 0.42)
        if inner > 0.05: els.append(el([7.82, y0, 8 - inner], [8.18, y1, 8 + inner], blade_faces(*TW_CORE, y0, y1, B0, B1), name=f"core{i}", glow=True))
        for sg in (-1, 1):   # the wind-green edges and their bright rims
            a, b = 8 + sg * inner, 8 + sg * (w - 0.08)
            els.append(el([7.86, y0, min(a, b)], [8.14, y1, max(a, b)], blade_faces(*TW_EDGE, y0, y1, B0, B1), name=f"edge{i}{sg}", glow=True))
            a, b = 8 + sg * (w - 0.08), 8 + sg * w
            els.append(el([7.9, y0, min(a, b)], [8.1, y1, max(a, b)], blade_faces(*TW_RIM, y0, y1, B0, B1), name=f"rim{i}{sg}", glow=True))
    els.append(el([7.76, B0, 7.93], [8.24, B1 - 1.4, 8.07], box((6, 0, 7, 16)), name="seam", glow=True))   # the gold seam
    for k in range(6):   # pale wind streaks winding up the blade, slanting across both faces
        y = B0 + 1.6 + k * 2.4
        for sg in (-1, 1):
            els.append(el([8 + sg * 0.21 - 0.02, y, 8 - wid(y) * 0.8], [8 + sg * 0.21 + 0.02, y + 0.22, 8 + wid(y) * 0.8], box((5, 0, 6, 16)),
                          rot={"angle": 22.5 * sg * (1 if k % 2 else -1), "axis": "x", "origin": [8, y, 8]}, name=f"streak{k}{sg}", glow=True))
    els += star(8, B1 + 0.35, 8, 1.0, (9, 0, 10, 16), "tip")   # the star at the tip
    # the guard: a gold four-point star - a stepped crossbar and a short upright - with a gem at its heart
    els.append(el([7.45, 10.8, 8 - 1.9], [8.55, 12.0, 8 + 1.9], box((6, 0, 7, 16)), name="guard_in"))
    els.append(el([7.55, 11.1, 8 - 3.3], [8.45, 11.7, 8 + 3.3], box((6, 0, 7, 16)), name="guard_out"))
    els.append(el([7.6, 11.25, 8 - 3.9], [8.4, 11.55, 8 + 3.9], box((6, 0, 7, 16)), name="guard_tips"))
    els.append(el([7.5, 9.9, 7.55], [8.5, 12.9, 8.45], box((6, 0, 7, 16)), name="guard_up"))
    els.append(el([7.35, 11.0, 7.6], [8.65, 11.8, 8.4], box((9, 0, 10, 16)), name="gem", glow=True))
    for i in range(18):   # the ring of wind round it, clearly there: green, glowing, tilted a little like a turning gust
        a = i * 2 * math.pi / 18
        cx, cz, cy = 8 + math.cos(a) * 2.35, 8 + math.sin(a) * 2.35, 11.4 + 0.45 * math.sin(a)
        els.append(el([cx - 0.24, cy - 0.16, cz - 0.24], [cx + 0.24, cy + 0.16, cz + 0.24], box((4, 0, 5, 16)), name=f"vortex{i}", glow=True))
    els.append(el([7.5, 4.6, 7.5], [8.5, 10.8, 8.5], box((7, 0, 8, 16)), name="grip"))   # midnight wrap
    for i, y in enumerate((5.2, 6.4, 7.6, 8.8, 10.0)):   # gold and green cord bands
        els.append(el([7.42, y, 7.42], [8.58, y + 0.3, 8.58], box((6, 0, 7, 16)), name=f"band_g{i}"))
        els.append(el([7.44, y + 0.3, 7.44], [8.56, y + 0.52, 8.56], box((8, 0, 9, 16)), name=f"band_c{i}", glow=True))
    els += star(8, 4.1, 8, 0.6, (6, 0, 7, 16), "pommel")   # a small gold star
    return els

TW_FRAMES = 8

def tex_twin_frames():
    """Eight frames: the stars in the glass twinkle, the wind streaks drift up toward the tip."""
    r = np.random.default_rng(31)
    stars = [(r.integers(0, 8), r.integers(0, 32), r.random() * 6.28, r.random() < 0.5) for _ in range(30)]
    frames = []
    for f in range(TW_FRAMES):
        a = np.zeros((32, 32, 4), np.uint8)
        for y in range(32):
            for x in range(8):
                ridge = 1 - abs(x - 3.5) / 4
                a[y, x] = (int(14 + 18 * ridge), int(20 + 22 * ridge), int(58 + 50 * ridge), 255)
                streak = ((x + y + f * 4) % 12)   # wind streaks running diagonally, drifting each frame
                if streak == 0: a[y, x] = (150, 225, 200, 255)
                elif streak == 1: a[y, x] = (90, 150, 170, 255)
        for (x, y, ph, blue) in stars:
            k = 0.5 + 0.5 * math.sin(ph + f * 2 * math.pi / TW_FRAMES)
            c = (np.array((150, 175, 255)) if blue else np.array((255, 250, 230))) * (0.35 + 0.65 * k)
            a[y, x, :3] = np.maximum(a[y, x, :3], c.astype(np.uint8))
        for y in range(32):
            t = y / 31
            a[y, 8:10] = (int(70 + 40 * t), int(200 + 30 * t), int(140 + 30 * t), 255)   # the green edge
        a[:, 10:12] = (215, 255, 230, 255)   # its bright rim
        a[:, 12:14] = (240, 196, 92, 255)    # gold
        a[:, 14:16] = (18, 22, 52, 255)      # midnight wrap
        a[:, 16:18] = (90, 210, 150, 255)    # green cord
        k = 0.7 + 0.3 * math.sin(f / TW_FRAMES * 2 * math.pi)
        a[:, 18:20] = (255, int(200 + 44 * k), int(150 + 50 * k), 255)   # gold-white star light, pulsing
        frames.append(a)
    return np.concatenate(frames, axis=0)

def tex_twin():
    return Image.fromarray(tex_twin_frames()[:32], "RGBA")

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

BIGGER = {"zephyr_edge": 1.0, "meridian_spike": 1.25, "twin_sky_blade": 1.25}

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
