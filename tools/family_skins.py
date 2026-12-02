"""Skins for the wild families and the night hunter (64 x 64, the player layout; original designs, painted here):

  the Mirefolk (marshes and swamps)
    bog_crawler   mud-green skin, moss for hair, bark plates strapped over a reed tunic
    mire_hexer    a hooded robe of rotting green, a wax-pale face, eyes like marsh-lights
    fen_matron    their leader: bark-brown skin, a cloak of moss, beads of bone down the front
  the Stonefolk (mountains and hills)
    scree_brute   grey stone-flecked skin, a slate kilt, plates of rock on the shoulders
    stonecaller   a slate robe with amber runes down the front, a stone-grey beard
    peak_warden   their leader: a horned iron helm, a mail coat with stone studs
  the Sandwraiths (deserts and badlands)
    dune_stalker  wrapped in sand-coloured cloth, a dark band over the eyes
    sandwraith    veiled, glowing amber eyes, a ragged sash and bare dark arms
    sun_herald    their leader: gold and white robes, a sun-red sash, a gilded veil
  and the night hunter
    gloamstalker  a long black coat lined in deep blue, a smooth mask with one blue slit
  the Rimefolk (snow and ice)
    rime_brute    frost-blue skin, a white fur mantle, rime on the brows
    frost_chanter a white robe with pale blue runes, a hood rimmed in frost, a silver beard
    hoarfrost_jarl their leader: a crown of ice, a blue-steel coat frosted white, a fur cloak
  the Hollowfolk (caves and the deep dark)
    hollow_crawler gaunt grey skin, no eyes - a teal glow where they'd be, ragged wraps
    hollow_singer  tattered dark robes, a teal glow from the mouth, bare grey hands
    deepwarden     their leader: a shell of dark stone plates, a teal lantern-heart in the chest
  the Ironbound Twins (a tier II bounty)
    twin_haldric  dark iron plate, a red tabard, a closed helm with a cross slit
    twin_oswin    the same iron, a blue tabard, an open helm, a scarred face

python3 tools/family_skins.py [OUT_DIR]   (default: the mod's textures/entity)
"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
import rival_skins as rs
from rival_skins import Skin, shade

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/iron_spell_grimoire/textures/entity")
rs.OUT = OUT
T = (0, 0, 0, 0)


def limbs(s, arm, leg, foot=None, cuff=None, hand=None):
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, arm, 8); s.clear(sl)
        if hand: s.ring(a, 10, 12, hand, 5)
        if cuff: s.ring(sl, 8, 10, cuff, 6)
    for l, p in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, leg, 8); s.clear(p)
        if foot: s.ring(l, 9, 12, foot, 6)


def bog_crawler():
    s = Skin(101, False)
    skin, moss, bark, reed = (92, 112, 70), (60, 92, 44), (82, 60, 40), (128, 120, 72)
    s.face(skin, moss, (210, 200, 90), mouth=(52, 60, 40), fringe=3, sides=6)
    s.clear("hat"); s.rows("hat", "top", 0, 8, moss, 16); s.rows("hat", "back", 0, 4, moss, 16)
    s.fill("body", reed, 10, grain="v")
    s.fill("jacket", bark, 12, grain="h")
    for j in range(12):
        for i in range(8):
            if (i + j) % 5 == 0 or j in (5, 6) and i in (3, 4): s.px("jacket", "front", i, j, T, 0)   # straps between the plates
    limbs(s, skin, shade(reed, 0.8), foot=(48, 52, 34), hand=shade(skin, 0.9))
    s.ring("rsleeve", 0, 3, bark, 10); s.ring("lsleeve", 0, 3, bark, 10)
    s.save("family_bog_crawler")


def mire_hexer():
    s = Skin(102, True)
    robe, rot, wax, light = (56, 78, 52), (40, 56, 38), (214, 214, 190), (170, 255, 150)
    s.face(wax, rot, light, mouth=(120, 120, 100), fringe=1, sides=8)
    s.fill("hat", robe, 10)   # the hood
    for i in range(1, 7):
        for j in range(2, 8): s.px("hat", "front", i, j, T, 0)
    s.fill("body", rot, 8); s.fill("jacket", robe, 10, grain="v")
    for j in range(0, 12, 2): s.px("jacket", "front", 3, j, light, 10); s.px("jacket", "front", 4, j + 1, shade(light, 0.7), 10)
    limbs(s, robe, rot, foot=(36, 30, 26), hand=wax)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 10, robe, 10)
    for p in ("rpants", "lpants"): s.ring(p, 0, 10, robe, 10)   # the robe falls to the shins
    s.save("family_mire_hexer")


def fen_matron():
    s = Skin(103, True)
    bark, moss, bone, eye = (100, 74, 52), (64, 98, 50), (226, 218, 192), (240, 220, 120)
    s.face(bark, moss, eye, mouth=(70, 46, 36), fringe=2, sides=8)
    s.clear("hat"); s.rows("hat", "back", 0, 8, moss, 16)
    for f in ("left", "right"): s.rows("hat", f, 0, 8, moss, 16)
    s.fill("body", shade(moss, 0.8), 8); s.fill("jacket", moss, 14, grain="v")
    for j in range(1, 11, 2):
        s.px("jacket", "front", 3, j, bone, 6); s.px("jacket", "front", 4, j, bone, 6)
    for j in range(12): s.px("jacket", "front", 2, j, T, 0); s.px("jacket", "front", 5, j, T, 0)
    limbs(s, bark, shade(moss, 0.7), foot=(50, 40, 30), hand=bark)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 7, moss, 14)
    for p in ("rpants", "lpants"): s.ring(p, 0, 11, moss, 14)
    s.save("family_fen_matron")


def scree_brute():
    s = Skin(104, False)
    stone, slate, dark, eye = (128, 126, 122), (82, 86, 94), (60, 60, 64), (230, 150, 60)
    s.face(stone, dark, eye, mouth=(80, 76, 72), fringe=0, sides=0, brow=dark)
    for i, j in ((0, 1), (7, 2), (2, 7), (6, 6)): s.px("head", "front", i, j, shade(stone, 0.75))   # flecks of stone
    s.clear("hat")
    s.fill("body", stone, 10); s.fill("jacket", T, 0)
    s.clear("jacket"); s.ring("jacket", 7, 12, slate, 8)   # the kilt
    s.rows("jacket", "front", 6, 7, (110, 80, 50))
    limbs(s, stone, slate, foot=dark, hand=shade(stone, 0.9))
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 3, shade(stone, 0.7), 12)   # rock plates
    s.save("family_scree_brute")


def stonecaller():
    s = Skin(105, False)
    skin, slate, beard, amber = (160, 150, 140), (70, 76, 88), (170, 170, 166), (250, 180, 70)
    s.face(skin, beard, amber, mouth=(100, 90, 86), fringe=1, sides=4, beard=beard)
    s.fill("hat", slate, 10)
    for i in range(1, 7):
        for j in range(2, 8): s.px("hat", "front", i, j, T, 0)
    s.fill("body", shade(slate, 0.8), 8); s.fill("jacket", slate, 10, grain="v")
    for j in (1, 3, 5, 7, 9): s.px("jacket", "front", 3 + j % 2, j, amber, 6)   # runes down the front
    limbs(s, slate, shade(slate, 0.8), foot=(54, 50, 48), hand=skin)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 10, slate, 10); s.ring(sl, 9, 10, amber, 4)
    for p in ("rpants", "lpants"): s.ring(p, 0, 9, slate, 10)
    s.save("family_stonecaller")


def peak_warden():
    s = Skin(106, False)
    skin, iron, mail, stone, eye = (176, 150, 132), (96, 100, 108), (130, 134, 140), (150, 146, 140), (220, 120, 60)
    s.face(skin, iron, eye, mouth=(110, 80, 70), fringe=3, sides=8, beard=(120, 110, 100))
    s.fill("hat", iron, 8)
    for i in range(1, 7):
        for j in range(4, 8): s.px("hat", "front", i, j, T, 0)
    for j in range(3, 7): s.px("hat", "front", 3, j, iron); s.px("hat", "front", 4, j, iron)   # the nasal
    s.fill("body", mail, 12, grain="h"); s.fill("jacket", T, 0); s.clear("jacket")
    for j in (2, 5, 8): s.px("jacket", "front", 2, j, stone); s.px("jacket", "front", 5, j, stone)
    s.ring("jacket", 9, 12, mail, 10)
    limbs(s, mail, shade(iron, 0.8), foot=(60, 56, 54), hand=(84, 70, 60))
    s.save("family_peak_warden")


def dune_stalker():
    s = Skin(107, False)
    wrap, dark, sand, eye = (210, 186, 140), (52, 40, 32), (190, 160, 110), (240, 200, 110)
    s.fill("head", wrap, 10, grain="h")
    s.rows("head", "front", 3, 5, dark, 6)
    s.px("head", "front", 2, 4, eye, 4); s.px("head", "front", 5, 4, eye, 4)
    s.clear("hat"); s.rows("hat", "back", 4, 8, wrap, 10)
    s.fill("body", wrap, 10, grain="h"); s.clear("jacket"); s.rows("jacket", "front", 6, 8, (140, 60, 40), 8)
    limbs(s, wrap, sand, foot=(120, 96, 70), hand=shade(wrap, 0.9))
    s.save("family_dune_stalker")


def sandwraith():
    s = Skin(108, True)
    veil, skin, sash, glow = (200, 176, 130), (70, 56, 50), (170, 80, 50), (255, 190, 80)
    s.fill("head", skin, 6)
    s.fill("head", veil, 10, faces_only=("top", "back", "left", "right"))
    s.rows("head", "front", 0, 3, veil, 10); s.rows("head", "front", 5, 8, veil, 10)
    s.px("head", "front", 2, 4, glow, 3); s.px("head", "front", 5, 4, glow, 3)
    s.fill("hat", veil, 10)
    for i in range(8):
        for j in (3, 4): s.px("hat", "front", i, j, T, 0)
    s.fill("body", skin, 6); s.clear("jacket")
    for j in range(12): s.px("jacket", "front", (j // 2) % 8, j, sash, 6); s.px("jacket", "back", 7 - (j // 2) % 8, j, sash, 6)
    limbs(s, skin, veil, foot=(90, 70, 50))
    for p in ("rpants", "lpants"): s.ring(p, 0, 12, veil, 12)
    s.save("family_sandwraith")


def sun_herald():
    s = Skin(109, False)
    skin, white, gold, red, glow = (190, 140, 108), (240, 236, 220), (220, 178, 80), (190, 50, 36), (255, 220, 140)
    s.face(skin, gold, glow, mouth=(140, 90, 70), fringe=2, sides=6)
    s.fill("hat", gold, 6)
    for i in range(8):
        for j in range(3, 8): s.px("hat", "front", i, j, T, 0) if j < 5 else s.px("hat", "front", i, j, gold if i % 2 else T, 4)   # a gilded veil, in strings
    s.fill("body", white, 6); s.fill("jacket", white, 6, grain="v")
    for j in range(12): s.px("jacket", "front", 3, j, gold, 4); s.px("jacket", "front", 4, j, gold, 4)
    s.rows("jacket", "front", 6, 8, red, 6); s.rows("jacket", "back", 6, 8, red, 6)
    limbs(s, white, white, foot=gold, hand=skin)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 10, white, 6); s.ring(sl, 9, 10, gold, 4)
    for p in ("rpants", "lpants"): s.ring(p, 0, 11, white, 6); s.ring(p, 10, 11, gold, 4)
    s.save("family_sun_herald")


def gloamstalker():
    s = Skin(110, True)
    mask, coat, line, slit = (30, 30, 36), (16, 16, 20), (24, 40, 96), (90, 150, 255)
    s.fill("head", mask, 4)
    for i in range(1, 7): s.px("head", "front", i, 4, slit, 3)
    s.fill("hat", coat, 6)
    for i in range(1, 7):
        for j in range(1, 8): s.px("hat", "front", i, j, T, 0)
    s.fill("body", line, 6); s.fill("jacket", coat, 6, grain="v")
    for j in range(12): s.px("jacket", "front", 3, j, T, 0); s.px("jacket", "front", 4, j, T, 0)
    for j in range(12): s.px("jacket", "front", 2, j, line, 4); s.px("jacket", "front", 5, j, line, 4)
    limbs(s, coat, coat, foot=(10, 10, 14), hand=(40, 40, 50))
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 11, coat, 6); s.ring(sl, 10, 11, line, 4)
    for p in ("rpants", "lpants"): s.ring(p, 0, 12, coat, 6); s.ring(p, 11, 12, line, 4)
    s.save("family_gloamstalker")


def rime_brute():
    s = Skin(111, False)
    skin, fur, rime, eye = (150, 186, 214), (232, 236, 240), (210, 236, 255), (40, 90, 170)
    s.face(skin, fur, eye, mouth=(90, 120, 150), fringe=1, sides=4, brow=rime)
    s.clear("hat")
    s.fill("body", shade(skin, 0.9), 8); s.fill("jacket", fur, 10, grain="v")
    for j in range(4, 12):
        for i in range(2, 6): s.px("jacket", "front", i, j, T, 0)
    limbs(s, skin, (120, 110, 100), foot=(80, 70, 60), hand=shade(skin, 0.9))
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 4, fur, 10)
    s.save("family_rime_brute")


def frost_chanter():
    s = Skin(112, False)
    skin, robe, rune, beard, eye = (200, 196, 200), (236, 240, 246), (120, 190, 255), (210, 214, 220), (120, 190, 255)
    s.face(skin, beard, eye, mouth=(150, 150, 160), fringe=1, sides=4, beard=beard)
    s.fill("hat", robe, 6)
    for i in range(1, 7):
        for j in range(2, 8): s.px("hat", "front", i, j, T, 0)
    s.ring("hat", 0, 1, rune, 6)
    s.fill("body", shade(robe, 0.9), 6); s.fill("jacket", robe, 6, grain="v")
    for j in (1, 3, 5, 7, 9): s.px("jacket", "front", 3 + j % 2, j, rune, 6)
    limbs(s, robe, shade(robe, 0.9), foot=(150, 160, 180), hand=skin)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 10, robe, 6); s.ring(sl, 9, 10, rune, 4)
    for p in ("rpants", "lpants"): s.ring(p, 0, 11, robe, 6)
    s.save("family_frost_chanter")


def hoarfrost_jarl():
    s = Skin(113, False)
    skin, steel, frost, fur, eye = (176, 196, 214), (70, 96, 130), (226, 240, 250), (150, 140, 130), (60, 160, 255)
    s.face(skin, frost, eye, mouth=(110, 120, 140), fringe=2, sides=6, beard=frost)
    s.clear("hat")
    s.fill("body", steel, 10, grain="h"); s.fill("jacket", T, 0); s.clear("jacket")
    for j in range(12): s.px("jacket", "front", 0, j, frost, 6); s.px("jacket", "front", 7, j, frost, 6)
    s.rows("jacket", "back", 0, 12, fur, 12)   # the fur cloak
    limbs(s, steel, shade(steel, 0.85), foot=(50, 60, 80), hand=(90, 100, 120))
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 3, frost, 6)
    s.save("family_hoarfrost_jarl")


def hollow_crawler():
    s = Skin(114, True)
    skin, wrap, glow = (110, 112, 116), (60, 58, 56), (80, 230, 210)
    s.fill("head", skin, 8)
    for i in (1, 2, 5, 6): s.px("head", "front", i, 4, glow, 4)
    for i in range(2, 6): s.px("head", "front", i, 6, (40, 40, 44))
    s.clear("hat")
    s.fill("body", skin, 8); s.clear("jacket")
    for j in range(0, 12, 3): s.rows("jacket", "front", j, j + 1, wrap, 8)
    limbs(s, skin, wrap, foot=(40, 40, 44), hand=shade(skin, 0.8))
    s.save("family_hollow_crawler")


def hollow_singer():
    s = Skin(115, True)
    skin, robe, glow = (120, 122, 128), (34, 36, 44), (90, 240, 220)
    s.fill("head", skin, 6)
    for i in (2, 5): s.px("head", "front", i, 4, (30, 30, 34))
    for i in range(2, 6): s.px("head", "front", i, 6, glow, 4)
    s.px("head", "front", 3, 7, glow, 4); s.px("head", "front", 4, 7, glow, 4)
    s.fill("hat", robe, 6)
    for i in range(1, 7):
        for j in range(2, 8): s.px("hat", "front", i, j, T, 0)
    s.fill("body", robe, 6); s.fill("jacket", robe, 8, grain="v")
    for j in range(12):
        if j % 4 == 3: s.px("jacket", "front", 1 + j % 6, j, T, 0)
    limbs(s, robe, robe, foot=(20, 20, 24), hand=skin)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 10, robe, 8)
    for p in ("rpants", "lpants"): s.ring(p, 0, 12, robe, 8)
    s.save("family_hollow_singer")


def deepwarden():
    s = Skin(116, False)
    stone, dark, glow = (70, 72, 78), (40, 42, 48), (80, 240, 220)
    s.fill("head", stone, 10)
    s.rows("head", "front", 3, 5, dark, 4)
    s.px("head", "front", 2, 4, glow, 4); s.px("head", "front", 5, 4, glow, 4)
    s.clear("hat")
    s.fill("body", dark, 8); s.fill("jacket", stone, 12, grain="h")
    for i, j in ((3, 4), (4, 4), (3, 5), (4, 5)): s.px("jacket", "front", i, j, glow, 4)
    for i, j in ((2, 4), (5, 4), (3, 3), (4, 6)): s.px("jacket", "front", i, j, shade(glow, 0.6), 4)
    limbs(s, stone, dark, foot=(30, 30, 34), hand=dark)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 5, stone, 12)
    s.save("family_deepwarden")


def twin(name, tabard, seed, open_helm):
    s = Skin(seed, False)
    iron, dark, skin = (88, 90, 96), (52, 54, 60), (186, 150, 128)
    if open_helm:
        s.face(skin, (70, 56, 46), (90, 120, 160), mouth=(120, 80, 70), fringe=2, sides=8)
        for j in (2, 3, 4): s.px("head", "front", 6, j, (150, 90, 80))   # an old scar
        s.fill("hat", iron, 8)
        for i in range(1, 7):
            for j in range(2, 8): s.px("hat", "front", i, j, T, 0)
    else:
        s.fill("head", iron, 8)
        for i in range(1, 7): s.px("head", "front", i, 4, (14, 14, 16))   # the cross slit
        for j in range(2, 7): s.px("head", "front", 3, j, (14, 14, 16)); s.px("head", "front", 4, j, (14, 14, 16))
        s.clear("hat")
    s.fill("body", iron, 10, grain="h")
    s.fill("jacket", tabard, 8, grain="v", faces_only=("front", "back"))
    for f in ("front", "back"):
        for j in range(12):
            for i in (0, 7): s.px("jacket", f, i, j, T, 0)
    limbs(s, iron, dark, foot=(30, 30, 34), hand=dark, cuff=dark)
    for sl in ("rsleeve", "lsleeve"): s.ring(sl, 0, 3, dark, 8)
    s.save("twin_" + name)


def twin_haldric(): twin("haldric", (150, 30, 34), 117, False)
def twin_oswin(): twin("oswin", (36, 60, 140), 118, True)


# ---- ASHFALL, Arc 1 ("Embers")
EMBER = (255, 150, 50)

def cut(s, part, j0, j1):
    """Gaps in an outer layer, rows j0..j1 all round (rows() can't: it paints opaque)."""
    for f in ("front", "back", "left", "right"):
        for j in range(j0, j1):
            for i in range(8): s.px(part, f, i, j, T, 0)

def corvin_hale():
    """Corvin Hale: a one-armed exiled knight - grey and scarred, a worn navy gambeson, an empty left sleeve under a black half-cloak."""
    s = Skin(201, False)
    skin, hair, navy, leather, cloak = (192, 156, 130), (148, 146, 142), (40, 48, 72), (92, 64, 42), (30, 30, 38)
    s.face(skin, hair, (96, 120, 156), mouth=(130, 90, 80), fringe=1, sides=5, beard=shade(hair, 0.92), scar=True)
    s.clear("hat")
    s.fill("body", navy, 10, grain="h")
    s.clear("jacket")
    for j in range(12):   # a baldric across the chest, a belt
        s.px("jacket", "front", 7 - j * 7 // 11, j, leather, 6); s.px("jacket", "back", j * 7 // 11, j, leather, 6)
    s.ring("jacket", 8, 9, leather, 6)
    s.px("jacket", "front", 3, 8, (170, 150, 90)); s.px("jacket", "front", 4, 8, (170, 150, 90))   # the buckle
    s.fill("rarm", navy, 8); s.clear("rsleeve"); s.ring("rarm", 9, 12, leather, 6); s.ring("rsleeve", 7, 9, leather, 6)
    s.clear("larm"); s.clear("lsleeve")   # the arm he lost
    for l, p in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, (58, 58, 64), 8); s.clear(p); s.ring(l, 8, 12, shade(leather, 0.8), 6)
    s.save("story_corvin")


def father_sallow():
    """Father Sallow: a gaunt priest in grey-white vestments gone yellow at the hem, a red-brown stole, ash-grey skin, pale eyes."""
    s = Skin(202, False)
    skin, vest, stain, stole = (196, 190, 182), (206, 202, 188), (164, 150, 110), (100, 34, 30)
    s.face(skin, (60, 58, 56), (214, 214, 200), brow=(90, 86, 80), mouth=(110, 80, 80), fringe=1, sides=3)
    for i in (2, 5): s.px("head", "front", i, 5, shade(skin, 0.8))   # hollow cheeks
    s.fill("hat", vest, 8); 
    for i in range(8):
        for j in range(8): 
            if j >= 2: s.px("hat", "front", i, j, T, 0)   # a cowl back from the face
    s.fill("body", vest, 8, grain="v")
    s.fill("jacket", vest, 8, grain="v")
    for f in ("front", "back"):
        for j in range(12):
            for i in (3, 4): s.px("jacket", f, i, j, stole, 6)
        s.rows("jacket", f, 9, 12, stain, 10)
    for j in (2, 4, 6): s.px("jacket", "front", 3, j, (200, 180, 120)); s.px("jacket", "front", 4, j, (200, 180, 120))
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, skin, 6); s.fill(sl, vest, 8)
        cut(s, sl, 10, 12)
        s.ring(sl, 8, 10, stain, 8)
    for l, p in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, vest, 8); s.fill(p, vest, 8, grain="v"); s.ring(p, 9, 12, stain, 10); s.ring(l, 11, 12, (40, 36, 34), 4)
    s.save("story_sallow")


def penitent():
    """Sallow's Penitents: the 'freed' - sackcloth hoods with no face, a stitched wound where the brand was cut out, bare grey arms."""
    s = Skin(203, False)
    sack, grey, stitch, wound = (150, 128, 96), (128, 122, 116), (40, 30, 26), (120, 40, 34)
    s.fill("head", sack, 12)
    for i in (2, 5): s.px("head", "front", i, 4, (20, 16, 14))   # two holes
    for j in (6,): 
        for i in range(2, 6): s.px("head", "front", i, j, shade(sack, 0.7))
    s.clear("hat"); s.ring("hat", 7, 8, (80, 66, 50), 6)   # the cord round the neck
    s.fill("body", grey, 8)
    for j in range(3, 9): s.px("body", "front", 5, j, wound, 6); s.px("body", "front", 6, j, shade(wound, 0.8), 6)
    for j in range(3, 9, 2): s.px("body", "front", 4, j, stitch); s.px("body", "front", 7, j, stitch)
    s.clear("jacket"); s.rows("jacket", "front", 9, 12, sack, 10); s.rows("jacket", "back", 0, 12, sack, 10)
    for f in ("left", "right"): s.rows("jacket", f, 9, 12, sack, 10)
    limbs(s, grey, sack, foot=(70, 60, 50), hand=shade(grey, 0.85))
    for sl in ("rarm", "larm"): s.px(sl, "front", 1, 3, wound); s.px(sl, "front", 2, 4, wound)
    s.save("story_penitent")


def ilsa_marr():
    """Ilsa Marr, the other survivor of the village: plain village wool, soot-dark hair, a burn up her neck, an ember-lit brand on her right arm."""
    s = Skin(204, True)
    skin, hair, wool, apron = (214, 176, 148), (44, 34, 30), (120, 86, 60), (180, 168, 140)
    s.face(skin, hair, (120, 96, 64), mouth=(150, 96, 90), fringe=3, sides=7)
    for j, i in ((6, 0), (7, 0), (7, 1), (5, 0)): s.px("head", "front", i, j, (170, 100, 84))   # the burn
    s.fill("hat", hair, 10, faces_only=("back", "left", "right")); s.clear("hat")
    s.rows("hat", "back", 0, 8, hair, 10)
    s.fill("body", wool, 10, grain="v")
    s.clear("jacket"); s.rows("jacket", "front", 4, 12, apron, 8, 1, 7)
    for i in range(8): s.px("jacket", "front", i, 8, shade(apron, 0.6))   # soot
    limbs(s, skin, (88, 66, 50), foot=(54, 40, 30))
    s.fill("rsleeve", wool, 8); s.fill("lsleeve", wool, 8)
    for sl in ("rsleeve", "lsleeve"): cut(s, sl, 5, 12)
    for j, i in ((6, 1), (7, 1), (7, 2), (8, 1), (9, 0), (9, 1)): s.px("rarm", "front", i, j, EMBER, 4)   # the brand
    s.save("story_ilsa")

STORY = (corvin_hale, father_sallow, penitent, ilsa_marr)   # (story_ilsa is then redrawn by ilsa_marr_girl, in STORY4)


# ---- ASHFALL, Arc II ("The Proving")
GOLD = (206, 164, 64)

def magistrate_vey():
    """Magistrate Vey: tall and pale, grey hair combed flat, amber eyes; black robes edged in gold, gold cuffs."""
    s = Skin(211, False)
    skin, hair, robe = (226, 214, 200), (96, 98, 104), (28, 26, 32)
    s.face(skin, hair, (214, 168, 60), brow=(70, 70, 76), mouth=(150, 110, 104), fringe=1, sides=3)
    for i in (2, 5): s.px("head", "front", i, 6, shade(skin, 0.88))   # the thin smile's lines
    s.clear("hat")
    s.fill("body", robe, 6, grain="v")
    s.fill("jacket", robe, 6, grain="v")
    for f in ("front", "back"):
        for j in range(12):
            for i in (2, 5): s.px("jacket", f, i, j, GOLD, 8)
        s.rows("jacket", f, 11, 12, GOLD, 8)
    for j in (3, 6, 9): s.px("jacket", "front", 3, j, GOLD); s.px("jacket", "front", 4, j, GOLD)
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, skin, 6); s.fill(sl, robe, 6)
        cut(s, sl, 11, 12)
        s.ring(sl, 9, 11, GOLD, 8)
    for l, p in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, robe, 6); s.fill(p, robe, 6, grain="v"); s.ring(p, 10, 12, GOLD, 8); s.ring(l, 11, 12, (20, 18, 22), 4)
    s.save("story_vey")


def warden():
    """Vey's Wardens: black-lacquered plate edged in gold, a smooth gold mask with one dark slit for the eyes."""
    s = Skin(212, False)
    plate, dark = (34, 32, 38), (18, 18, 22)
    s.fill("head", plate, 6)
    s.rows("head", "front", 0, 8, GOLD, 6)
    for i in range(1, 7): s.px("head", "front", i, 3, (12, 10, 10), 2)   # the slit
    for j in range(4, 7): s.px("head", "front", 3, j, shade(GOLD, 0.8)); s.px("head", "front", 4, j, shade(GOLD, 0.8))   # the nose ridge
    s.clear("hat")
    s.fill("body", plate, 8, grain="h")
    s.fill("jacket", plate, 8, grain="h")
    for f in ("front", "back"):
        s.rows("jacket", f, 0, 1, GOLD, 6); s.rows("jacket", f, 7, 8, GOLD, 6)
        for j in range(12): s.px("jacket", f, 0, j, GOLD, 6); s.px("jacket", f, 7, j, GOLD, 6)
    limbs(s, plate, plate, foot=dark, hand=dark, cuff=GOLD)
    for a in ("rarm", "larm"): s.ring(a, 4, 5, GOLD, 6)
    for l in ("rleg", "lleg"): s.ring(l, 4, 5, GOLD, 6)
    s.save("story_warden")


def tamsin_reed():
    """Tamsin Reed: a young hedge-mage - copper hair in a braid, freckles, a patched green tunic, sleeves rolled up, a satchel strap."""
    s = Skin(213, True)
    skin, hair, tunic, patch, strap = (228, 192, 162), (178, 86, 40), (72, 98, 60), (120, 88, 56), (88, 60, 38)
    s.face(skin, hair, (90, 150, 80), mouth=(170, 104, 96), fringe=2, sides=6)
    for i, j in ((1, 5), (2, 5), (5, 5), (6, 5)): s.px("head", "front", i, j, shade(skin, 0.8), 2)   # freckles
    s.clear("hat")
    for j in range(2, 8): s.px("hat", "left", 6, j, hair, 10); s.px("hat", "left", 5, j, shade(hair, 0.85), 10)   # the braid over one shoulder
    s.fill("body", tunic, 10, grain="v")
    for i, j in ((1, 7), (2, 7), (1, 8), (2, 8), (5, 3), (6, 3)): s.px("body", "front", i, j, patch, 8)
    s.clear("jacket")
    for j in range(12): s.px("jacket", "front", j * 7 // 11, j, strap, 6); s.px("jacket", "back", 7 - j * 7 // 11, j, strap, 6)
    s.ring("jacket", 9, 10, strap, 6)
    limbs(s, skin, (96, 72, 50), foot=(60, 44, 32))
    for sl in ("rsleeve", "lsleeve"): s.fill(sl, tunic, 8); cut(s, sl, 5, 12)
    s.save("story_tamsin")

STORY2 = (magistrate_vey, warden, tamsin_reed)


# ---- ASHFALL, Arc III ("The Hollow War")
TEAL = (80, 240, 220)

def mother_below():
    """The Mother Below: stone-grey hide split by branching teal veins, chitin ridges, three burning eyes over a
    mouth of stone teeth, plates of dark shell on her chest and arms, the light leaking from every seam."""
    s = Skin(221, False)
    hide, dark, plate, vein = (92, 96, 102), (40, 44, 50), (56, 58, 66), (60, 210, 196)
    s.fill("head", hide, 14)
    s.rows("head", "back", 0, 8, dark, 10); s.rows("head", "top", 0, 8, dark, 10)
    for f in ("left", "right"):
        for j in (1, 3, 5): s.rows("head", f, j, j + 1, dark, 8)   # chitin ridges along the sides
        s.px("head", f, 3, 4, vein, 4); s.px("head", f, 4, 5, vein, 4)
    for i in range(8): s.px("head", "front", i, 0, dark); s.px("head", "front", i, 1, shade(dark, 1.3))   # the brow plate
    for i in (1, 2, 5, 6): s.px("head", "front", i, 2, (14, 16, 18)); s.px("head", "front", i, 3, (180, 255, 245) if i in (2, 5) else TEAL, 2)
    s.px("head", "front", 3, 1, TEAL, 2); s.px("head", "front", 4, 1, TEAL, 2)   # the third eye, split in the brow
    for i in range(1, 7): s.px("head", "front", i, 5, (20, 24, 26))
    for i in (1, 3, 5): s.px("head", "front", i, 5, (214, 210, 196)); s.px("head", "front", i + 1, 6, (214, 210, 196))   # stone teeth
    for i in range(2, 6): s.px("head", "front", i, 6, (24, 60, 58) if i % 2 else (20, 24, 26))
    s.px("head", "front", 0, 6, vein, 4); s.px("head", "front", 7, 4, vein, 4)
    s.clear("hat")
    for f in ("left", "right", "back"): s.rows("hat", f, 0, 2, dark, 8)
    s.fill("body", hide, 14)
    def veins(part, face, start, n, rnd_seed):
        import random
        r = random.Random(rnd_seed)
        for _ in range(n):
            i, j = start
            for _ in range(10):
                s.px(part, face, i, j, vein, 6)
                i += r.choice((-1, 0, 1)); j += r.choice((1, 1, 0, -1))
                if not (0 <= i < 8 and 0 <= j < 12): break
    veins("body", "front", (4, 4), 3, 1); veins("body", "back", (3, 2), 3, 2)
    s.fill("jacket", plate, 8, grain="h")
    for f in ("front", "back"):
        for j in range(12):
            for i in range(8):
                if f == "front" and 2 <= i <= 5 and 2 <= j <= 9: s.px("jacket", f, i, j, T, 0)   # open over the heart
            if j % 3 == 2: s.rows("jacket", f, j, j + 1, dark, 6, 0, 2); s.rows("jacket", f, j, j + 1, dark, 6, 6, 8)
    for i in (1, 6): s.px("jacket", "front", i, 10, vein, 4); s.px("jacket", "front", i, 11, vein, 4)
    limbs(s, hide, dark, foot=(26, 28, 32), hand=dark)
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(sl, plate, 8, grain="h"); cut(s, sl, 6, 12)
        for j in (2, 5): s.ring(sl, j, j + 1, dark, 6)
        veins(a, "front", (1, 5), 2, 3 if a == "rarm" else 4)
        s.ring(a, 11, 12, vein, 4)   # light at the wrists
    for l in ("rleg", "lleg"): veins(l, "front", (2, 0), 2, 5 if l == "rleg" else 6)
    s.save("story_mother")


def reeve_maren():
    """Reeve Maren of Ashwick: short dark hair gone grey at the temples, a hard face, a leather jerkin, a red sash, an iron gorget."""
    s = Skin(222, True)
    skin, hair, jerkin, sash = (206, 166, 138), (52, 44, 40), (104, 74, 50), (150, 36, 34)
    s.face(skin, hair, (100, 90, 70), mouth=(140, 92, 84), fringe=1, sides=5)
    for j in (1, 2): s.px("head", "left", 7, j, (150, 150, 150)); s.px("head", "right", 0, j, (150, 150, 150))
    s.clear("hat")
    s.fill("body", jerkin, 10, grain="h")
    s.clear("jacket")
    s.rows("jacket", "front", 0, 2, (110, 112, 118), 6); s.rows("jacket", "back", 0, 2, (110, 112, 118), 6)   # the gorget
    for j in range(12): s.px("jacket", "front", j * 7 // 11, j, sash, 6); s.px("jacket", "back", 7 - j * 7 // 11, j, sash, 6)
    limbs(s, shade(jerkin, 0.9), (70, 60, 52), foot=(44, 34, 28), hand=skin)
    s.save("story_maren")


def old_sedge():
    """Old Sedge, elder of the Mirefolk: bog-green skin, a white moss beard to the belt, a hood of reeds, a bead string."""
    s = Skin(223, False)
    skin, moss, reed = (88, 108, 70), (214, 220, 200), (110, 104, 64)
    s.face(skin, reed, (230, 210, 110), mouth=(50, 60, 40), fringe=3, sides=7, beard=moss)
    s.fill("hat", reed, 10)
    for i in range(8):
        for j in range(3, 8): s.px("hat", "front", i, j, T, 0)
    s.fill("body", (70, 62, 44), 10, grain="v")
    s.clear("jacket")
    for j in range(0, 9): 
        for i in range(2, 6): s.px("jacket", "front", i, j, moss, 10)   # the beard, all the way down
    for j in range(3, 11, 2): s.px("jacket", "front", 1, j, (226, 218, 192)); s.px("jacket", "front", 6, j, (226, 218, 192))
    limbs(s, skin, (70, 62, 44), foot=(48, 52, 34), hand=shade(skin, 0.9))
    for sl in ("rsleeve", "lsleeve"): s.fill(sl, reed, 10); cut(s, sl, 8, 12)
    s.save("story_sedge")


def militia():
    """Ashwick's militia: a padded brown gambeson, an iron kettle hat, a red armband, plain wool."""
    s = Skin(224, False)
    skin, gam, iron = (212, 172, 142), (128, 98, 68), (112, 114, 120)
    s.face(skin, (90, 64, 44), (80, 100, 70), mouth=(150, 100, 90), fringe=2, sides=4)
    s.fill("hat", iron, 6)
    for i in range(8):
        for j in range(2, 8): s.px("hat", "front", i, j, T, 0)
    for f in ("left", "right", "back"):
        for i in range(8):
            for j in range(3, 8): s.px("hat", f, i, j, T, 0)
    s.fill("body", gam, 8, grain="h")
    for j in range(0, 12, 3):
        for i in range(8): s.px("body", "front", i, j, shade(gam, 0.8), 4)
    s.clear("jacket")
    limbs(s, gam, (86, 80, 70), foot=(50, 40, 30), hand=skin)
    s.ring("lsleeve", 2, 4, (150, 36, 34), 6)
    s.save("story_militia")

STORY3 = (mother_below, reeve_maren, old_sedge, militia)


# ---- ASHFALL, Arc IV ("The Fallen Star"): the Veiled Choir, who buy and hunt the star-marked
CHOIR_WHITE, CHOIR_GREY, CHOIR_GOLD, CHOIR_VEIL = (218, 214, 204), (150, 146, 140), (196, 160, 78), (34, 32, 38)

def choir_robe(s, robe, trim, hem):
    s.fill("body", robe, 6, grain="v"); s.fill("jacket", robe, 8, grain="v")
    for f in ("front", "back"):
        for j in range(12): s.px("jacket", f, 3, j, trim, 4); s.px("jacket", f, 4, j, trim, 4)
        s.rows("jacket", f, 10, 12, hem, 6)
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, (176, 172, 168), 4); s.fill(sl, robe, 8); s.ring(sl, 9, 10, trim, 4); cut(s, sl, 10, 12)
    for l, pp in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, robe, 6); s.fill(pp, robe, 8, grain="v"); s.ring(pp, 10, 12, hem, 6); s.ring(l, 11, 12, (40, 38, 42), 4)

def veil(s, cloth, band=None, slit=None):
    """A veil hung over the whole face from a hood; a band across the brow; an optional slit of dim light."""
    s.fill("head", (176, 172, 168), 4)
    s.fill("hat", cloth, 6)
    if band:
        for f in ("front", "left", "right", "back"): s.rows("hat", f, 1, 2, band, 4)
    if slit:
        for i in range(2, 6): s.px("hat", "front", i, 4, slit, 4)

def choir_veiler():
    """Veiler (grunt): a plain grey-white robe, a gauze veil over the face, pale drained hands that drink the light they touch."""
    s = Skin(401, True)
    veil(s, (196, 192, 186), band=CHOIR_GREY)
    for i in range(1, 7): s.px("hat", "front", i, 6, shade((196, 192, 186), 0.8), 4)   # the gauze's fold
    choir_robe(s, (190, 186, 178), CHOIR_GREY, (120, 116, 110))
    s.save("family_choir_veiler")

def choir_cantor():
    """Cantor (caster): long white robes, a black veil, a thin gold band - and a slit of drained, grey light where the eyes are."""
    s = Skin(402, True)
    veil(s, CHOIR_VEIL, band=CHOIR_GOLD, slit=(150, 156, 170))
    choir_robe(s, CHOIR_WHITE, CHOIR_GOLD, (170, 164, 150))
    for j in (2, 5, 8): s.px("jacket", "front", 3, j, (240, 230, 200), 4); s.px("jacket", "front", 4, j, (240, 230, 200), 4)   # little sealed lights
    s.save("family_choir_cantor")

def choir_precentor():
    """Precentor (leader): gold-and-white vestments, a black veil under a crown of ash (grey thorns), one dark slit."""
    s = Skin(403, False)
    veil(s, CHOIR_VEIL, slit=(70, 70, 80))
    for f in ("front", "left", "right", "back"):
        s.rows("hat", f, 0, 2, (110, 106, 102), 10)   # the crown of ash
        for i in range(0, 8, 2): s.px("hat", f, i, 0, T, 0)
    choir_robe(s, CHOIR_WHITE, CHOIR_GOLD, CHOIR_GOLD)
    for f in ("front", "back"):
        for j in range(12):
            for i in (0, 7): s.px("jacket", f, i, j, CHOIR_GOLD, 6)   # the gold-edged vestment
    s.save("family_choir_precentor")

STORY4 = (choir_veiler, choir_cantor, choir_precentor)


def ilsa_girl(s, skin, eye_iris, glow_eyes=False):
    """Ilsa's own look (both skins): auburn hair swept to one side with a long braid over her right shoulder tied in a
    gold ribbon and a little star pin; big eyes with lashes, rosy cheeks and lips; a cream blouse with puffed sleeves,
    a deep-teal laced bodice and a long flared teal skirt with a cream lace hem; a star-shard pendant; a cord bracelet."""
    HAIR, HAIRL, HAIRD = (132, 54, 38), (176, 82, 52), (88, 34, 26)
    TEAL, TEALD, CREAM, LACE, GOLD2 = (36, 96, 104), (22, 64, 72), (232, 222, 200), (246, 240, 226), (232, 186, 80)
    # the face
    s.fill("head", skin, 4)
    s.fill("head", HAIR, 6, faces_only=("top", "back", "left", "right"))
    for f in ("left", "right"):
        for j in range(8):
            for i in range(8):
                if j >= 6 and i <= 2: s.px("head", f, i, j, skin, 3)            # her jaw under the hair
    for i in (1, 2, 5, 6): s.px("head", "front", i, 3, (40, 24, 22), 1)          # lashes
    s.px("head", "front", 0, 3, (40, 24, 22), 1); s.px("head", "front", 7, 3, (40, 24, 22), 1)   # a flick at each corner
    for (i, c) in ((1, (246, 244, 240)), (2, eye_iris), (5, eye_iris), (6, (246, 244, 240))): s.px("head", "front", i, 4, c, 2)
    for i in (2, 5): s.px("head", "front", i, 5, shade(eye_iris, 0.65) if not glow_eyes else eye_iris, 2)   # tall irises
    s.px("head", "front", 2, 4, shade(eye_iris, 1.35) if not glow_eyes else (255, 252, 236), 1)         # a catch-light
    s.px("head", "front", 5, 4, shade(eye_iris, 1.35) if not glow_eyes else (255, 252, 236), 1)
    for i in (1, 6): s.px("head", "front", i, 5, (236, 166, 150), 2)              # rosy cheeks
    s.px("head", "front", 3, 6, (200, 98, 104), 1); s.px("head", "front", 4, 6, (214, 112, 116), 1)   # lips
    s.px("head", "front", 4, 5, shade(skin, 0.9), 1)                              # the nose, barely
    # the hair: swept to her left, long at the back, a star pin
    s.clear("hat")
    s.fill("hat", HAIR, 6, faces_only=("top",))
    for i in range(8):
        for j in range(8):
            if j <= 1 or (j == 2 and i <= 4) or (j == 3 and i <= 1): s.px("hat", "front", i, j, HAIRL if (i + j) % 3 == 0 else HAIR, 5)   # side-swept bangs
    for j in range(2, 8): s.px("hat", "front", 7, j, HAIR, 5)                    # a lock down her left cheek
    for f in ("left", "right", "back"):
        for i in range(8):
            for j in range(8):
                if f == "back" or j <= 5 or i >= 3: s.px("hat", f, i, j, HAIRL if (i * 2 + j) % 5 == 0 else HAIR, 5)
    s.px("hat", "left", 5, 2, GOLD2, 1); s.px("hat", "left", 4, 3, GOLD2, 1); s.px("hat", "left", 6, 3, GOLD2, 1); s.px("hat", "left", 5, 4, GOLD2, 1)   # the star pin
    s.px("hat", "left", 5, 3, (255, 240, 200), 1)
    # the body: blouse, bodice, pendant, the braid over her right shoulder, hair down her back
    s.fill("body", CREAM, 4)
    for f in ("front", "back", "left", "right"):
        s.rows("body", f, 4, 12, TEAL, 4)
        s.rows("body", f, 9, 10, TEALD, 3)
    for j in range(5, 9, 1): s.px("body", "front", 3 + (j % 2), j, GOLD2, 2)     # the lacing
    for i in range(2, 6): s.px("body", "front", i, 4, TEALD, 2)                  # the bodice's top edge
    s.px("body", "front", 3, 1, (120, 90, 60), 1); s.px("body", "front", 4, 1, (120, 90, 60), 1)   # the cord
    s.px("body", "front", 4, 2, (255, 244, 214), 1); s.px("body", "front", 4, 3, (255, 226, 150), 1)   # the star-shard pendant
    s.clear("jacket")
    for j in range(0, 9):                                                         # the braid, over her right shoulder
        c = HAIRL if j % 2 == 0 else HAIRD
        s.px("jacket", "front", 1, j, c, 4); s.px("jacket", "front", 2, j, HAIR, 4) if j < 7 else None
    s.px("jacket", "front", 1, 9, GOLD2, 1); s.px("jacket", "front", 2, 9, GOLD2, 1)   # the ribbon
    s.px("jacket", "front", 1, 10, HAIRL, 3)
    for i in range(1, 7):
        for j in range(0, 7): s.px("jacket", "back", i, j, HAIR if (i + j) % 4 else HAIRL, 5)   # her hair down her back
    for i in (2, 3, 4, 5): s.px("jacket", "back", i, 7, HAIR, 5)
    for f in ("right",): s.rows("jacket", f, 0, 4, HAIR, 5, 0, 2)
    # the arms: puffed cream sleeves, slender bare forearms, a cord bracelet on the left
    for a, sl in (("rarm", "rsleeve"), ("larm", "lsleeve")):
        s.fill(a, skin, 4)
        s.fill(sl, CREAM, 4)
        for f in ("front", "back", "left", "right"): s.rows(sl, f, 0, 1, LACE, 2); s.rows(sl, f, 3, 4, shade(CREAM, 0.85), 2)
        cut(s, sl, 4, 12)
    for f in ("front", "back", "left", "right"): s.rows("larm", f, 9, 10, (150, 96, 60), 2)
    # the skirt: long, teal, darker folds, a cream lace hem; little boots under it
    for l, pp in (("rleg", "rpants"), ("lleg", "lpants")):
        s.fill(l, TEAL, 4)
        for f in ("front", "back", "left", "right"):
            for j in range(10):
                if (j + (0 if f in ("front", "back") else 1)) % 3 == 0: s.px(l, f, 1, j, TEALD, 2); s.px(l, f, 3, j, shade(TEAL, 1.15), 2)
            s.rows(l, f, 11, 12, (70, 46, 34), 2)
        s.fill(pp, TEAL, 4)
        for f in ("front", "back", "left", "right"): s.rows(pp, f, 9, 10, LACE, 2); s.rows(pp, f, 10, 11, shade(LACE, 0.85), 2)
        cut(s, pp, 11, 12)


def ilsa_light():
    """Ilsa, half made of light (Arc IV ch4): from the brand on her right arm the light has spread - the arm is all
    white-gold light now, cracks of it run up her shoulder and neck to her right cheek, the tips of her braid glow, her
    eyes are gold light. Star-points glint under the lit skin."""
    s = Skin(205, True)
    skin = (236, 204, 182)
    LIGHT, CORE, STARP = (255, 236, 186), (255, 251, 236), (255, 210, 110)
    ilsa_girl(s, skin, (255, 214, 120), glow_eyes=True)
    for (i, j) in ((0, 5), (0, 6), (1, 6), (0, 7), (1, 7), (2, 7)): s.px("head", "front", i, j, LIGHT, 3)   # light up her right cheek and jaw
    s.px("head", "front", 0, 6, STARP, 1)
    for j in range(3, 8):
        for i in range(0, 4):
            if i + (7 - j) < 4: s.px("head", "right", 7 - i, j, LIGHT if (i + j) % 2 else CORE, 3)
    for j in (6, 7, 8): s.px("jacket", "front", 1, j, (255, 226, 160), 2)        # her braid's tip, glowing
    s.px("jacket", "front", 1, 10, CORE, 1)
    for (i, j) in ((0, 0), (1, 0), (0, 1), (0, 2), (1, 3), (0, 4)): s.px("body", "front", i, j, LIGHT, 3)   # cracks of light over her shoulder
    s.fill("rarm", LIGHT, 5)                                                      # her right arm: all light
    for f in ("front", "back", "left", "right"):
        for j in range(1, 12, 3): s.px("rarm", f, 1, j, CORE, 2); s.px("rarm", f, 0, j + 1, STARP, 2)
    s.clear("rsleeve")                                                            # its sleeve burnt away
    for f in ("front", "back", "left", "right"): s.rows("rsleeve", f, 0, 1, (60, 44, 36), 2)   # a scorched edge where it was
    s.save("story_ilsa_light")


def ilsa_marr_girl():
    """Ilsa's everyday skin in her own look (the brand on her right arm, the old burn up her neck)."""
    s = Skin(204, True)
    skin = (230, 194, 168)
    ilsa_girl(s, skin, (96, 138, 92))
    for (i, j) in ((0, 6), (0, 7), (1, 7)): s.px("head", "front", i, j, (204, 130, 112), 2)   # the old burn
    for j, i in ((5, 1), (6, 1), (6, 2), (7, 1), (8, 0), (8, 1)): s.px("rarm", "front", i, j, EMBER, 3)   # the brand
    s.save("story_ilsa")


STORY4 = STORY4 + (ilsa_light, ilsa_marr_girl)


ALL = (rime_brute, frost_chanter, hoarfrost_jarl, hollow_crawler, hollow_singer, deepwarden, twin_haldric, twin_oswin,
       bog_crawler, mire_hexer, fen_matron, scree_brute, stonecaller, peak_warden, dune_stalker, sandwraith, sun_herald, gloamstalker)

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    for f in ALL + STORY + STORY2 + STORY3 + STORY4: f()
    print("family skins written to", OUT)
