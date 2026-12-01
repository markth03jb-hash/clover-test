"""The Treasure Grimoire's six vault relics (server/VaultRelics): 16x16 item textures and their item models.
Original designs, gold and black with a crimson glint, each shaped like what it changes:
  relic_twin_head       Twin-Point Head      - a spearhead split into two points
  relic_drag_hook       Drag Hook            - a heavy gold hook on a short chain
  relic_mirror_plate    Mirror Plate         - a small round shield with a bright mirrored face
  relic_hunting_needle  Hunting Needle       - a compass needle in a gold ring, its point red
  relic_storm_diadem    Storm Diadem         - a thin gold circlet with three falling blades
  relic_key_splinter    Key Splinter         - a broken shard of a drum-key, red lines cut in it
python3 tools/vault_relics.py"""
import json, os
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src/main/resources/assets/iron_spell_grimoire')
GOLD, GOLD_D, GOLD_L, DARK, RED, WHITE, STEEL = (236, 184, 52), (150, 100, 20), (255, 236, 150), (36, 28, 30), (210, 40, 46), (255, 255, 255), (180, 190, 205)


def draw(name, fn):
    g = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(g)
    fn(d)
    g.save(os.path.join(A, 'textures/item', name + '.png'))
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'iron_spell_grimoire:item/' + name}}, open(os.path.join(A, 'models/item', name + '.json'), 'w'), indent=1)


def twin(d):
    d.polygon([(3, 1), (6, 6), (5, 8)], fill=GOLD); d.polygon([(10, 1), (8, 8), (7, 6)], fill=GOLD)
    d.line([(3, 1), (5, 7)], fill=GOLD_L); d.line([(10, 1), (8, 7)], fill=GOLD_L)
    d.polygon([(5, 7), (9, 7), (8, 10), (6, 10)], fill=GOLD_D)
    d.rectangle([6, 10, 7, 14], fill=DARK); d.point((6, 11), fill=RED); d.line([(5, 10), (9, 10)], fill=GOLD)


def hook(d):
    for i, y in enumerate((1, 3, 5)): d.ellipse([6, y, 8, y + 2], outline=STEEL if i % 2 else GOLD_D)
    d.arc([3, 6, 12, 15], 330, 210, fill=GOLD, width=2)
    d.line([(4, 9), (3, 7)], fill=GOLD_L); d.point((3, 6), fill=RED); d.point((11, 11), fill=GOLD_L)


def mirror(d):
    d.ellipse([1, 1, 14, 14], fill=GOLD_D); d.ellipse([2, 2, 13, 13], fill=GOLD)
    d.ellipse([4, 4, 11, 11], fill=(200, 220, 240)); d.line([(5, 9), (9, 5)], fill=WHITE); d.point((6, 6), fill=WHITE)
    d.point((7, 1), fill=RED); d.point((7, 14), fill=RED)


def needle(d):
    d.ellipse([1, 1, 14, 14], outline=GOLD); d.ellipse([2, 2, 13, 13], outline=GOLD_D); d.ellipse([3, 3, 12, 12], fill=DARK)
    d.polygon([(11, 3), (8, 8), (7, 7)], fill=RED); d.polygon([(4, 12), (7, 7), (8, 8)], fill=STEEL); d.point((7, 7), fill=GOLD_L)


def diadem(d):
    d.arc([1, 2, 14, 9], 180, 360, fill=GOLD, width=1); d.arc([1, 3, 14, 10], 180, 360, fill=GOLD_D, width=1)
    d.point((7, 2), fill=RED)
    for x in (3, 7, 11):
        d.line([(x, 9), (x, 14)], fill=STEEL); d.point((x, 14), fill=WHITE); d.point((x, 9), fill=GOLD_L)


def splinter(d):
    d.polygon([(2, 12), (5, 3), (9, 1), (13, 4), (11, 9), (6, 14)], fill=DARK)
    d.line([(5, 3), (9, 1)], fill=GOLD); d.line([(9, 1), (13, 4)], fill=GOLD); d.line([(2, 12), (6, 14)], fill=GOLD_D)
    d.line([(5, 10), (10, 4)], fill=RED); d.line([(4, 7), (7, 4)], fill=RED); d.point((8, 9), fill=GOLD_L)


for n, f in [('relic_twin_head', twin), ('relic_drag_hook', hook), ('relic_mirror_plate', mirror), ('relic_hunting_needle', needle),
             ('relic_storm_diadem', diadem), ('relic_key_splinter', splinter)]:
    draw(n, f)
print('vault relics written')
