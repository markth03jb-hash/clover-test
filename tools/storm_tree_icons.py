"""The G wheel's icons for the Overdrive Grimoire's and Weather Grimoire's trees (original designs):
  od_quickdraw   Quickdraw        - a katana rising out of a sheath, a glint at its tip
  od_sheathe     Sheathe          - a figure's streak backward, a blade laid flat
  od_breathe     Breathe          - a heart with a slow, falling trace through it
  od_sense       Pulse Sense      - an eye with a heartbeat spike across it
  wx_forecast    Change Forecast  - a sun half behind a cloud, an arrow turning round them
  wx_hop         Tailwind Hop     - an arc of a leap riding wind lines
  wx_umbrella    Umbrella         - a little cloud-roof over a figure, drops glancing off
  wx_clear       Clear Skies      - a clean sun on a clear ring, sparkles
python3 tools/storm_tree_icons.py"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from icons import make

OD = ((90, 10, 18), (14, 2, 4), (255, 60, 70), (255, 220, 225))       # Overdrive: crimson on near-black
WX = ((40, 70, 110), (6, 12, 22), (150, 200, 255), (255, 230, 120))    # Weather: sky-blue on storm-navy, a sun-yellow accent


def icons():
    path = os.path.join(HERE, '..', 'src/main/resources/assets/iron_spell_grimoire/textures/gui/spell_icons')
    names = ['od_quickdraw', 'od_sheathe', 'od_breathe', 'od_sense', 'wx_forecast', 'wx_hop', 'wx_umbrella', 'wx_clear']
    for n in names:
        if os.path.exists(os.path.join(path, n + '.png')) and '--force' not in sys.argv:
            raise SystemExit('refusing to overwrite ' + n + '.png (pass --force)')
    make('od_quickdraw', *OD, [('d', 'r', 6, 9, 9, 14), ('m', 'R', 6, 9, 9, 14), ('a', 'l', 7, 2, 7, 9), ('a', 'l', 8, 2, 8, 9), ('m', 'l', 5, 9, 10, 9), ('w', 'p', 7, 1), ('w', 'p', 8, 2)])
    make('od_sheathe', *OD, [('m', 'l', 6, 5, 13, 5), ('m', 'l', 7, 8, 14, 8), ('m', 'l', 6, 11, 13, 11), ('a', 'E', 2, 6, 5, 10), ('w', 'l', 1, 13, 10, 13), ('a', 'l', 1, 14, 3, 14)])
    make('od_breathe', *OD, [('m', 'g', [(7, 13), (2, 7), (2, 4), (4, 2), (7, 4), (10, 2), (12, 4), (12, 7)]), ('w', 'l', 1, 7, 4, 7), ('w', 'l', 4, 7, 6, 9), ('w', 'l', 6, 9, 9, 9),
                             ('w', 'l', 9, 9, 14, 11)])
    make('od_sense', *OD, [('m', 'a', 1, 4, 14, 13, 180, 360), ('m', 'a', 1, 2, 14, 11, 0, 180), ('a', 'E', 5, 5, 10, 10), ('d', 'E', 6, 6, 9, 9), ('w', 'l', 0, 8, 4, 8),
                           ('w', 'l', 4, 8, 6, 3), ('w', 'l', 6, 3, 8, 12), ('w', 'l', 8, 12, 10, 8), ('w', 'l', 10, 8, 15, 8)])
    make('wx_forecast', *WX, [('a', 'E', 2, 2, 8, 8), ('w', 'E', 5, 6, 13, 11), ('w', 'E', 3, 8, 9, 12), ('m', 'a', 0, 0, 15, 15, 200, 340), ('m', 'l', 13, 3, 14, 5), ('m', 'l', 13, 3, 11, 3)])
    make('wx_hop', *WX, [('a', 'a', 2, 3, 13, 18, 190, 350), ('w', 'p', 13, 9), ('w', 'p', 12, 8), ('m', 'l', 1, 12, 6, 12), ('m', 'l', 2, 14, 8, 14), ('m', 'l', 3, 10, 5, 10)])
    make('wx_umbrella', *WX, [('w', 'E', 2, 3, 8, 7), ('w', 'E', 6, 2, 13, 7), ('w', 'r', 3, 5, 12, 7), ('m', 'r', 7, 9, 8, 14), ('m', 'E', 6, 8, 9, 10),
                              ('m', 'l', 1, 9, 2, 11), ('m', 'l', 13, 9, 14, 11), ('m', 'l', 0, 13, 1, 14)])
    make('wx_clear', *WX, [('m', 'e', 1, 1, 14, 14), ('a', 'E', 4, 4, 11, 11), ('w', 'E', 6, 6, 9, 9), ('w', 'p', 2, 2), ('w', 'p', 13, 12), ('w', 'p', 12, 2), ('a', 'p', 3, 12)])


if __name__ == '__main__':
    icons()
    print('storm tree icons written')
