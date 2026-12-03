"""Every skill-tree node gets an icon of its own (server/BookTree, client/BookTreeScreen).

Nodes that name no icon (stats, passives, keystones) - and roots that would only repeat one of their tree's page
icons - get "tn_<tree>_<id>" (BookTree.withIcons gives them that name). This script reads BookTree.java the same way,
picks a picture for each node from what it does (a blade for harm, a heart for health, a boot for speed, a drop for
mana, a shield for blows landing softer, an hourglass for time ...), draws it in its tree's colours and varies it per
node (pips, a frame for keystones, the accent) so no two icons in one tree are alike.

python3 tools/tree_node_icons.py          (rewrites every tn_*.png; touches nothing else)
"""
import os, re, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from icons import make

SRC = os.path.join(HERE, '..', 'src/main/java/com/ironspellgrimoire/server/progression/BookTree.java')
CLIENT = os.path.join(HERE, '..', 'src/main/java/com/ironspellgrimoire/client/BookTreeClient.java')
OUT = os.path.join(HERE, '..', 'src/main/resources/assets/iron_spell_grimoire/textures/gui/spell_icons')
TREES = ['vector', 'fuse', 'foreseen', 'bound', 'omen', 'black', 'dark', 'wind', 'meridian', 'overdrive', 'weather', 'treasure', 'slash']


def jstrings(call):
    """The arguments of a n(...)/k(...) call: Java strings unescaped, everything else as written."""
    out, i, cur, depth = [], 0, '', 0
    while i < len(call):
        ch = call[i]
        if ch == '"':
            j, s = i + 1, ''
            while call[j] != '"':
                if call[j] == '\\': s += call[j + 1]; j += 2
                else: s += call[j]; j += 1
            cur += '\x00' + s
            i = j + 1
            continue
        if ch == ',' and depth == 0: out.append(cur.strip()); cur = ''
        else:
            if ch == '(': depth += 1
            if ch == ')': depth -= 1
            cur += ch
        i += 1
    out.append(cur.strip())
    return [a[1:] if a.startswith('\x00') else a for a in out]


def nodes():
    src = open(SRC).read()
    trees = []
    for t in TREES:
        m = re.search(r'private static List<Node> ' + t + r'\(\) \{(.*?)return l;', src, re.S)
        body = m.group(1)
        out = []
        for c in re.finditer(r'l\.add\((n|k)\((.*?)\)\);\n', body):
            a = jstrings(c.group(2))
            if c.group(1) == 'n': out.append(dict(id=a[0], kind=a[6], name=a[7], desc=a[8], icon=a[9]))
            else: out.append(dict(id=a[0], kind='KEY', name=a[5], desc=a[6], icon=''))
        trees.append(out)
    return trees


def needs(tree):
    """The same rule as BookTree.withIcons: no icon, or a root that repeats a page icon of its tree."""
    pages = {n['icon'] for n in tree if n['kind'] in ('SKILL', 'WHEEL') and n['icon']}
    return [n for n in tree if not n['icon'] or (n['kind'] == 'ROOT' and n['icon'] in pages)]


def themes():
    rows = re.findall(r'\{(0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+), (0x[0-9A-Fa-f]+)\}', open(CLIENT).read())
    def rgb(h): v = int(h, 16); return ((v >> 16) & 255, (v >> 8) & 255, v & 255)
    out = []
    for r in rows[:len(TREES)]:
        bg, line, acc, bright = rgb(r[0]), rgb(r[2]), rgb(r[3]), rgb(r[4])
        out.append((tuple(min(255, c + 22) for c in line), bg, acc, bright))
    return out


# ------------------------------------------------------------------ the pictures (16 x 16; m main, a accent, w white, d dark)
G = {
    'blade':   [('m', 'l', 3, 12, 11, 4), ('m', 'l', 4, 12, 12, 4), ('w', 'l', 4, 11, 11, 4), ('a', 'l', 2, 10, 5, 13), ('a', 'p', 2, 13)],
    'heart':   [('m', 'g', [(7, 12), (3, 8), (3, 5), (5, 3), (7, 5), (9, 3), (11, 5), (11, 8)]), ('w', 'p', 5, 5)],
    'boot':    [('m', 'r', 5, 3, 8, 10), ('m', 'r', 5, 9, 11, 11), ('a', 'l', 2, 6, 4, 6), ('a', 'l', 1, 8, 4, 8), ('w', 'l', 6, 4, 6, 8)],
    'drop':    [('m', 'g', [(7, 2), (4, 8), (4, 10), (6, 12), (9, 12), (11, 10), (11, 8), (8, 2)]), ('w', 'l', 6, 8, 6, 10)],
    'shield':  [('m', 'g', [(3, 3), (12, 3), (12, 8), (7, 13), (3, 8)]), ('d', 'g', [(5, 5), (10, 5), (10, 8), (7, 11), (5, 8)]), ('a', 'l', 7, 5, 7, 10)],
    'hourglass': [('m', 'l', 4, 2, 11, 2), ('m', 'l', 4, 13, 11, 13), ('m', 'g', [(5, 3), (10, 3), (7, 7)]), ('a', 'g', [(7, 8), (10, 12), (5, 12)]), ('w', 'p', 7, 7)],
    'cross':   [('m', 'r', 6, 3, 9, 12), ('m', 'r', 3, 6, 12, 9), ('w', 'r', 7, 4, 8, 5)],
    'eye':     [('m', 'a', 2, 4, 13, 13, 200, 340), ('m', 'a', 2, 2, 13, 11, 20, 160), ('a', 'E', 5, 5, 10, 10), ('d', 'E', 6, 6, 9, 9), ('w', 'p', 8, 6)],
    'flame':   [('m', 'g', [(7, 2), (4, 7), (4, 11), (7, 13), (10, 11), (10, 7), (9, 5), (8, 7)]), ('a', 'g', [(7, 7), (6, 10), (7, 12), (9, 10)])],
    'flake':   [('m', 'l', 7, 2, 7, 13), ('m', 'l', 2, 7, 13, 7), ('m', 'l', 3, 3, 12, 12), ('m', 'l', 3, 12, 12, 3), ('w', 'p', 7, 7)],
    'bolt':    [('m', 'g', [(9, 1), (4, 8), (7, 8), (5, 14), (11, 6), (8, 6), (10, 1)]), ('w', 'p', 8, 3)],
    'cloud':   [('m', 'E', 3, 6, 8, 11), ('m', 'E', 6, 4, 12, 10), ('m', 'r', 4, 8, 12, 11), ('a', 'l', 5, 12, 4, 14), ('a', 'l', 9, 12, 8, 14)],
    'sun':     [('m', 'E', 5, 5, 10, 10), ('a', 'l', 7, 1, 7, 3), ('a', 'l', 7, 12, 7, 14), ('a', 'l', 1, 7, 3, 7), ('a', 'l', 12, 7, 14, 7), ('a', 'p', 3, 3), ('a', 'p', 12, 3), ('a', 'p', 3, 12), ('a', 'p', 12, 12)],
    'moon':    [('m', 'E', 3, 3, 12, 12), ('d', 'E', 6, 2, 14, 10), ('a', 'p', 12, 12), ('a', 'p', 13, 3)],
    'swirl':   [('m', 'a', 2, 2, 13, 13, 0, 270), ('a', 'a', 5, 5, 10, 10, 90, 360), ('w', 'p', 7, 7)],
    'beat':    [('m', 'l', 1, 8, 5, 8), ('m', 'l', 5, 8, 7, 3), ('m', 'l', 7, 3, 9, 12), ('m', 'l', 9, 12, 11, 8), ('m', 'l', 11, 8, 14, 8), ('w', 'p', 7, 3)],
    'skull':   [('m', 'E', 4, 3, 11, 10), ('m', 'r', 5, 9, 10, 12), ('d', 'r', 5, 6, 6, 7), ('d', 'r', 9, 6, 10, 7), ('d', 'l', 6, 11, 9, 11)],
    'up':      [('m', 'g', [(7, 2), (12, 7), (9, 7), (9, 13), (6, 13), (6, 7), (3, 7)]), ('w', 'l', 7, 3, 7, 5)],
    'ring':    [('m', 'e', 2, 2, 13, 13), ('a', 'e', 4, 4, 11, 11), ('w', 'p', 7, 2)],
    'crack':   [('m', 'l', 7, 1, 6, 5), ('m', 'l', 6, 5, 9, 8), ('m', 'l', 9, 8, 6, 11), ('m', 'l', 6, 11, 8, 14), ('a', 'l', 9, 8, 12, 9), ('a', 'l', 6, 5, 3, 4)],
    'feather': [('m', 'g', [(11, 2), (5, 7), (3, 12), (8, 10), (12, 4)]), ('a', 'l', 3, 13, 11, 3), ('w', 'p', 10, 4)],
    'fist':    [('m', 'r', 4, 5, 11, 11), ('d', 'l', 6, 5, 6, 7), ('d', 'l', 8, 5, 8, 7), ('a', 'l', 12, 7, 14, 7), ('a', 'l', 12, 9, 14, 9), ('w', 'l', 5, 6, 10, 6)],
    'coin':    [('m', 'E', 3, 3, 12, 12), ('a', 'e', 5, 5, 10, 10), ('w', 'l', 7, 6, 7, 9)],
    'chain':   [('m', 'e', 2, 2, 7, 7), ('a', 'e', 5, 5, 10, 10), ('m', 'e', 8, 8, 13, 13)],
    'crown':   [('m', 'g', [(2, 11), (2, 5), (5, 8), (7, 3), (9, 8), (12, 5), (12, 11)]), ('a', 'l', 2, 12, 12, 12), ('w', 'p', 7, 4)],
    'key':     [('m', 'e', 2, 5, 6, 9), ('m', 'l', 6, 7, 13, 7), ('m', 'l', 11, 7, 11, 10), ('m', 'l', 13, 7, 13, 9), ('w', 'p', 4, 7)],
    'wing':    [('m', 'g', [(2, 12), (4, 6), (9, 2), (13, 2), (11, 5), (13, 6), (10, 8), (12, 10), (7, 11)]), ('a', 'l', 3, 11, 11, 3)],
    'star':    [('m', 'g', [(7, 1), (9, 6), (14, 6), (10, 9), (12, 14), (7, 11), (2, 14), (4, 9), (0, 6), (5, 6)]), ('w', 'p', 7, 6)],
    'spiral':  [('m', 'a', 1, 1, 14, 14, 0, 300), ('m', 'a', 4, 4, 11, 11, 40, 340), ('a', 'E', 6, 6, 9, 9)],
    'gem':     [('m', 'g', [(7, 2), (12, 6), (7, 13), (2, 6)]), ('a', 'g', [(7, 2), (9, 6), (7, 13), (5, 6)]), ('w', 'l', 4, 6, 10, 6)],
    'mask':    [('m', 'E', 2, 3, 13, 12), ('d', 'E', 4, 5, 6, 7), ('d', 'E', 9, 5, 11, 7), ('a', 'a', 5, 7, 10, 11, 20, 160)],
    'hook':    [('m', 'a', 4, 2, 12, 12, 270, 450), ('m', 'l', 8, 12, 4, 12), ('a', 'g', [(3, 10), (5, 12), (3, 14)])],
    'gear':    [('m', 'E', 3, 3, 12, 12), ('d', 'E', 6, 6, 9, 9), ('m', 'r', 7, 1, 8, 14), ('m', 'r', 1, 7, 14, 8)],
    'bomb':    [('m', 'E', 3, 5, 11, 13), ('a', 'l', 10, 5, 12, 2), ('w', 'p', 13, 1), ('w', 'p', 5, 7)],
    'card':    [('m', 'r', 4, 2, 11, 13), ('d', 'R', 5, 3, 10, 12), ('a', 'g', [(7, 5), (9, 8), (7, 11), (5, 8)])],
    'chain_x': [('m', 'l', 2, 2, 13, 13), ('m', 'l', 2, 13, 13, 2), ('a', 'e', 5, 5, 10, 10)],
    'x':       [('m', 'l', 2, 2, 13, 13), ('m', 'l', 3, 2, 13, 12), ('m', 'l', 2, 13, 13, 2), ('m', 'l', 3, 13, 13, 3), ('w', 'p', 7, 7)],
    'sword2':  [('m', 'l', 2, 13, 12, 3), ('m', 'l', 3, 13, 13, 3), ('a', 'l', 3, 3, 13, 13), ('a', 'l', 3, 4, 12, 13)],
    'pages':   [('m', 'r', 2, 3, 7, 12), ('m', 'r', 8, 3, 13, 12), ('d', 'l', 7, 3, 7, 12), ('a', 'l', 3, 5, 6, 5), ('a', 'l', 9, 5, 12, 5), ('a', 'l', 3, 7, 6, 7)],
}

# what a node is about -> which picture (first match wins; name before description)
RULES = [
    ('beat', r'\bheart\b|bpm|pulse|beat'), ('hourglass', r'longer|lasts|\d+ s\b|second|duration|stays open|wait'),
    ('heart', r'max(imum)? health|\bhealth\b|vitality|thin skin|strong heart|gilded frame|weathered'),
    ('cross', r'\bheal|mend|warm'), ('drop', r'\bmana\b'), ('shield', r'softer|guard|ward|less from|armou?r|shelter|bulwark|iron wall'),
    ('boot', r'\bspeed\b|faster|quicker|light feet|swift|step|endurance|purse'), ('skull', r'dead|death|fell|kill|surgeon|under \d+% health|under half'),
    ('eye', r'\bsee|sight|sense|scent|mark|read|watch|foresee'), ('flame', r'fire|flame|burn|ember|hot\b|heat|coal'),
    ('flake', r'hail|chill|frost|ice|cold|snow|permafrost'), ('bolt', r'lightning|bolt|thunder|storm|static'),
    ('cloud', r'rain|fog|cloud|sky|forecast|weather'), ('sun', r'\bsun|noon|day|dawn|light\b|glow|zenith'), ('moon', r'night|dusk|moon|eclipse'),
    ('swirl', r'wind|gale|gust|breeze|air\b|tailwind|sylph'), ('coin', r'portal|vault|gold|treasur|ripple|hoard'), ('chain', r'chain|bind|bound'),
    ('crown', r"king|champion|crown|reign"), ('key', r'\bkey\b|unlock'), ('wing', r'wing|fly|flight|soar'), ('feather', r'feather|fall'),
    ('fist', r'knock|push|thrown back|shove|crush|weight|punch'), ('crack', r'break|shatter|crack|tear|split|rift'),
    ('bomb', r'fuse|blast|explo|bomb|burst'), ('card', r'card|omen|luck|fortune'), ('mask', r'mask|face|demon|devil'),
    ('spiral', r'void|dark|abyss|black hole|cocoon'), ('gem', r'salt|crystal|gem|shard'), ('x', r'cross\b|x\b'),
    ('sword2', r'sword|edge|cut|slash|blade|line'), ('up', r'grow|more|rank|harder|deeper|stronger|keen|sharp'), ('blade', r'damage|harm|strike|hit|blow'),
]
ORDER = list(G)


def pick(n):
    text = (n['name'] + ' || ' + n['desc']).lower()
    for g, rx in RULES:
        if re.search(rx, n['name'].lower()): return g
    for g, rx in RULES:
        if re.search(rx, text): return g
    return 'star'


def pips(v):
    """Small marks in the corners that tell otherwise-alike icons apart (v = 0, 1, 2 ...)."""
    spots = [(1, 1), (14, 1), (1, 14), (14, 14), (1, 7), (14, 7), (7, 1), (7, 14)]
    out = []
    for b in range(8):
        if v >> b & 1: out.append(('a', 'p') + spots[b])
    return out


def main():
    trees, th = nodes(), themes()
    made = 0
    for t, tree in enumerate(trees):
        bg_c, bg_e, main_c, acc = th[t]
        used = set()
        for n in needs(tree):
            g = pick(n)
            v = 0
            while (g, v) in used: v += 1
            used.add((g, v))
            cmds = list(G[g]) + pips(v)
            m_col, a_col = main_c, acc
            if n['kind'] == 'KEY':   # a keystone: framed, brighter
                cmds = [('a', 'R', 0, 0, 15, 15)] + cmds
                m_col, a_col = acc, main_c
            elif n['kind'] == 'PASSIVE':
                cmds = [('d', 'e', 0, 0, 15, 15)] + cmds
            make('tn_' + TREES[t] + '_' + n['id'].lower(), bg_c, bg_e, m_col, a_col, cmds)
            made += 1
    print(made, 'tree icons written')


if __name__ == '__main__':
    main()
