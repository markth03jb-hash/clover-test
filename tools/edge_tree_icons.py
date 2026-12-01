"""The G wheel's icons for the Black Grimoire's and Dark Grimoire's trees (original designs):
  sword_call        Sword Call       - a greatsword rising out of an open book
  black_divergence  Black Divergence - a blade-line streaking right, flakes behind it
  null_ward         Null Ward        - a broken ring of red round a black shield
  falling_cleave    Falling Cleave   - a blade point-down over a cracked ground
  dark_cloak        Dark Cloak       - a blade wrapped in curls of smoke
  dark_step         Shadow Step      - two footprints, the second fading into dark
  void_grip         Void Grip        - arrows drawn into a black hole
  night_fall        Night Fall       - a crescent over a dome of night
python3 tools/edge_tree_icons.py"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from icons import make

BK = ((60, 16, 18), (6, 3, 4), (235, 40, 34), (245, 230, 220))     # the Black Grimoire: blood-red on pitch black
DK = ((40, 22, 70), (5, 3, 10), (170, 100, 255), (235, 225, 255))   # the Dark Grimoire: violet on night


def icons():
    make('sword_call', *BK, [('d', 'r', 3, 11, 12, 13), ('m', 'l', 3, 11, 12, 11), ('a', 'l', 7, 2, 7, 10), ('a', 'l', 8, 2, 8, 10),
                             ('m', 'l', 5, 9, 10, 9), ('w', 'p', 7, 2)])
    make('black_divergence', *BK, [('a', 'l', 2, 8, 13, 8), ('w', 'l', 6, 7, 13, 7), ('m', 'l', 11, 6, 14, 8), ('m', 'l', 11, 10, 14, 8),
                                   ('d', 'p', 2, 6), ('d', 'p', 4, 10), ('m', 'p', 3, 5), ('m', 'p', 5, 11)])
    make('null_ward', *BK, [('m', 'a', 2, 2, 13, 13, 200, 340), ('m', 'a', 2, 2, 13, 13, 20, 160), ('d', 'g', [(7, 4), (11, 6), (10, 11), (7, 13), (4, 11), (3, 6)]),
                            ('a', 'G', [(7, 4), (11, 6), (10, 11), (7, 13), (4, 11), (3, 6)])])
    make('falling_cleave', *BK, [('a', 'l', 7, 1, 7, 10), ('a', 'l', 8, 1, 8, 10), ('m', 'l', 5, 3, 10, 3), ('w', 'p', 7, 10),
                                 ('m', 'l', 2, 13, 13, 13), ('m', 'l', 7, 11, 5, 13), ('m', 'l', 8, 11, 11, 13)])
    make('dark_cloak', *DK, [('w', 'l', 7, 2, 7, 12), ('m', 'l', 5, 11, 9, 11), ('m', 'a', 3, 3, 9, 9, 90, 270), ('m', 'a', 6, 6, 12, 12, 270, 450),
                             ('a', 'p', 3, 13), ('a', 'p', 11, 3)])
    make('dark_step', *DK, [('w', 'E', 3, 9, 5, 13), ('w', 'p', 4, 8), ('m', 'E', 9, 4, 11, 8), ('m', 'p', 10, 3), ('a', 'l', 6, 11, 9, 6)])
    make('void_grip', *DK, [('d', 'E', 5, 5, 10, 10), ('m', 'e', 4, 4, 11, 11), ('a', 'l', 1, 1, 4, 4), ('a', 'l', 14, 1, 11, 4),
                            ('a', 'l', 1, 14, 4, 11), ('a', 'l', 14, 14, 11, 11), ('w', 'p', 7, 7)])
    make('night_fall', *DK, [('w', 'E', 4, 2, 9, 7), ('d', 'E', 6, 1, 11, 6), ('m', 'a', 2, 8, 13, 19, 180, 360), ('m', 'l', 2, 13, 13, 13), ('a', 'p', 11, 9)])


if __name__ == '__main__':
    icons()
    print('edge tree icons written')
