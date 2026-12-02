"""The Magic Knight Exam's own bosses (64 x 64, the player layout) - original designs; their shield, book-mask pages and
seal crown are drawn by the mod's effects, not painted here:

  exam_proctor   The Gauntlet Proctor: tarnished bronze and slate plate, a tabard with the Exam's seal (an open book
                 crossed by a sword), a faceless visor with one amber slit
  exam_archivist The Archivist: ink-blue robes stitched with page margins, an open book worn over the face as a mask,
                 parchment cuffs, ink-stained hands
  exam_seal      The Seventh Seal: armour-robes in a black-and-white checker, a white half-cape, a featureless black
                 face with a thin white line, silver gauntlets

python3 tools/exam_boss_skins.py [OUT_DIR]   (default: the mod's textures/entity)
"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import rival_skins as rs
from rival_skins import Skin, shade

if len(sys.argv) > 1: rs.OUT = sys.argv[1]
T = (0, 0, 0, 0)
BRONZE, SLATE, AMBER, CLOTH = (150, 110, 62), (70, 76, 84), (255, 190, 70), (120, 34, 38)
INK, PARCH, INKD = (34, 44, 92), (214, 198, 160), (18, 22, 46)
WHITE, BLACK, SILVER = (226, 224, 218), (26, 26, 30), (168, 172, 180)


GOLD, GOLDL, LEATHER = (206, 160, 60), (250, 214, 120), (92, 62, 40)
SIDES = ("front", "back", "left", "right")


def edge_light(s, part, faces=SIDES, top=1.25, bottom=0.7):
    """A plate's top row catches the light, its bottom row is in shadow."""
    from rival_skins import faces as F
    for f in faces:
        x, y, w, h = F(part, s.slim)[f]
        for i in range(w):
            c = s.im.getpixel((x + i, y))
            if c[3]: s.im.putpixel((x + i, y), shade(c, top))
            c = s.im.getpixel((x + i, y + h - 1))
            if c[3]: s.im.putpixel((x + i, y + h - 1), shade(c, bottom))


def mail(s, part, base, faces=SIDES):
    """Chain mail: a fine ring pattern - light and dark dots in staggered rows."""
    s.fill(part, base, 4, faces_only=faces)
    for f in faces:
        from rival_skins import faces as F
        x, y, w, h = F(part, s.slim)[f]
        for i in range(w):
            for j in range(h):
                if (i + (j % 2)) % 2 == 0: s.px(part, f, i, j, shade(base, 1.28 - 0.18 * j / h), 3)


def proctor():
    """The Gauntlet Proctor: bronze and slate, a red tabard with the Exam's seal, an amber visor slit."""
    s = Skin(501, False)
    # the helm: bronze, a raised crest down the middle, a riveted brow band, the visor, breaths, cheek guards
    s.fill("head", BRONZE, 7)
    for f in ("top", "back"):
        for j in range(8): s.px("head", f, 3, j, shade(BRONZE, 1.3), 3); s.px("head", f, 4, j, shade(BRONZE, 1.15), 3)
    for f in SIDES: s.rows("head", f, 2, 3, shade(BRONZE, 0.75), 4)
    for f in SIDES:
        for i in (0, 2, 5, 7): s.px("head", f, i, 2, GOLDL, 3)                       # rivets on the brow band
    s.rows("head", "front", 3, 6, (22, 18, 16), 2)                                  # the visor
    for i in range(1, 7): s.px("head", "front", i, 4, AMBER if i in (2, 3, 4, 5) else shade(AMBER, 0.7), 4)
    for i in (2, 3, 4, 5): s.px("head", "front", i, 3, shade(AMBER, 0.35), 2)      # the slit's glow above it
    for i in (2, 4, 6): s.px("head", "front", i - 1, 6, (30, 24, 20), 2)            # breaths
    for f in ("left", "right"): s.rows("head", f, 3, 7, shade(BRONZE, 0.85), 5); s.px("head", f, 3, 4, GOLDL, 2)
    s.rows("head", "front", 7, 8, SLATE, 6)
    s.clear("hat")
    s.fill("hat", shade(BRONZE, 1.1), 6, faces_only=("top",))                       # the crest, raised
    for f in ("front", "back", "left", "right"):
        for i in range(8):
            for j in range(8): s.px("hat", f, i, j, T, 0)
    # the body: mail under a bronze breastplate rim, the tabard with its seal, a belt and buckle
    mail(s, "body", SLATE)
    for f in ("front", "back"): s.rows("body", f, 0, 2, BRONZE, 6); s.rows("body", f, 0, 1, shade(BRONZE, 1.3), 4)
    s.fill("jacket", CLOTH, 6, grain="v", faces_only=("front", "back"))
    for f in ("front", "back"):
        for j in range(12):
            for i in (0, 7): s.px("jacket", f, i, j, T, 0)
            s.px("jacket", f, 1, j, GOLD, 4); s.px("jacket", f, 6, j, GOLD, 4)    # gold trim down both edges
        s.rows("jacket", f, 11, 12, GOLD, 4, 1, 7)
        for i in (1, 6): s.px("jacket", f, i, 11, shade(GOLD, 0.7), 2)
    for f in ("left", "right"):
        for i in range(4):
            for j in range(12): s.px("jacket", f, i, j, T, 0)
    for i, j in ((2, 3), (3, 3), (4, 3), (5, 3), (2, 4), (5, 4)): s.px("jacket", "front", i, j, PARCH, 3)   # the open book
    for i, j in ((3, 4), (4, 4)): s.px("jacket", "front", i, j, shade(PARCH, 0.75), 3)
    for j in range(1, 9): s.px("jacket", "front", 3 if j < 5 else 4, j, (226, 228, 236), 3) if j not in (3, 4) else None   # the sword through it
    s.px("jacket", "front", 2, 2, GOLDL, 2); s.px("jacket", "front", 3, 2, GOLDL, 2); s.px("jacket", "front", 4, 2, GOLDL, 2)   # its hilt
    for f in SIDES: s.rows("body", f, 7, 8, LEATHER, 6)
    for f in ("front", "back"):
        for i in range(8): s.px("jacket", f, i, 7, LEATHER, 6) if i not in (0, 7) else None
    s.px("jacket", "front", 3, 7, GOLDL, 2); s.px("jacket", "front", 4, 7, GOLD, 2)   # the buckle
    # the arms: mail, bronze pauldrons (riveted, lit on top), bracers with straps, dark gauntlets with lit knuckles
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        mail(s, a, SLATE)
        s.fill(sl, BRONZE, 7)
        cut_rows(s, sl, 4, 6)
        edge_light(s, sl)
        for f in SIDES: s.rows(sl, f, 3, 4, shade(BRONZE, 0.7), 3); s.px(sl, f, 1, 1, GOLDL, 2); s.px(sl, f, 2, 1, GOLDL, 2)
        for f in SIDES: s.rows(sl, f, 6, 10, shade(BRONZE, 0.9), 6); s.rows(sl, f, 7, 8, LEATHER, 4)
        for f in SIDES: s.rows(sl, f, 10, 12, (58, 44, 30), 4)
        for f in ("front", "right", "left"): s.px(sl, f, 1, 10, shade(BRONZE, 1.2), 2); s.px(sl, f, 2, 10, shade(BRONZE, 1.2), 2)
        s.fill(sl, shade(BRONZE, 1.2), 6, faces_only=("top",))
    # the legs: mail, a short tabard skirt, bronze knee cops and greaves, dark boots
    for l, pp in (("rleg", "rpants"), ("lleg", "lpants")):
        mail(s, l, SLATE)
        s.fill(pp, BRONZE, 7)
        cut_rows(s, pp, 0, 4)
        for f in ("front", "back"): s.rows(pp, f, 0, 3, CLOTH, 6)
        for f in SIDES: s.rows(pp, f, 4, 6, shade(BRONZE, 1.25), 4); s.rows(pp, f, 6, 7, shade(BRONZE, 0.7), 3)
        for f in SIDES: s.rows(pp, f, 11, 12, (40, 32, 24), 3)
        for f in ("front",): s.px(pp, f, 1, 8, GOLDL, 2); s.px(pp, f, 2, 8, GOLDL, 2)
    s.save("exam_proctor")


def archivist():
    """The Archivist: ink-blue robes stitched with page margins, an open book worn as a mask, scrolls and quills."""
    s = Skin(502, False)
    s.fill("head", INKD, 3)
    for i in (2, 5): s.px("head", "front", i, 4, (110, 220, 230), 3)                # eyes glinting behind the pages
    s.fill("hat", INK, 5)
    for f in ("left", "right", "back", "top"):                                     # the hood's folds
        from rival_skins import faces as F
        x, y, w, h = F("hat", False)[f]
        for i in range(w):
            for j in range(h):
                if (i + j) % 3 == 0: s.px("hat", f, i, j, shade(INK, 1.3), 3)
    for i in range(8):                                                              # the book: two pages, a leather spine
        for j in range(1, 8):
            if i in (3, 4): s.px("hat", "front", i, j, (110, 70, 44) if j % 2 else (130, 86, 54), 3)
            else:
                k = 1.0 - 0.06 * abs(i - (1 if i < 3 else 6))
                s.px("hat", "front", i, j, shade(PARCH, k), 4)
    for i in (0, 7):
        for j in range(1, 8): s.px("hat", "front", i, j, shade(PARCH, 0.82), 3)  # the page edges, curling
    for j in (2, 4, 6):                                                              # lines of writing (and a gap where the eyes are)
        for i in (1, 2, 5, 6):
            if not (j == 4 and i in (2, 5)): s.px("hat", "front", i, j, (70, 58, 54), 3)
    for i in (2, 5): s.px("hat", "front", i, 4, T, 0)                               # holes in the pages: the eyes show
    s.px("hat", "front", 3, 0, GOLDL, 2); s.px("hat", "front", 4, 0, GOLDL, 2)     # gold at the spine's head
    # the robe
    s.fill("body", INK, 5, grain="v"); s.fill("jacket", INK, 6, grain="v")
    for f in ("front", "back"):
        for j in range(12):
            for i in (1, 6): s.px("jacket", f, i, j, PARCH, 5)                      # page margins down the front
            if j % 2 == 0:
                for i in (0, 2, 5, 7): s.px("jacket", f, i if i in (0, 7) else i, j, shade(PARCH, 0.6), 2) if i in (2, 5) else None   # stitches
        s.rows("jacket", f, 10, 12, shade(INK, 0.7), 5)
        for i in range(8): s.px("jacket", f, i, 11, PARCH, 4) if i % 2 == 0 else None   # a parchment hem
    for f in SIDES: s.rows("jacket", f, 6, 7, (150, 120, 80), 5)                       # a rope belt
    for (i, j) in ((5, 7), (5, 8), (6, 7), (6, 8)): s.px("jacket", "front", i, j, PARCH, 4)   # a scroll hung from it
    s.px("jacket", "front", 5, 9, (150, 40, 40), 2)                                     # its red seal
    for (i, j) in ((2, 2), (2, 3), (2, 4)): s.px("jacket", "front", i, j, (240, 240, 245), 3)   # quills in a breast pocket
    s.px("jacket", "front", 2, 5, (60, 60, 70), 2)
    for (i, j) in ((4, 4), (3, 9), (6, 3)): s.px("jacket", "front", i, j, shade(INKD, 0.8), 2)   # ink stains
    # the sleeves: wide, parchment-lined cuffs, ink-black hands
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, (40, 38, 54), 5)
        s.fill(sl, INK, 6, grain="v")
        for f in SIDES: s.rows(sl, f, 8, 10, PARCH, 4); s.rows(sl, f, 9, 10, shade(PARCH, 0.8), 3)
        cut_rows(s, sl, 10, 12)
        for f in SIDES: s.rows(a, f, 10, 12, (24, 24, 40), 4)
        for f in ("front",): s.px(a, f, 1, 11, (60, 70, 140), 2)
    # the robe's skirt over the legs
    for l, pp in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, INKD, 4); s.fill(pp, INK, 6, grain="v")
        for f in SIDES: s.rows(pp, f, 10, 12, PARCH, 4); s.rows(pp, f, 11, 12, shade(PARCH, 0.75), 3)
        for f in ("front",):
            for j in (3, 6): s.px(pp, f, 1, j, (120, 150, 220), 3)                   # faint runes
    s.save("exam_archivist")


def seal():
    """The Seventh Seal: checkered armour-robes, a white hood and half-cape, a faceless black head, silver gauntlets."""
    s = Skin(503, False)
    s.fill("head", BLACK, 3)
    for i in range(1, 7): s.px("head", "front", i, 4, WHITE if i in (2, 3, 4, 5) else shade(WHITE, 0.6), 1)   # one thin white line
    for f in SIDES: s.px("head", f, 3, 1, SILVER, 2); s.px("head", f, 4, 1, SILVER, 2)   # a circlet's seal on the brow
    s.fill("hat", WHITE, 5)
    for f in ("front",):
        for i in range(8):
            for j in range(1, 8): s.px("hat", f, i, j, T, 0) if 1 <= i <= 6 else None   # the hood, open at the face
    for f in ("left", "right"):
        for i in range(8):
            for j in range(4, 8): s.px("hat", f, i, j, T, 0) if i < 3 else None
    for f in ("front", "left", "right", "back"): s.rows("hat", f, 0, 1, SILVER, 3)     # silver hem round the hood
    for f in ("back", "left", "right"):
        for j in range(8): s.px("hat", f, 2, j, shade(WHITE, 0.85), 2); s.px("hat", f, 5, j, shade(WHITE, 0.85), 2)   # its folds
    # the body: checker, silver trims, a gorget, a belt with a black seal
    s.fill("body", BLACK, 3)
    for f in SIDES:
        from rival_skins import faces as F
        x, y, w, h = F("body", False)[f]
        for i in range(w):
            for j in range(h):
                if (i // 2 + j // 2) % 2 == 0: s.px("body", f, i, j, shade(WHITE, 1.02 - 0.08 * j / h), 3)
    for f in ("front", "back"): s.rows("body", f, 0, 1, SILVER, 3)
    s.clear("jacket")
    for f in ("front",): s.rows("jacket", f, 0, 2, SILVER, 4)
    for i in range(1, 7): s.px("jacket", "front", i, 1, shade(SILVER, 1.25), 2)
    for f in SIDES: s.rows("jacket", f, 7, 8, SILVER, 3)
    s.px("jacket", "front", 3, 7, BLACK, 1); s.px("jacket", "front", 4, 7, BLACK, 1)
    s.px("jacket", "front", 3, 8, shade(SILVER, 0.7), 2); s.px("jacket", "front", 4, 8, shade(SILVER, 0.7), 2)
    for j in range(12): s.px("jacket", "back", 0, j, WHITE, 2); s.px("jacket", "back", 7, j, WHITE, 2)
    s.rows("jacket", "back", 0, 12, WHITE, 3, 1, 7)                                     # the white half-cape
    for j in range(12):
        for i in (2, 5): s.px("jacket", "back", i, j, shade(WHITE, 0.85), 2)           # its folds
    s.rows("jacket", "back", 11, 12, SILVER, 2)
    # the arms: white upper sleeves banded in silver, black forearms, silver gauntlets
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, BLACK, 3)
        s.fill(sl, WHITE, 4)
        for f in SIDES: s.rows(sl, f, 3, 4, SILVER, 3); s.rows(sl, f, 5, 6, SILVER, 3)
        cut_rows(s, sl, 6, 9)
        for f in SIDES: s.rows(sl, f, 9, 12, SILVER, 6); s.rows(sl, f, 9, 10, shade(SILVER, 1.25), 3)
        for f in ("front",): s.px(sl, f, 1, 11, shade(SILVER, 0.7), 2); s.px(sl, f, 2, 11, shade(SILVER, 0.7), 2)
        s.fill(sl, SILVER, 4, faces_only=("top",))
    # the legs: checker robes, silver knee plates, black boots with silver toes
    for l, pp in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, BLACK, 3); s.clear(pp)
        for f in SIDES:
            from rival_skins import faces as F
            x, y, w, h = F(l, False)[f]
            for i in range(w):
                for j in range(h - 2):
                    if (i // 2 + j // 2) % 2 == 1: s.px(l, f, i, j, shade(WHITE, 1.0 - 0.1 * j / h), 3)
            s.rows(pp, f, 5, 7, SILVER, 4); s.rows(pp, f, 5, 6, shade(SILVER, 1.25), 2)
            s.rows(l, f, 10, 12, (22, 22, 26), 2)
        s.px(l, "front", 1, 11, SILVER, 2); s.px(l, "front", 2, 11, SILVER, 2)
    s.save("exam_seal")


def cut_rows(s, part, j0, j1):
    for f in ("front", "back", "left", "right"):
        for j in range(j0, j1):
            for i in range(8): s.px(part, f, i, j, T, 0)


ALL = (proctor, archivist, seal)

if __name__ == "__main__":
    for f in ALL: f()
    print("exam boss skins written to", rs.OUT)
