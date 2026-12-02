"""The Rift Lords' skins (64 x 64, the player layout) - original designs, in the rift's black and violet:

  rift_lord_0  The Hollow Warden: plate of black stone, cracked, with the rift's violet showing through the cracks; a
               visored helm with one slit of light; heavy gauntlets
  rift_lord_1  The Prism Weaver: a hooded robe of pale glass-grey, a faceless hood with two cold points of light,
               shards of prism set down the front and the sleeves
  rift_lord_2  The Rift Sovereign: a tall black figure with a crown of violet spikes, a face of starless dark with a
               crimson eye-line, a mantle edged in violet light and a void core in the chest

python3 tools/rift_lord_skins.py [OUT_DIR]   (default: the mod's textures/entity)
"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import rival_skins as rs
from rival_skins import Skin, shade

if len(sys.argv) > 1: rs.OUT = sys.argv[1]

VIOLET, VGLOW, BLACK, STONE = (130, 60, 200), (210, 150, 255), (20, 16, 26), (46, 42, 52)


def warden():
    s = Skin(301, False)
    for part in ("head", "body", "rarm", "larm", "rleg", "lleg"): s.fill(part, STONE, 7)
    # the helm: a visor with one slit of violet light
    s.rows("head", "front", 0, 8, (58, 54, 64), 6)
    s.rows("head", "front", 3, 5, BLACK, 3)
    for i in range(1, 7): s.px("head", "front", i, 4, VGLOW if i in (2, 3, 4, 5) else VIOLET, 3)
    s.rows("head", "top", 0, 8, (36, 32, 40), 5)
    s.clear("hat")
    for i in (3, 4): s.px("hat", "top", i, 2, VIOLET); s.px("hat", "top", i, 3, VIOLET)   # a crest
    for j in range(0, 3): s.px("hat", "front", 3, j, (36, 32, 40)); s.px("hat", "front", 4, j, (36, 32, 40))
    # cracks of the rift through the plate
    for part, face, pts in (("body", "front", ((1, 2), (2, 3), (2, 4), (3, 5), (4, 5), (5, 6), (5, 7), (6, 8), (3, 9), (2, 10))),
                            ("body", "back", ((6, 1), (5, 2), (5, 3), (4, 4), (4, 5), (3, 7), (2, 8))),
                            ("rarm", "front", ((1, 3), (2, 4), (2, 5), (1, 7))), ("larm", "front", ((2, 2), (1, 3), (2, 6), (2, 7))),
                            ("rleg", "front", ((1, 2), (2, 3), (2, 4))), ("lleg", "front", ((2, 5), (1, 6), (1, 7)))):
        for i, j in pts: s.px(part, face, i, j, VGLOW if (i + j) % 3 == 0 else VIOLET, 4)
    s.px("body", "front", 3, 4, VGLOW, 2); s.px("body", "front", 4, 4, VGLOW, 2)   # the heart of it showing
    for part in ("rarm", "larm"): s.ring(part, 8, 12, (32, 30, 36), 5)   # gauntlets
    for part in ("rleg", "lleg"): s.ring(part, 9, 12, (30, 28, 34), 5)
    s.ring("body", 7, 8, (70, 40, 110), 5)   # a belt
    for p in ("jacket", "rsleeve", "lsleeve", "rpants", "lpants"): s.clear(p)
    for i in range(8): s.px("jacket", "front", i, 0, (64, 60, 70)); s.px("jacket", "back", i, 0, (64, 60, 70))   # pauldron edge
    s.save("rift_lord_0")


def weaver():
    s = Skin(302, False)
    robe, pale, glass = (150, 156, 172), (214, 222, 236), (180, 230, 255)
    s.fill("head", (14, 14, 20), 3)   # no face - only the dark of the hood
    for i in (2, 5): s.px("head", "front", i, 4, glass, 2)
    s.px("head", "front", 2, 5, (120, 170, 210), 2); s.px("head", "front", 5, 5, (120, 170, 210), 2)
    s.clear("hat")
    s.fill("hat", robe, 6, faces_only=("top", "back", "left", "right"))
    s.rows("hat", "front", 0, 2, robe, 6)
    for j in range(2, 8): s.px("hat", "front", 0, j, robe); s.px("hat", "front", 7, j, robe)
    s.fill("body", robe, 7, grain="v")
    for part in ("rarm", "larm"): s.fill(part, robe, 7, grain="v"); s.ring(part, 10, 12, pale, 4)
    for part in ("rleg", "lleg"): s.fill(part, shade(robe, 0.85), 7, grain="v")
    for j in range(12): s.px("body", "front", 3, j, pale, 4); s.px("body", "front", 4, j, pale, 4)
    for j in (2, 5, 8): s.px("body", "front", 3, j, glass, 2); s.px("body", "front", 4, j, glass, 2)   # prism shards down the front
    for part in ("rarm", "larm"):
        for j in (3, 6): s.px(part, "front", 1, j, glass, 2); s.px(part, "front", 2, j, glass, 2)
    for p in ("rsleeve", "lsleeve", "jacket"): s.clear(p)
    for i in range(8): s.px("jacket", "front", i, 11, pale); s.px("jacket", "back", i, 11, pale)   # the hem
    for l, p in (("rleg", "rpants"), ("lleg", "lpants")): s.clear(p); s.ring(p, 0, 8, robe, 6)   # the robe falls past the knees
    s.save("rift_lord_1")


def sovereign():
    s = Skin(303, False)
    mantle, crimson = (34, 22, 48), (220, 40, 70)
    s.fill("head", BLACK, 3)
    for i in range(1, 7): s.px("head", "front", i, 4, crimson if i in (2, 5) else (90, 20, 40), 2)   # a crimson eye-line
    for i, j in ((3, 6), (4, 6)): s.px("head", "front", i, j, (40, 30, 56), 2)
    for part in ("body", "rarm", "larm", "rleg", "lleg"): s.fill(part, mantle, 6)
    # the void core
    for i, j, c in ((3, 3, VGLOW), (4, 3, VGLOW), (3, 4, VGLOW), (4, 4, VGLOW), (2, 3, VIOLET), (5, 3, VIOLET), (2, 4, VIOLET), (5, 4, VIOLET),
                    (3, 2, VIOLET), (4, 2, VIOLET), (3, 5, VIOLET), (4, 5, VIOLET)):
        s.px("body", "front", i, j, c, 2)
    # the crown of violet spikes
    s.clear("hat")
    for f in ("front", "back", "left", "right"):
        for i in range(0, 8, 2):
            s.px("hat", f, i, 0, VGLOW, 3); s.px("hat", f, i, 1, VIOLET, 3)
        s.rows("hat", f, 2, 3, (70, 40, 120), 4)
    # the mantle's edge of light
    for p in ("jacket", "rsleeve", "lsleeve", "rpants", "lpants"): s.clear(p)
    for f in ("front", "back", "left", "right"):
        s.rows("jacket", f, 0, 2, (60, 34, 96), 4)
    for j in range(2, 12):
        s.px("jacket", "front", 0, j, VIOLET, 4); s.px("jacket", "front", 7, j, VIOLET, 4)
    s.fill("jacket", mantle, 5, faces_only=("back",))
    for i in range(8): s.px("jacket", "back", i, 11, VIOLET, 4)
    for part in ("rarm", "larm"): s.ring(part, 10, 12, (60, 34, 96), 4); s.px(part, "front", 1, 11, VGLOW, 2)
    for part in ("rleg", "lleg"): s.ring(part, 10, 12, BLACK, 3)
    s.save("rift_lord_2")


if __name__ == "__main__":
    warden(); weaver(); sovereign()
    print("rift lord skins written to", rs.OUT)
