"""Offline model preview: draws an item/block model from its file - no game launch. For "show me the model first".
python3 tools/model_preview.py <model> [<model> ...] [--out DIR]
  <model>: a path, or a name under assets/iron_spell_grimoire/models/item (with or without .json / .obj / _3d).
  JSON models (Minecraft elements, parents followed, "#name" textures; animated textures show their first frame) and
  OBJ models (with their .mtl's texture, or the item texture of the same name) both work.
  Writes <name>_preview.png: side, three-quarter, the lower part close up (grip), the upper part close up (point),
  and the inventory icon (the model's "gui" display, if it has one). Glowing (forge_data light) faces are drawn unshaded.
  The in-hand check still needs the game: tools/ci/check.sh ui <prefix>."""
import argparse, json, math, os, re, sys
import numpy as np
from PIL import Image, ImageDraw

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets")
NS = "iron_spell_grimoire"

def res(loc, kind, ext):
    ns, path = (loc.split(":", 1) + [None])[:2] if ":" in loc else (NS, loc)
    return os.path.join(ASSETS, ns, kind, path + ext)

def load_tex(loc):
    p = res(loc, "textures", ".png")
    if not os.path.exists(p): return np.full((16, 16, 4), (255, 0, 255, 255), np.uint8)
    a = np.asarray(Image.open(p).convert("RGBA"))
    if a.shape[0] > a.shape[1]: a = a[:a.shape[1]]   # animated strip: the first frame
    return a

# ------------------------------------------------------------------ JSON models
def load_json(loc_or_path):
    p = loc_or_path if os.path.exists(loc_or_path) else res(loc_or_path, "models", ".json")
    m = json.load(open(p))
    if "model" in m and str(m.get("loader", "")).endswith("obj"):   # a Forge OBJ model behind a JSON
        o = m["model"]; ns, path = o.split(":", 1) if ":" in o else (NS, o)
        polys, _ = load_obj(os.path.join(ASSETS, ns, path), m.get("textures", {}))
        return polys, m.get("display", {})
    tex, els, disp = dict(m.get("textures", {})), m.get("elements"), m.get("display", {})
    while "parent" in m and (els is None or not disp):
        par = m["parent"]
        if par.startswith("minecraft:") or par.startswith("builtin"): break
        m = json.load(open(res(par, "models", ".json")))
        for k, v in m.get("textures", {}).items(): tex.setdefault(k, v)
        if els is None: els = m.get("elements")
        for k, v in m.get("display", {}).items(): disp.setdefault(k, v)
    def resolve(t, depth=0):
        while t.startswith("#") and depth < 8: t = tex.get(t[1:], "missingno"); depth += 1
        return t
    cache = {}
    polys = []   # (corners [4 or 3 points], uv corners, texture array, glow)
    for e in els or []:
        glow = "forge_data" in e or e.get("light_emission", 0) > 0
        for d, f in e["faces"].items():
            loc = resolve(f.get("texture", "#0"))
            if loc not in cache: cache[loc] = load_tex(loc)
            pts = rot_pts(corners(e["from"], e["to"], d), e.get("rotation"))
            u0, v0, u1, v1 = f.get("uv", [0, 0, 16, 16])
            uv = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            r = f.get("rotation", 0) // 90
            uv = uv[-r:] + uv[:-r] if r else uv
            polys.append((pts, [(u / 16, v / 16) for u, v in uv], cache[loc], glow))
    return polys, disp

def corners(fr, to, d):
    x0, y0, z0 = fr; x1, y1, z1 = to
    return {"north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[d]

def rot_pts(pts, r):
    if not r: return pts
    o = np.array(r["origin"], float); a = math.radians(r["angle"]); c, s = math.cos(a), math.sin(a)
    out = []
    for p in pts:
        x, y, z = np.array(p, float) - o
        q = {"x": (x, y * c - z * s, y * s + z * c), "y": (x * c + z * s, y, -x * s + z * c), "z": (x * c - y * s, x * s + y * c, z)}[r["axis"]]
        out.append(tuple(np.array(q) + o))
    return out

# ------------------------------------------------------------------ OBJ models
def load_obj(path, textures=None):
    vs, vts, polys, tex = [], [], [], None
    if textures:
        t0 = next(iter(textures.values()))
        if not t0.startswith("#"): tex = load_tex(t0)
    d = os.path.dirname(path)
    for line in open(path):
        t = line.split()
        if not t: continue
        if t[0] == "mtllib" and tex is None and os.path.exists(os.path.join(d, t[1])):
            for ml in open(os.path.join(d, t[1])):
                mt = ml.split()
                if mt and mt[0] == "map_Kd":
                    m = re.match(r"(?:(\w+):)?(.+?)(?:\.png)?$", mt[1])
                    tex = load_tex((m.group(1) or NS) + ":" + m.group(2))
        elif t[0] == "v": vs.append(tuple(float(x) * 16 for x in t[1:4]))
        elif t[0] == "vt": vts.append((float(t[1]), 1 - float(t[2])))
        elif t[0] == "f":
            idx = [x.split("/") for x in t[1:]]
            pts = [vs[int(i[0]) - 1] for i in idx]
            uv = [vts[int(i[1]) - 1] if len(i) > 1 and i[1] else (0, 0) for i in idx]
            polys.append((pts, uv, None, False))
    if tex is None:
        name = os.path.splitext(os.path.basename(path))[0]
        tex = load_tex(NS + ":item/" + name)
    return [(p, uv, tex, g) for p, uv, _, g in polys], {}

# ------------------------------------------------------------------ drawing
def render(polys, size, yaw, pitch, centre, span, bg=(24, 26, 34)):
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    def view(p):
        x, y, z = p[0] - centre[0], p[1] - centre[1], p[2] - centre[2]
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return x, y, z
    light = np.array([0.4, 0.8, 0.45]); light /= np.linalg.norm(light)
    frags = []
    for pts, uv, tex, glow in polys:
        P = np.array(pts, float)
        n = np.cross(P[1] - P[0], P[2] - P[0]); nl = np.linalg.norm(n)
        shade = 1.0 if glow or nl < 1e-9 else 0.55 + 0.45 * abs(float(n @ light) / nl)
        th, tw = tex.shape[0], tex.shape[1]
        tris = [(0, 1, 2), (0, 2, 3)] if len(P) == 4 else [(0, i, i + 1) for i in range(1, len(P) - 1)]
        for a, b, c in tris:
            UV = np.array([uv[a], uv[b], uv[c]])
            k = int(max(1, min(10, max(np.ptp(UV[:, 0]) * tw, np.ptp(UV[:, 1]) * th))))
            for i in range(k):
                for j in range(k - i):
                    for flip in ((0,), (0, 1))[i + j < k - 1]:
                        if flip == 0: bar = [(i, j), (i + 1, j), (i, j + 1)]
                        else: bar = [(i + 1, j), (i + 1, j + 1), (i, j + 1)]
                        ws = [(1 - (u + v) / k, u / k, v / k) for u, v in bar]
                        q = [view(w[0] * P[a] + w[1] * P[b] + w[2] * P[c]) for w in ws]
                        m = np.mean(ws, axis=0)
                        tu, tv = m @ UV
                        col = tex[min(th - 1, max(0, int(tv * th))), min(tw - 1, max(0, int(tu * tw)))].astype(float)
                        if col[3] < 8: continue
                        frags.append((sum(p[2] for p in q) / 3, q, col[:3] * shade, col[3] / 255))
    frags.sort(key=lambda t: -t[0])
    img = Image.new("RGB", (size, size), bg); d = ImageDraw.Draw(img, "RGBA")
    scale = size / span
    for _, q, col, al in frags:
        d.polygon([(size / 2 + p[0] * scale, size / 2 - p[1] * scale) for p in q], fill=(*np.clip(col, 0, 255).astype(int), int(al * 255)))
    return img

def bounds(polys):
    a = np.array([p for pts, *_ in polys for p in pts], float)
    return a.min(axis=0), a.max(axis=0)

def preview(model, out):
    if model.endswith(".obj") or os.path.exists(model + ".obj"): polys, disp = load_obj(model if model.endswith(".obj") else model + ".obj")
    else:
        cand = [model] if os.path.exists(model) else [NS + ":item/" + model.removesuffix(".json") + "_3d", NS + ":item/" + model.removesuffix(".json")]
        p = next((c for c in cand if os.path.exists(c) or os.path.exists(res(c, "models", ".json"))), None)
        obj = os.path.join(ASSETS, NS, "models", "item", model + ".obj")
        if p is None and os.path.exists(obj): polys, disp = load_obj(obj)
        elif p is None: sys.exit("no model: " + model)
        else: polys, disp = load_json(p)
    lo, hi = bounds(polys); c = (lo + hi) / 2; span = float(max(hi - lo)) * 1.1 + 1
    long_axis = int(np.argmax(hi - lo))
    S = 420
    sheet = Image.new("RGB", (S * 4 + 200, S), (24, 26, 34))
    sheet.paste(render(polys, S, 90, 0, c, span), (0, 0))
    sheet.paste(render(polys, S, 35, 15, c, span), (S, 0))
    lowc, highc = c.copy(), c.copy()
    lowc[long_axis] = lo[long_axis] + (hi - lo)[long_axis] * 0.22; highc[long_axis] = hi[long_axis] - (hi - lo)[long_axis] * 0.18
    sheet.paste(render(polys, S, 55, 20, lowc, span * 0.4), (2 * S, 0))
    sheet.paste(render(polys, S, 70, 10, highc, span * 0.4), (3 * S, 0))
    g = disp.get("gui")
    if g:   # the inventory icon: the model through its gui transform, at slot size
        rx, ry, rz = [math.radians(x) for x in g.get("rotation", [0, 0, 0])]
        def R(p):
            x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
            x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)   # (Minecraft: R = Rx * Ry * Rz)
            x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
            y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
            sc = g.get("scale", [1, 1, 1]); t = g.get("translation", [0, 0, 0])
            return (x * sc[0] + t[0] + 8, y * sc[1] + t[1] + 8, z * sc[2] + t[2] + 8)
        gp = [([R(p) for p in pts], uv, tex, glow) for pts, uv, tex, glow in polys]
        ic = render(gp, 256, 0, 0, (8, 8, 8), 16)
        sheet.paste(ic.resize((160, 160), Image.LANCZOS), (S * 4 + 20, 40))
        sheet.paste(ic.resize((32, 32), Image.LANCZOS).resize((96, 96), Image.NEAREST), (S * 4 + 52, 230))
    name = os.path.basename(model).split(":")[-1].removesuffix(".json").removesuffix(".obj")
    ImageDraw.Draw(sheet).text((6, 6), name + "  -  side / three-quarter / lower close-up / upper close-up / icon", fill=(230, 230, 230))
    os.makedirs(out, exist_ok=True)
    f = os.path.join(out, name + "_preview.png"); sheet.save(f); print(f)

if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("models", nargs="+"); ap.add_argument("--out", default="/tmp/model_preview")
    a = ap.parse_args()
    for m in a.models: preview(m, a.out)
