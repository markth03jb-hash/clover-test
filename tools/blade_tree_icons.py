"""Icons for the Slash rework (its eight pages, redrawn) and the Treasure / Slash G wheels (original designs).
  Slash pages (green edge, white core):
    phantom_slash      Hairline          - one hair-thin diagonal across the whole icon, split in two
    crescent_cut       Mantis Crescent   - a wide crescent with two ghost arcs behind it
    shadow_step_slash  Behind You        - a figure's streak, an X behind where it ends
    thousand_cuts      Mincing Sphere    - a ball crossed by many short cuts
    cross_reaper       Reaper's Cross    - a giant X, its arms tearing outward
    bleeding_edge      Hidden Wounds     - three small scars, red, glowing
    ripper_frenzy      Cutting Carnival  - a grin of green cuts round a blur
    bloody_massacre    Grim Harvest      - lines darting between dots, a burst in the middle
  Wheels: tr_step tr_grapple tr_ward tr_lift (gold), sl_sheathe sl_blur sl_mark sl_side (green)
python3 tools/blade_tree_icons.py [--force]   (the Slash pages overwrite the old ones on purpose)"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from icons import make

SL = ((18, 64, 32), (3, 12, 6), (100, 255, 140), (230, 255, 235))     # Slash: green edge on black-green
BL = ((70, 10, 14), (12, 2, 4), (255, 60, 70), (255, 220, 220))        # Hidden Wounds: red scars
TR = ((96, 70, 12), (16, 10, 2), (255, 210, 70), (255, 248, 220))      # Treasure: gold on a vault's dark


def icons():
    path = os.path.join(HERE, '..', 'src/main/resources/assets/iron_spell_grimoire/textures/gui/spell_icons')
    fresh = ['tr_step', 'tr_grapple', 'tr_ward', 'tr_lift', 'sl_sheathe', 'sl_blur', 'sl_mark', 'sl_side']
    for n in fresh:
        if os.path.exists(os.path.join(path, n + '.png')) and '--force' not in sys.argv:
            raise SystemExit('refusing to overwrite ' + n + '.png (pass --force)')
    # the Slash pages
    make('phantom_slash', *SL, [('m', 'l', 1, 13, 14, 1), ('a', 'l', 1, 14, 14, 2), ('w', 'l', 2, 12, 13, 1), ('m', 'p', 4, 13), ('m', 'p', 11, 3)])
    make('crescent_cut', *SL, [('m', 'a', 1, 1, 14, 14, 200, 340), ('m', 'a', 2, 2, 13, 13, 200, 340), ('w', 'a', 2, 3, 13, 13, 215, 325),
                               ('a', 'a', 1, 5, 14, 17, 210, 330), ('a', 'a', 2, 9, 13, 20, 220, 320)])
    make('shadow_step_slash', *SL, [('a', 'l', 1, 11, 7, 11), ('a', 'l', 2, 9, 6, 9), ('m', 'l', 9, 4, 14, 11), ('m', 'l', 9, 11, 14, 4), ('w', 'p', 11, 7), ('w', 'p', 12, 8)])
    make('thousand_cuts', *SL, [('a', 'e', 2, 2, 13, 13), ('m', 'l', 4, 5, 9, 3), ('m', 'l', 5, 11, 11, 8), ('m', 'l', 3, 8, 8, 9), ('m', 'l', 8, 6, 12, 5),
                                ('m', 'l', 7, 12, 10, 10), ('w', 'l', 6, 7, 10, 7), ('w', 'p', 7, 4), ('w', 'p', 10, 11)])
    make('cross_reaper', *SL, [('m', 'l', 2, 2, 13, 13), ('m', 'l', 2, 13, 13, 2), ('w', 'l', 4, 4, 11, 11), ('w', 'l', 4, 11, 11, 4),
                               ('a', 'l', 0, 0, 2, 2), ('a', 'l', 13, 13, 15, 15), ('a', 'l', 0, 15, 2, 13), ('a', 'l', 13, 2, 15, 0)])
    make('bleeding_edge', *BL, [('m', 'l', 2, 4, 6, 3), ('a', 'l', 2, 5, 6, 4), ('m', 'l', 8, 7, 13, 6), ('a', 'l', 8, 8, 13, 7), ('m', 'l', 4, 11, 9, 10),
                                ('a', 'l', 4, 12, 9, 11), ('w', 'p', 4, 4), ('w', 'p', 10, 7), ('w', 'p', 6, 11)])
    make('ripper_frenzy', *SL, [('a', 'E', 6, 6, 9, 9), ('m', 'a', 2, 3, 13, 14, 20, 160), ('w', 'a', 3, 4, 12, 13, 30, 150), ('m', 'l', 1, 4, 4, 2), ('m', 'l', 11, 2, 14, 4),
                                ('m', 'l', 1, 9, 3, 7), ('m', 'l', 12, 7, 14, 9)])
    make('bloody_massacre', *SL, [('a', 'p', 2, 3), ('a', 'p', 13, 4), ('a', 'p', 3, 12), ('a', 'p', 12, 12), ('a', 'p', 7, 1), ('m', 'l', 2, 3, 13, 4), ('m', 'l', 13, 4, 3, 12),
                                  ('m', 'l', 3, 12, 12, 12), ('m', 'l', 12, 12, 7, 1), ('w', 'E', 6, 6, 9, 9)])
    # the Treasure wheel
    make('tr_step', *TR, [('m', 'e', 1, 3, 6, 12), ('m', 'e', 9, 3, 14, 12), ('a', 'e', 2, 5, 5, 10), ('a', 'e', 10, 5, 13, 10), ('w', 'l', 5, 8, 10, 8), ('w', 'l', 9, 7, 10, 8), ('w', 'l', 9, 9, 10, 8)])
    make('tr_grapple', *TR, [('m', 'e', 1, 10, 5, 14), ('a', 'l', 4, 11, 6, 9), ('a', 'l', 6, 9, 8, 7), ('a', 'l', 8, 7, 10, 5), ('a', 'l', 10, 5, 12, 3), ('w', 'l', 11, 2, 14, 2), ('w', 'l', 14, 2, 14, 5)])
    make('tr_ward', *TR, [('m', 'e', 1, 1, 14, 14), ('a', 'e', 3, 3, 12, 12), ('w', 'e', 5, 5, 10, 10), ('d', 'E', 6, 6, 9, 9), ('a', 'l', 0, 7, 3, 7), ('a', 'l', 12, 7, 15, 7)])
    make('tr_lift', *TR, [('m', 'r', 3, 11, 12, 12), ('a', 'l', 7, 11, 7, 4), ('a', 'l', 8, 11, 8, 4), ('w', 'l', 6, 5, 7, 2), ('w', 'l', 9, 5, 8, 2), ('m', 'e', 2, 12, 13, 15)])
    # the Slash wheel
    make('sl_sheathe', *SL, [('d', 'r', 5, 9, 10, 14), ('m', 'R', 5, 9, 10, 14), ('a', 'l', 7, 2, 7, 9), ('a', 'l', 8, 2, 8, 9), ('w', 'l', 4, 9, 11, 9)])
    make('sl_blur', *SL, [('a', 'l', 1, 5, 8, 5), ('a', 'l', 0, 8, 9, 8), ('a', 'l', 1, 11, 8, 11), ('m', 'E', 10, 5, 14, 11), ('w', 'p', 12, 7)])
    make('sl_mark', *SL, [('m', 'a', 1, 4, 14, 13, 180, 360), ('m', 'a', 1, 2, 14, 11, 0, 180), ('a', 'E', 5, 5, 10, 10), ('d', 'E', 6, 6, 9, 9), ('w', 'l', 3, 11, 12, 4)])
    make('sl_side', *SL, [('m', 'E', 9, 4, 13, 12), ('a', 'l', 2, 4, 5, 4), ('a', 'l', 1, 8, 6, 8), ('a', 'l', 2, 12, 5, 12), ('w', 'l', 6, 8, 8, 8), ('w', 'p', 11, 6)])


if __name__ == '__main__':
    icons()
    print('blade tree icons written')
