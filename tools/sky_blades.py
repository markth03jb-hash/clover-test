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
def tex_zephyr():
    a = np.zeros((32, 32, 4), np.uint8)
    for y in range(32):   # the blade (u 0-4 = px 0-8): green-white wind, brighter streaks running to the tip, see-through
        t = y / 31
        for x in range(8):
            streak = 1.0 if (x + int(y * 0.35)) % 4 == 0 else 0.0
            base = np.array([95, 215, 150]) * (1 - t) + np.array([190, 248, 220]) * t
            a[y, x, :3] = np.clip(base + streak * 30, 0, 255)
            a[y, x, 3] = 150 + int(70 * streak)
    a[:, 8:10] = (240, 255, 248, 230)              # u 4-5: the wind lines (bright, a little see-through)
    for y in range(32):                            # u 5-8 (px 10-16): the grip, pale wood wrapped in green cord
        for x in range(10, 16):
            a[y, x] = (205, 180, 135, 255) if (y // 2) % 3 else (60, 150, 95, 255)
    a[0:8, 16:20] = (175, 245, 210, 200)           # u 8-10, v 0-4: the vortex guard
    a[8:16, 16:20] = (225, 235, 225, 255)          # u 8-10, v 4-8: the pommel (pale)
    return Image.fromarray(a, "RGBA")

def tex_meridian():
    a = np.zeros((32, 32, 4), np.uint8)
    r = np.random.default_rng(7)
    for y in range(32):   # the blade: midnight-blue glass, darker at the spine, tiny stars inside
        for x in range(8):
            ridge = 1 - abs(x - 3.5) / 4
            c = np.array([18, 26, 78]) * (1 - 0.35 * ridge) + np.array([40, 60, 150]) * 0.35 * ridge
            a[y, x, :3] = c; a[y, x, 3] = 225
    for _ in range(26):
        x, y = r.integers(0, 8), r.integers(0, 32)
        a[y, x] = (255, 236, 170, 255) if r.random() < 0.6 else (200, 215, 255, 255)
    a[:, 8:10] = (240, 196, 92, 255)               # u 4-5: gold edge lines
    for y in range(32):                            # the grip: navy leather with a gold wrap
        for x in range(10, 16):
            a[y, x] = (240, 196, 92, 255) if y % 5 == 0 else (22, 28, 60, 255)
    a[0:8, 16:20] = (255, 246, 210, 255)           # u 8-10, v 0-4: the tip star and the guard's stars (white-gold)
    a[8:16, 16:20] = (232, 186, 80, 255)           # u 8-10, v 4-8: gold
    return Image.fromarray(a, "RGBA")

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

def zephyr(longer=False):
    B0, B1 = 11.8, 33.5
    els = [el([7.45, 4.4, 7.45], [8.55, 5.0, 8.55], box((8, 4, 10, 8)), name="pommel"),
           el([7.55, 5.0, 7.55], [8.45, 11.2, 8.45], box((5, 0, 8, 16)), name="grip")]
    els += ring(11.5, 1.05, 8, 0.28, (8, 0, 10, 4), "vortex", glow=True, tilt=0.25)   # a small turning vortex for a guard
    els += curved_blade(B0, B1, 30.2, 1.3, 0.9, 0.22, (0, 4), "blade", glow=True)
    for k, (dx, y0, y1) in enumerate(((0.25, 18, 33), (-0.25, 15, 31), (0.3, 22, 34))):   # wind lines streaming to the tip
        els.append(el([8 + dx - 0.03, y0, 8.2 + 0.4 * k], [8 + dx + 0.03, y1, 8.26 + 0.4 * k], box((4, 0, 5, 16)), name=f"wind{k}", glow=True))
    return els

def meridian():
    B0, B1, P0 = 11.8, 29.5, 26.5
    els = [el([7.4, 4.6, 7.4], [8.6, 5.4, 8.6], box((8, 4, 10, 8)), name="pommel"),
           el([7.55, 5.4, 7.55], [8.45, 11.2, 8.45], box((5, 0, 8, 16)), name="grip"),
           el([7.2, 11.2, 7.2], [8.8, 11.6, 8.8], box((8, 4, 10, 8)), name="collar")]
    for i, (dx, dz) in enumerate(((1.4, 0), (-1.4, 0), (0, 1.4), (0, -1.4))):   # a ring of four small stars as the guard
        cx, cz = 8 + dx, 8 + dz
        els.append(el([cx - 0.35, 11.3, cz - 0.07], [cx + 0.35, 11.5, cz + 0.07], box((8, 0, 10, 4)), name=f"gs{i}a", glow=True))
        els.append(el([cx - 0.07, 11.3, cz - 0.35], [cx + 0.07, 11.5, cz + 0.35], box((8, 0, 10, 4)), name=f"gs{i}b", glow=True))
        els.append(el([cx - 0.07, 11.05, cz - 0.07], [cx + 0.07, 11.75, cz + 0.07], box((8, 0, 10, 4)), name=f"gs{i}c", glow=True))
    cuts = [B0 + (P0 - B0) * i / 12 for i in range(12)] + [P0 + (B1 - P0) * i / 8 for i in range(9)]
    for i, (y0, y1) in enumerate(zip(cuts, cuts[1:])):   # straight, double-edged: a broad glass body, a ridge, gold edges
        ym = (y0 + y1) / 2
        w = 0.85 if ym < P0 else 0.85 * max(0.0, 1 - (ym - P0) / (B1 - P0))
        if w < 0.04: continue
        els.append(el([7.8, y0, 8 - w], [8.2, y1, 8 + w], blade_faces(0, 4, y0, y1, B0, B1), name=f"body{i}"))
        els.append(el([7.72, y0, 7.9], [8.28, y1, 8.1], blade_faces(1.5, 2.5, y0, y1, B0, B1), name=f"ridge{i}"))
        for s in (-1, 1):
            z0 = 8 + s * w
            els.append(el([7.85, y0, min(z0, z0 + s * 0.12)], [8.15, y1, max(z0, z0 + s * 0.12)], box((4, 0, 5, 16)), name=f"edge{i}{s}", glow=True))
    for i, (a, b) in enumerate((((7.3, B1 - 0.1, 7.95), (8.7, B1 + 0.1, 8.05)), ((7.95, B1 - 0.1, 7.3), (8.05, B1 + 0.1, 8.7)), ((7.95, B1 - 0.75, 7.95), (8.05, B1 + 0.75, 8.05)))):
        els.append(el(a, b, box((8, 0, 10, 4)), name=f"tip{i}", glow=True))   # a bright star at the tip
    return els

def twin():
    B0, B1 = 11.8, 33.0
    els = [el([7.4, 4.5, 7.4], [8.6, 5.2, 8.6], box((8, 4, 10, 8)), name="pommel"),
           el([7.55, 5.2, 7.55], [8.45, 11.2, 8.45], box((5, 0, 8, 16)), name="grip")]
    els += ring(11.5, 1.05, 8, 0.24, (8, 0, 10, 4), "vortex", glow=True, tilt=0.25)
    els += curved_blade(B0, B1, 29.8, 1.35, 0.9, 0.18, (0, 4), "edge", glow=True)                       # wind-green edge
    els += curved_blade(B0, B1, 29.8, 1.35, 0.9, 0.3, (10, 14), "core", zoff=-0.3, wscale=0.62)          # the starry core inside it
    for i, (a, b) in enumerate((((7.4, B1 - 0.1, 8.55), (8.6, B1 + 0.1, 8.65)), ((7.95, B1 - 0.65, 8.55), (8.05, B1 + 0.65, 8.65)))):
        els.append(el(a, b, box((8, 0, 10, 4)), name=f"tip{i}", glow=True))
    return els

DISPLAY = {
    "thirdperson_righthand": {"rotation": [40, 0, 0], "translation": [0, 1.0, 0.5], "scale": [0.95, 0.95, 0.95]},
    "thirdperson_lefthand": {"rotation": [40, 0, 0], "translation": [0, 1.0, 0.5], "scale": [0.95, 0.95, 0.95]},
    "firstperson_righthand": {"rotation": [0, 0, -20], "translation": [1.13, 1.2, 1.13], "scale": [0.62, 0.62, 0.62]},
    "firstperson_lefthand": {"rotation": [0, 0, 20], "translation": [1.13, 1.2, 1.13], "scale": [0.62, 0.62, 0.62]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.8, 0.8, 0.8]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}

SWORDS = {"zephyr_edge": (zephyr, tex_zephyr), "meridian_spike": (meridian, tex_meridian), "twin_sky_blade": (twin, tex_twin)}

def icon(name):
    """A flat 16x16 icon: the blade drawn diagonally in the sword's own colours."""
    t = np.asarray(SWORDS[name][1]())
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    blade, edge, grip, guard = {"zephyr_edge": ((120, 225, 165, 255), (235, 255, 245, 255), (205, 180, 135, 255), (175, 245, 210, 255)),
                                "meridian_spike": ((30, 42, 110, 255), (240, 196, 92, 255), (22, 28, 60, 255), (255, 240, 190, 255)),
                                "twin_sky_blade": ((30, 42, 110, 255), (130, 235, 175, 255), (22, 28, 60, 255), (255, 240, 190, 255))}[name]
    d.line((5, 10, 14, 1), fill=blade, width=2); d.line((6, 10, 15, 1), fill=edge, width=1)
    d.line((2, 13, 5, 10), fill=grip, width=2)
    d.point((4, 9), fill=guard); d.point((6, 11), fill=guard); d.point((5, 10), fill=guard)
    if name != "zephyr_edge": d.point((14, 1), fill=(255, 250, 220, 255)); d.point((15, 0), fill=(255, 250, 220, 255))
    return im

def write():
    for name, (geo, tex) in SWORDS.items():
        tex().save(os.path.join(TEX, name + ".png"))
        icon(name).save(os.path.join(TEX, name + "_icon.png"))
        model = {"credit": "Iron Spell Grimoire - " + name + " (tools/sky_blades.py)", "render_type": "minecraft:translucent",
                 "textures": {"0": "iron_spell_grimoire:item/" + name, "particle": "iron_spell_grimoire:item/" + name},
                 "elements": geo(), "display": DISPLAY}
        json.dump(model, open(os.path.join(MD, name + "_3d.json"), "w"), indent=1)
        json.dump({"parent": "minecraft:item/handheld", "loader": "forge:separate_transforms",
                   "base": {"parent": "iron_spell_grimoire:item/" + name + "_3d"},
                   "perspectives": {k: {"parent": "minecraft:item/generated", "textures": {"layer0": "iron_spell_grimoire:item/" + name + "_icon"}} for k in ("gui", "fixed", "ground")}},
                  open(os.path.join(MD, name + ".json"), "w"), indent=1)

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

def render(els, tex, size, yaw, pitch, bg=(24, 26, 34)):
    tex = np.asarray(tex).astype(float); TS = tex.shape[0] / 16.0
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    def view(p):
        x, y, z = p[0] - 8, p[1] - 19, p[2] - 8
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
    scale = size / 31.0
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
        row = Image.new("RGB", (S * 3 + 140, S), (24, 26, 34))
        for i, (yaw, pitch) in enumerate(((90, 0), (35, 15), (0, 10))):
            row.paste(render(els, t, S, yaw, pitch), (i * S, 0))
        ic = icon(name).resize((128, 128), Image.NEAREST)
        row.paste(ic, (S * 3 + 6, 86), ic)
        ImageDraw.Draw(row).text((6, 6), name.replace("_", " ").title() + "  -  side / three-quarter / edge / icon", fill=(230, 230, 230))
        rows.append(row)
    sheet = Image.new("RGB", (rows[0].width, S * len(rows)))
    for i, r in enumerate(rows): sheet.paste(r, (0, i * S))
    sheet.save(os.path.join(out, "sky_blades.png"))

if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("--preview", default=""); a = ap.parse_args()
    if a.preview: preview(a.preview)
    else: write(); print("sky blades written")
