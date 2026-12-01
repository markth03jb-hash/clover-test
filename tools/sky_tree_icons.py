"""The G wheel's icons for the Wind Grimoire's and Meridian Grimoire's trees (original designs):
  wind_gust_step  Gust Step        - a figure's streak with three wind lines behind
  wind_updraft    Updraft          - an arrow rising out of a curl of wind
  wind_crosswind  Crosswind        - wind lines blowing outward from a point
  wind_shelter    Sylph's Shelter  - a ring of wind round a small shield
  sun_page        Turn the Page    - an open book, half sun and half moon
  sun_step        Solar Step       - a streak of light with a small sun at its head
  sun_morning     Morning Light    - a sun rising over a horizon, a plus in its light
  sun_glow        Borrowed Glow    - a sun with a ring of light round it
python3 tools/sky_tree_icons.py"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from icons import make

WD = ((30, 80, 70), (4, 16, 14), (140, 240, 210), (240, 255, 250))     # the Wind Grimoire: pale green-white on sea-green
SN = ((110, 70, 14), (18, 10, 2), (255, 194, 58), (255, 244, 214))    # Meridian: sun-gold on dusk-brown


def icons():
    make('wind_gust_step', *WD, [('m', 'l', 2, 5, 8, 5), ('m', 'l', 1, 8, 9, 8), ('m', 'l', 2, 11, 8, 11), ('a', 'E', 10, 6, 13, 10), ('w', 'p', 12, 7)])
    make('wind_updraft', *WD, [('a', 'l', 7, 2, 7, 11), ('a', 'l', 8, 2, 8, 11), ('w', 'l', 5, 4, 7, 2), ('w', 'l', 10, 4, 8, 2), ('m', 'a', 3, 10, 12, 15, 180, 360)])
    make('wind_crosswind', *WD, [('w', 'p', 7, 7), ('a', 'l', 7, 6, 7, 1), ('a', 'l', 8, 8, 13, 8), ('a', 'l', 7, 9, 7, 14), ('a', 'l', 6, 7, 1, 7),
                                 ('m', 'l', 9, 5, 12, 2), ('m', 'l', 9, 10, 12, 13), ('m', 'l', 5, 10, 2, 13), ('m', 'l', 5, 5, 2, 2)])
    make('wind_shelter', *WD, [('m', 'a', 1, 1, 14, 14, 0, 300), ('a', 'a', 3, 3, 12, 12, 120, 420), ('d', 'g', [(7, 5), (10, 6), (9, 10), (7, 11), (5, 10), (4, 6)]),
                               ('w', 'G', [(7, 5), (10, 6), (9, 10), (7, 11), (5, 10), (4, 6)])])
    make('sun_page', *SN, [('d', 'r', 2, 6, 13, 12), ('m', 'l', 7, 6, 7, 12), ('a', 'E', 3, 2, 6, 5), ('w', 'p', 4, 3), ('m', 'E', 9, 2, 12, 5), ('d', 'E', 10, 1, 13, 4)])
    make('sun_step', *SN, [('m', 'l', 1, 9, 9, 9), ('m', 'l', 2, 11, 8, 11), ('a', 'l', 3, 7, 9, 7), ('a', 'E', 9, 6, 13, 10), ('w', 'p', 11, 8)])
    make('sun_morning', *SN, [('m', 'l', 1, 11, 14, 11), ('a', 'a', 4, 6, 11, 16, 180, 360), ('w', 'l', 7, 5, 7, 9), ('w', 'l', 5, 7, 9, 7), ('m', 'l', 2, 7, 3, 8), ('m', 'l', 13, 7, 12, 8)])
    make('sun_glow', *SN, [('m', 'e', 1, 1, 14, 14), ('a', 'E', 4, 4, 11, 11), ('w', 'E', 6, 6, 9, 9), ('m', 'p', 7, 0), ('m', 'p', 7, 15), ('m', 'p', 0, 7), ('m', 'p', 15, 7)])


if __name__ == '__main__':
    icons()
    print('sky tree icons written')
