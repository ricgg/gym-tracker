"""Draws the catalogue's exercise icons and their movements.

    python tools/exercise_icons.py [preview.html]

Writes, one line per exercise in the order of Seed.kt, app/src/main/assets/exercise-icons.txt (the
still drawings) and exercise-motion.txt (the same ones moving), and optionally a page to look at
them all. A drawing is a list of strokes on a 100 x 100 square: L line, C disc, O ring, G rounded
shape; colours: b body, f far limb, m muscle, e equipment, g lighter equipment, h the light centre
of a plate.

A movement is the drawing at several moments. `v(a, b)` is a value going from `a`, the still
drawing, to `b`, the other end of the repetition. Elbows and knees are only hinted: `bend` places
them so that limbs keep the length they have in the still drawing.
"""
import math
import os
import sys

out = []
now = 0.0
lengths, joints = {}, [0]


def v(a, b):
    if isinstance(a, tuple): return tuple(x + (y - x) * now for x, y in zip(a, b))
    return a + (b - a) * now
def plus(p, *q): return (p[0] + sum(x[0] for x in q), p[1] + sum(x[1] for x in q))
def polar(c, r, a, b=None):
    t = math.radians(a if b is None else v(a, b)); return (c[0] + r * math.cos(t), c[1] + r * math.sin(t))
def turn(p, c, a):
    t = math.radians(a); x, y = p[0] - c[0], p[1] - c[1]
    return (c[0] + x * math.cos(t) - y * math.sin(t), c[1] + x * math.sin(t) + y * math.cos(t))
def joint(a, b, l1, l2, hint):
    dx, dy = b[0] - a[0], b[1] - a[1]; n = math.hypot(dx, dy) or .01; q = max(abs(l1 - l2) + .01, min(n, l1 + l2 - .01))
    k = (l1 * l1 - l2 * l2 + q * q) / (2 * q); h = math.sqrt(max(0, l1 * l1 - k * k))
    s = 1 if dx * (hint[1] - a[1]) - dy * (hint[0] - a[0]) >= 0 else -1
    return (a[0] + dx / n * k - s * dy / n * h, a[1] + dy / n * k + s * dx / n * h)
def bend(a, m, b):
    """The elbow or knee between `a` and `b`, on the side of the hint `m`."""
    key = joints[0]; joints[0] += 1
    if now == 0 and key not in lengths: lengths[key] = (math.dist(a, m), math.dist(m, b)); return m
    return joint(a, b, *lengths[key], m)


def L(c, w, *p): out.append(("L", c, w, p))
def C(c, r, x, y): out.append(("C", c, r, ((x, y),)))
def O(c, r, w, x, y): out.append(("O", c, (r, w), ((x, y),)))
def G(c, *p): out.append(("G", c, 7, p))


# Equipment
def plate(x, y, r=13):
    C("e", r, x, y); O("g", r - 4.5, 1.6, x, y); C("h", 2.6, x, y)
def bell(x, y, r=7): C("e", r, x, y); C("g", r * .4, x, y)
def dumbbell(x, y, a=0, n=8):
    dx, dy = math.cos(math.radians(a)), math.sin(math.radians(a))
    L("e", 3.5, (x - n * dx, y - n * dy), (x + n * dx, y + n * dy))
    for s in (-1, 1): L("e", 9, (x + s * n * dx - s * dx, y + s * n * dy - s * dy), (x + s * (n + 2) * dx, y + s * (n + 2) * dy))
def longbar(y, a=8, b=92, big=11):
    L("e", 3.5, (a - 3, y), (b + 3, y))
    for x in (a + 3, b - 3): L("e", 7, (x, y - big), (x, y + big))
def cable(*p): L("g", 2.4, *p)
def tower(x, y=6): L("g", 5, (x, y), (x, 92))
def kettle(x, y): O("e", 5.5, 3.5, x, y); C("e", 8, x, y + 10)
def pads(): L("g", 34, (50, 48), (50, 60))
def floor(): L("g", 4, (8, 93), (92, 93))


def side(hip, knee, ankle, sho, head, elbow, hand, hl="", foot=1, mid=lambda: None, back=None, toe=None):
    """A figure from the side. hl: thigh torso back chest core glute shoulder upper fore calf."""
    hl = hl.split(); knee = bend(hip, knee, ankle); elbow = bend(sho, elbow, hand)
    if back:
        k = bend(hip, back[0], back[1])
        L("f", 9, hip, k); L("f", 7.5, k, back[1], back[2] if len(back) > 2 else (back[1][0] + 9 * foot, back[1][1] + 1))
    L("b", 8, knee, ankle, toe or (ankle[0] + 10 * foot, ankle[1] + 1))
    if "calf" in hl: L("m", 9, (knee[0] * .8 + ankle[0] * .2, knee[1] * .8 + ankle[1] * .2), (knee[0] * .35 + ankle[0] * .65, knee[1] * .35 + ankle[1] * .65))
    L("b", 14, sho, hip); L("m" if "thigh" in hl else "b", 11, hip, knee)
    if "torso" in hl: L("m", 14, sho, hip)
    dx, dy = hip[0] - sho[0], hip[1] - sho[1]; n = math.hypot(dx, dy) or 1
    fx, fy = dy / n, -dx / n
    def strip(a, b, o, w): L("m", w, *[(sho[0] + dx * t + fx * o * foot, sho[1] + dy * t + fy * o * foot) for t in (a, b)])
    if "chest" in hl: strip(.08, .42, 3.2, 8.5)
    if "core" in hl: strip(.42, .9, 3, 8.5)
    if "back" in hl: strip(.05, .6, -2.4, 10)
    if "glute" in hl: C("m", 8.5, *hip)
    C("b", 7.5, *head)
    mid()
    L("b", 7, sho, elbow, hand)
    if "upper" in hl: L("m", 8.5, sho, elbow)
    if "fore" in hl: L("m", 8, elbow, hand)
    if "shoulder" in hl: C("m", 7.5, *sho)


LEGS = {"stand": ((42, 78), (41, 92)), "wide": ((24, 72), (22, 92)), "sit": ((31, 70), (31, 91)), "squat": ((27, 66), (33, 90)), "hang": ((43, 80), (48, 93)), "open": ((20, 71), (18, 91)), "bent": ((42, 76), (46, 80)), "closed": ((43, 71), (42, 91))}
mir = lambda p: (100 - p[0], p[1])
def front(el, ha, er=None, hr=None, hl="", legs="stand", head=(50, 17), y=34, hip=None, mid=lambda: None, facing=False):
    """A figure from the front (or back). Arms are given for the left side and mirrored unless both are.
    `facing`: limbs swing towards the viewer, so they look shorter instead of bending outwards."""
    er, hr = er or mir(el), hr or mir(ha)
    kn = LEGS[legs] if isinstance(legs, str) else legs
    hy = y + 28 if hip is None else hip
    k = kn[0]
    if not facing: el, er, k = bend((35, y), el, ha), bend((65, y), er, hr), bend((45, hy), *kn)
    for k, a, x in ((k, kn[1], 45), (mir(k), mir(kn[1]), 55)):
        L("b", 8, k, a); L("m" if "quads" in hl else "b", 10, (x, hy), k)
        if "calf" in hl: L("m", 8.5, k, (k[0], k[1] + 8))
    b = hy - 3
    G("b", (40, y), (60, y), (56, b), (44, b))
    if "lats" in hl: G("m", (38, y + 1), (47, y + 3), (47, y + 18), (44, y + 18)); G("m", (62, y + 1), (53, y + 3), (53, y + 18), (56, y + 18))
    if "chest" in hl: G("m", (40, y + 2), (46, y + 2), (46, y + 8), (42, y + 7)); G("m", (60, y + 2), (54, y + 2), (54, y + 8), (58, y + 7))
    if "traps" in hl: G("m", (50, y - 8), (38, y), (62, y))
    if "core" in hl: G("m", (45, y + 13), (55, y + 13), (54, b), (46, b))
    if "glute" in hl: C("m", 7.5, 43, hy); C("m", 7.5, 57, hy)
    C("b", 7.5, *head)
    mid()
    for s, e, h in (((35, y), el, ha), ((65, y), er, hr)):
        L("b", 7, s, e, h)
        if "upper" in hl: L("m", 8.5, s, e)
        if "fore" in hl: L("m", 8, e, h)
        if "shoulder" in hl: C("m", 7, *s)


# Recurring positions
def lying(elbow, hand, hl, mid, angle=0, smith=False):
    """On a bench, head to the left; a positive angle raises it."""
    if smith: L("g", 3.5, (35, 5), (35, 92))
    r = lambda x, y: turn((x, y), (62, 57), angle)
    L("g", 6, r(14, 67), (68, 67) if angle else (70, 67)); L("g", 5, (60, 70), (60, 89)); a = r(26, 70); L("g", 5, a, (a[0], 89))
    L("b", 8, (79, 60), (80, 87), (90, 88)); L("b", 11, (62, 57), (79, 59)); L("b", 14, r(34, 57), (61, 57))
    if "chest" in hl: L("m", 9, r(34, 53), r(47, 53.5))
    C("b", 7.5, *r(19, 56)); s = r(34, 54); elbow = bend(s, elbow, hand); mid(); L("b", 7, s, elbow, hand)
    if "upper" in hl: L("m", 8.5, s, elbow)
def seat(x=36, back=True, y=62):
    L("g", 6, (x - 4, y + 10), (x + 22, y + 10)); L("g", 5, (x + 8, y + 12), (x + 8, 91))
    if back: L("g", 6, (x - 10, y + 6), (x - 14, y - 32))
def seated(elbow, hand, hl="", mid=lambda: None, knee=(63, 62), ankle=(64, 86), sho=(36, 33), head=(38, 15), **k):
    side((39, 61), knee, ankle, sho, head, elbow, hand, hl, mid=mid, **k)
def standing(elbow, hand, hl="", mid=lambda: None, x=0, **k):
    side((47 + x, 54), (50 + x, 71), (47 + x, 89), (48 + x, 31), (51 + x, 14), (elbow[0] + x, elbow[1]), (hand[0] + x, hand[1]), hl, mid=mid, **k)
def hinge(elbow, hand, hl, mid, low=False, **k):
    s, h = ((64, 44), (77, 41)) if low else ((58, 38), (69, 27))
    side((36, 48 if low else 54), (50, 67), (46, 88), s, h, elbow, hand, hl, mid=mid, **k)
def squat(elbow, hand, load, behind=False, rail=False):
    """Up from the bottom. The arm and `load` are given from the shoulder and lean with the torso."""
    hip, a = v((37, 61), (48, 36)), v(0, -23)
    at = lambda p: plus(hip, turn(plus((13, -26), p), (0, 0), a))
    if rail: L("g", 4, (43, v(4, -22)), (43, 92))
    if behind: load(*at((-7, -4)))
    side(hip, (63, 63), (49, 86), at((0, 0)), at((7, -16)), at(elbow), at(hand), "thigh", back=(v((59, 66), (56, 62)), (45, 86)), mid=lambda: None if behind else load(*at(hand)))
def hang(hl, wide=True, pad=False):
    y = v(40, 27); d = y - 40
    L("e", 5, (10, 12), (90, 12))
    if pad: L("g", 7, (32, 84 + d), (68, 84 + d)); L("g", 4, (76, 20), (76, 100)); L("g", 4, (66, 84 + d), (76, 84 + d))
    e, h = (v((23, 29), (18, 30)), (28, 13)) if wide else (v((33, 27), (27, 32)), (41, 13))
    front(e, h, hl=hl, legs=tuple((x, z + d) for x, z in LEGS["bent" if pad else "hang"]), head=(50, y - 15), y=y)
def legpress(hl, a=0, b=-14):
    s = v(a, b); m = lambda x, y: (x + .735 * s, y - .678 * s)
    L("g", 7, (12, 52), (26, 80), (48, 84)); L("g", 4, (40, 90), (96, 38)); L("e", 6, m(66, 14), m(90, 38))
    side((38, 72), (52, 46), m(72, 30), (22, 56), (16, 40), (30, 70), (42, 78), hl, toe=m(80, 24))
def bridge(plated):
    y = 0 if plated else 13; hip = v((46, 54 + y), (47, 74 + y * .8)); sho = (24, 62 + y * 1.6)
    L("b", 8, (72, 48 + y), (72, 86), (83, 87)); L("b", 11, hip, (71, 49 + y)); L("b", 14, sho, hip); C("m", 9.5, hip[0] + 1, hip[1] + 1)
    C("b", 7.5, 11, 58 + y * 2)
    if plated: plate(hip[0] + 1, hip[1] - 14); L("b", 7, (25, 60), (38, 58), plus(hip, (0, -12)))
    else: L("b", 7, (25, 85), (36, 88), (50, 88))

# Going round instead of back and forth: `now` is then the turn, 0 to 1
def gait(hip, ph, swing, lift, a=19.7, b=19, lean=8):
    th = math.radians(lean + swing * math.sin(ph)); sh = th - math.radians(14 + lift * max(0, math.cos(ph)))
    k = (hip[0] + a * math.sin(th), hip[1] + a * math.cos(th)); n = (k[0] + b * math.sin(sh), k[1] + b * math.cos(sh))
    return k, n, (n[0] + 9 * math.cos(sh), n[1] - 9 * math.sin(sh))
def striding(dx=0, dy=0, swing=38, lift=80, lean=(8, -21), carry=False, bent=80, hl=True):
    ph = 2 * math.pi * now; hip = (47 + dx, 51 + dy - 2 * abs(math.cos(ph))); sho = plus(hip, lean); head = plus(sho, (6, -16) if lean[0] > 4 else (3, -16))
    far, near = gait(hip, ph + math.pi, swing, lift), gait(hip, ph, swing, lift)
    def arm(ph, c, w):
        if carry: e, h = plus(sho, (1, 16)), plus(sho, (2 + 2 * math.sin(ph), 32))
        else:
            u = math.radians(-swing * 1.1 * math.sin(ph)); f = u + math.radians(bent)
            e = (sho[0] + 15 * math.sin(u), sho[1] + 15 * math.cos(u)); h = (e[0] + 14 * math.sin(f), e[1] + 14 * math.cos(f))
        L(c, w, sho, e, h); return h
    if not carry: arm(ph + math.pi, "f", 6.5)
    L("f", 9.5, hip, far[0]); L("f", 7.5, *far)
    L("b", 8, *near); L("b", 14, sho, hip); L("m" if hl else "b", 11, hip, near[0]); C("b", 7.5, *head)
    if carry:
        h = plus(sho, (2 + 2 * math.sin(ph), 35)); dumbbell(*h, 0, 11)
        e = plus(sho, (1, 16)); L("b", 7, sho, e, plus(h, (0, -3))); L("m", 8, e, plus(h, (0, -3)))
    else: arm(ph, "b", 6.5)
def speed(): [L("g", 3, (a, y), (b, y)) for a, b, y in ((8, 24, 30), (5, 18, 42), (10, 22, 54))]
def rushing():
    for k, (a, y) in enumerate(((22, 30), (15, 42), (20, 54))):
        x = a - 16 * ((now * 2 + k / 3) % 1); L("g", 3, (x, y), (x + 9, y))


D = []
def d(*steps, lo=0, still=None, turns=0, ms=2600):
    """`lo`: how far before the still drawing the repetition starts. `turns`: goes round, in so many ms, instead of back and forth in `ms`."""
    D.append((lambda: [s() for s in steps], lo, still, turns, ms))
F = lambda f, *a, **k: (lambda: f(*a, **k))
def run(dx=0, dy=0):
    p = lambda *q: [(x + dx, y + dy) for x, y in q]
    L("f", 6.5, *p((53, 28), (66, 38), (76, 28))); L("m", 10.5, *p((46, 51), (37, 68))); L("b", 8, *p((37, 68), (19, 69), (15, 62)))
    L("b", 14, *p((55, 29), (47, 50))); L("m", 11, *p((47, 51), (65, 59))); L("b", 8, *p((65, 59), (63, 78), (73, 80)))
    C("b", 7.5, 61 + dx, 13 + dy); L("b", 6.5, *p((53, 29), (39, 37), (43, 51)))
def still(*steps): return lambda: [s() for s in steps]
follow = lambda f, p, dx=0, dy=0, *a: f(p[0] + dx, p[1] + dy, *a)

# 1-15 chest
def press(up, down, eu, ed, hl, load, angle=0, dy=-2, smith=False):
    h = v(up, down); lying(v(eu, ed), h, hl, F(load, h[0], h[1] + dy), angle, smith)
big = lambda x, y: bell(x, y, 8.5)
d(F(lambda: press((35, 24), (37, 44), (41, 39), (50, 52), "chest", plate)))
d(F(lambda: press((35, 26), (37, 45), (41, 39), (50, 52), "chest", big, dy=-5)))
d(lambda: press((43, 15), (46, 31), (47, 28), (58, 42), "chest", plate, 28, 0))
d(lambda: press((43, 15), (46, 32), (47, 28), (58, 42), "chest", big, 28, -3))
d(lambda: press((38, 30), (39, 49), (43, 46), (52, 58), "chest", plate, -14))
def chestpress():
    h = v((67, 41), (53, 43)); L("g", 5, (84, 18), (84, 91)); L("g", 4, (84, 44), (h[0] + 1, 44))
    seated(v((50, 48), (44, 56)), h, "chest", F(L, "e", 5, (h[0] + 1, 32), (h[0] + 1, 50)))
d(seat, chestpress)
d(lambda: press((35, 24), (35, 44), (41, 39), (50, 52), "chest", plate, smith=True))
def fly(e, h, e2, h2, load, **k): p = v(h, h2); front(v(e, e2), p, mid=lambda: (load(*p), load(100 - p[0], p[1])), **k)
d(F(L, "g", 8, (50, 30), (50, 66)), lambda: fly((20, 40), (9, 26), (18, 22), (42, 8), lambda x, y: bell(x - (1 if x < 50 else -1), y - 4), hl="chest", legs="sit"))
d(pads, lambda: fly((20, 32), (13, 15), (18, 18), (43, 6), lambda x, y: bell(x, y - 4), hl="chest", legs="sit"))
d(pads, lambda: fly((19, 40), (20, 19), (34, 52), (43, 30), lambda x, y: L("e", 7, (x - (7 if x < 50 else -7), y - 3), (x - (7 if x < 50 else -7), y + 21)), hl="chest", legs="sit"))
def cross(cy, h, h2, e, e2, **k): p = v(h, h2); cable((5, cy), p); cable((95, cy), mir(p)); front(v(e, e2), p, hl="chest", **k)
d(lambda: cross(6, (43, 61), (8, 30), (25, 48), (20, 40)))
d(lambda: cross(92, (43, 27), (12, 58), (27, 44), (22, 48), head=(50, 14)))
def pushup():
    s, h = v((72, 57), (72, 75)), v((50, 66), (49, 78)); e = bend(s, v((72, 74), (58, 72)), (72, 88)); floor()
    L("b", 9, h, (18, 82), (15, 88)); L("b", 14, s, plus(h, (-2, 1))); L("m", 8.5, plus(s, (-2, 4)), plus(s, (-12, 8 - v(0, 5)))); C("b", 7.5, *v((85, 50), (86, 69))); L("b", 7, s, e, (72, 88))
d(pushup)
def dip(helped):
    y = v(30, 43); k = y - 30
    for a, b, x in ((14, 32, 18), (68, 86, 82)): L("e", 5, (a, 58), (b, 58)); L("g", 4, (x, 60), (x, 92))
    if helped: L("e", 7, (34, 84 + k), (66, 84 + k))
    front(v((24, 42), (17, 44)), (28, 57), hl="chest", legs=((42, 76 + k), (46, 80 + k)), head=(50, 13 + k), y=y)
d(F(dip, False))
d(F(dip, True))
# 16-34 back
d(F(hang, "lats"), lo=-.34)
d(F(hang, "lats upper", False), lo=-.12)
d(F(hang, "lats", True, True), lo=-.34)
def pulldown(wide):
    h = v((17, 20), (18, 44)) if wide else v((44, 20), (44, 46)); b = h[1] - 2; cable((50, 0), (50, b)); L("g", 7, (32, 70), (68, 70))
    bar = F(L, "e", 5, (8, b + 6), (18, b), (82, b), (92, b + 6)) if wide else F(L, "e", 6, (42, b), (58, b))
    front(v((22, 38), (17, 60)) if wide else v((27, 36), (20, 56)), h, hl="lats", legs="sit", head=(50, 30 if wide else 31), y=44, mid=bar)
d(F(pulldown, True), lo=-.12)
d(F(pulldown, False), lo=-.1)
def straight(): h = v((76, 48), (58, 62)); cable((90, 8), (h[0] - 9, h[1])); standing(v((64, 38), (58, 47)), h, "back", F(L, "e", 6, (h[0] - 14, h[1] - 6), (h[0] - 4, h[1] + 5)), x=-10)
d(F(tower, 90), straight)
def row(e, h, e2, h2, load, dy, low=False, **k): p = v(h, h2); hinge(v(e, e2), p, "back", F(load, p[0], p[1] + dy), low)
d(lambda: row((47, 34), (54, 55), (56, 54), (57, 70), plate, 5))
d(lambda: row((62, 58), (62, 74), (52, 40), (60, 57), plate, 4, True))
def onearm():
    h = v((52, 54), (60, 73)); side((36, 47), (38, 68), (35, 88), (64, 38), (78, 32), v((48, 32), (58, 55)), h, "back", mid=F(bell, h[0], h[1] + 4, 8))
d(F(L, "g", 6, (52, 66), (92, 66)), F(L, "g", 5, (60, 68), (60, 90)), F(L, "g", 5, (86, 68), (86, 90)), F(L, "f", 7, (64, 38), (76, 50), (78, 62)), onearm)
def seatedrow():
    h = v((52, 50), (74, 49)); cable((92, 50), (h[0] + 4, h[1])); side((28, 66), (54, 60), (76, 74), v((32, 38), (38, 39)), v((36, 20), (44, 21)), v((26, 54), (52, 50)), h, "back", mid=F(L, "e", 6, (h[0] + 4, h[1] - 6), (h[0] + 4, h[1] + 6)), toe=(80, 66))
d(F(tower, 92, 40), F(L, "g", 6, (14, 76), (46, 76)), F(L, "g", 6, (82, 60), (86, 84)), seatedrow)
def machinerow():
    h = v((54, 45), (72, 44)); L("g", 4, (86, 44), (h[0] + 5, 44)); seated(v((28, 46), (50, 50)), h, "back", lambda: (L("e", 8, (50, 32), (50, 54)), L("e", 5, (h[0] + 5, 38), (h[0] + 5, 52))))
d(F(seat, 36, False), F(L, "g", 5, (86, 16), (86, 91)), machinerow)
def tbar(): h = v((60, 62), (62, 73)); L("e", 4, (8, 88), v((80, 52), (82, 65))); hinge(v((48, 38), (57, 54)), h, "back", lambda: plate(*v((78, 54), (80, 67)), 12))
d(tbar)
def lift(hip, hip2, knee, ankle, sho, sho2, head, head2, hand, hand2, hl, load, elbow=None, toe=None):
    h = v(hand, hand2); s = v(sho, sho2); e = elbow or ((sho[0] + hand[0]) / 2 + 1, (sho[1] + hand[1]) / 2)
    side(v(hip, hip2), knee, ankle, s, v(head, head2), v(e, ((sho2[0] + hand2[0]) / 2 + 1, (sho2[1] + hand2[1]) / 2)), h, hl, mid=F(load, *h))
d(lambda: lift((36, 56), (47, 43), (57, 67), (49, 86), (57, 38), (48, 16), (69, 27), (53, 0), (61, 73), (55, 50), "torso", lambda x, y: plate(x, y + 1), (60, 56)))
def sumo(): b = v(76, 66); front(v((37, 54), (37, 49)), (40, b - 2), hl="lats", legs="wide", y=v(34, 27), head=(50, v(17, 10)), mid=F(longbar, b, 8, 92, 13))
d(sumo)
d(F(L, "g", 5, (50, 78), (78, 78)), F(L, "g", 5, (64, 78), (64, 92)), lambda: lift((38, 52), (44, 50), (48, 69), (42, 89), (52, 31), (46, 24), (61, 17), (50, 8), (62, 62), (55, 55), "torso", lambda x, y: plate(x + 1, y + 1), (58, 46)))
def hyper():
    a = v(0, 66); r = lambda *p: turn(p, (50, 50), a)
    L("b", 9, (50, 50), (26, 82), (20, 76)); L("b", 14, (50, 50), r(74, 28)); L("m", 11, r(52, 46), r(68, 32)); C("b", 7.5, *r(84, 16)); L("b", 7, r(73, 31), r(64, 42), r(76, 44))
d(F(L, "g", 7, (44, 62), (58, 50)), F(L, "g", 5, (52, 58), (62, 92)), F(L, "g", 5, (22, 92), (70, 92)), F(L, "g", 5, (22, 80), (30, 90)), hyper)
def backmachine():
    s = v((30, 34), (53, 37)); L("e", 9, plus(s, (-12, -8)), plus(s, (-9, 6))); L("g", 4, plus(s, (-10, 6)), (32, 74)); side((39, 61), (63, 62), (64, 86), s, plus(s, v((0, -18), (9, -15))), plus(s, (14, 10)), plus(s, (12, -6)), "back")
d(F(seat, 36, False), backmachine)
def shrug(bar):
    k = v(0, -5); front((31, 50 + k) if bar else (28, 50 + k), (33, 64 + k) if bar else (25, 64 + k), hl="traps", y=34 + k, hip=62, mid=F(longbar, 65 + k) if bar else lambda: (dumbbell(23, 67 + k, 90, 5), dumbbell(77, 67 + k, 90, 5)))
d(F(shrug, True))
d(F(shrug, False))
# 35-46 shoulders
def ohp(): h = v((27, 12), (27, 37)); longbar(h[1] - 1, 8, 92, 9); front(v((24, 30), (20, 52)), h, hl="shoulder", head=(50, 25), y=42, legs="closed")
d(ohp)
def overhead(load, frame=False, e=(20, 40), h=(24, 20), h2=(30, 5), legs="sit"):
    p = v(h, h2); front(v(e, (20, 20)), p, hl="shoulder", legs=legs, mid=lambda: (load(*p), load(*mir(p))))
d(pads, F(overhead, lambda x, y: dumbbell(x, y - 5, 0, 6)))
d(F(L, "g", 4, (10, 91), (10, 1), (90, 1), (90, 91)), pads, lambda: overhead(lambda x, y: L("e", 6, (x - 12, y - 2), (x + 6, y - 2)) if x < 50 else L("e", 6, (x - 6, y - 2), (x + 12, y - 2)), e=(20, 42), h=(24, 24), h2=(28, 7)))
d(F(overhead, lambda x, y: dumbbell(x + (-2 if x < 50 else 2), y - 6, 0, 5), e=(30, 52), h=(36, 31), h2=(27, 4), legs="stand"))
d(lambda: fly((22, 35), (10, 33), (29, 48), (32, 58), lambda x, y: bell(x - (1 if x < 50 else -1), y + 1, 7.5), hl="shoulder"))
def onecable():
    h = v((90, 34), (67, 58)); cable((8, 86), (h[0] - 1, h[1] + 2)); front((31, 50), (36, 60), v((78, 36), (70, 47)), h, "shoulder", mid=F(L, "e", 6, (h[0], h[1] - 5), (h[0], h[1] + 6)))
d(F(L, "g", 5, (8, 40), (8, 92)), onecable)
def latmachine():
    e = polar((35, 34), 16.3, 169, 105); h = plus(e, v((7, 15), (6, 15))); front(e, h, hl="shoulder", legs="sit", mid=lambda: [L("e", 8, (x, e[1] - 7), (x, e[1] + 7)) for x in (e[0] - 7, 107 - e[0])])
d(pads, latmachine)
def raise_(): h = v((76, 31), (53, 58)); standing(v((61, 33), (51, 45)), h, "shoulder", F(bell, h[0] - 6, h[1] + v(0, 3), 8), x=-8)
d(raise_)
def reverse():
    h = v((10, 30), (36, 70)); e = bend((36, 44), v((22, 40), (30, 58)), h)
    L("b", 9, (45, 62), (42, 78), (41, 92)); L("b", 9, (55, 62), (58, 78), (59, 92)); G("b", (40, 44), (60, 44), (56, 60), (44, 60))
    L("b", 7, (36, 44), e, h); L("b", 7, (64, 44), mir(e), mir(h)); C("m", 7.5, 36, 44); C("m", 7.5, 64, 44); C("b", 8, 50, 50); bell(h[0] - 1, h[1] - v(2, -2)); bell(101 - h[0], h[1] - v(2, -2))
d(reverse)
d(pads, lambda: fly((21, 36), (8, 36), (26, 46), (43, 40), lambda x, y: L("e", 6, (x, y - 10), (x, y + 10)), hl="shoulder", legs="sit"))
def facepull(): h = v((54, 22), (80, 25)); cable((92, 20), (h[0] + 0, 22)); standing(v((32, 25), (64, 32)), h, "shoulder", F(L, "e", 5, (h[0] - 6, h[1] - 7), h, (h[0] - 6, h[1] + 7)), x=-6)
d(F(tower, 92), facepull)
def upright(): h = v((40, 40), (40, 65)); front(v((18, 26), (22, 50)), h, hl="shoulder", head=(50, 15), mid=F(longbar, h[1] + 1, 14, 86, 9))
d(upright)
# 47-54 biceps
def curl(load, hl="upper", x=-5, a=-33, b=78, r=20.2, wire=False):
    h = polar((48, 49), r, a, b)
    if wire: cable((92, 86), (h[0] + x, h[1]))
    standing((48, 49), h, hl, lambda: load(h[0] + x, h[1], v(a, b)), x=x)
d(F(curl, lambda x, y, a: plate(x + 1, y - 1, 12)), lo=-.25)
def ezcurl():
    h = v((35, 38), (35, 65)); k = h[1] - 38
    front((29, 52), h, hl="upper", facing=True, mid=lambda: (L("e", 4, *[(x, y + k) for x, y in ((6, 38), (28, 38), (36, 42), (44, 36), (56, 36), (64, 42), (72, 38), (94, 38))]), L("e", 7, (10, 31 + k), (10, 45 + k)), L("e", 7, (90, 31 + k), (90, 45 + k))))
d(ezcurl)
d(F(curl, lambda x, y, a: dumbbell(x + 1, y - 1, a + 89, 8)), lo=-.25)
d(lambda: fly((28, 52), (27, 34), (28, 52), (28, 67), lambda x, y: dumbbell(x - (2 if x < 50 else -2), y - v(4, -2), 90, 7), hl="upper", facing=True))
def inclinecurl(): h = polar((32, 54), 18.1, 84, -35); side((44, 63), (68, 64), (69, 87), (28, 36), (22, 18), (32, 54), h, "upper", mid=F(bell, *polar((32, 54), 22, 84, -35)))
d(F(L, "g", 7, (40, 72), (14, 28)), F(L, "g", 6, (36, 74), (60, 74)), F(L, "g", 5, (48, 76), (48, 91)), inclinecurl)
def preacher(): side((31, 61), (52, 66), (52, 88), (40, 34), (46, 17), (64, 55), polar((64, 55), 19.7, -60, 45), "upper", mid=F(bell, *polar((64, 55), 23.5, -60, 45)))
d(F(L, "e", 8, (52, 44), (70, 64)), F(L, "g", 5, (64, 60), (64, 91)), F(seat, 28, False), preacher)
d(F(tower, 92, 40), F(curl, lambda x, y, a: L("e", 6, polar((x, y), 7, a + 88), polar((x, y), 7, a - 92)), "upper", -6, -34, 66, 19.4, True), lo=-.2)
def concentration(): side((30, 61), (58, 60), (60, 87), (42, 34), (52, 18), (56, 54), polar((56, 54), 19, -72, 68), "upper", mid=F(bell, *polar((56, 54), 22.5, -72, 68)))
d(F(seat, 26, False), concentration)
# 55-61 triceps
def pushdown(rope, a, r):
    h = polar((48, 49), r, a, -45); cable((92, 8), (h[0] - 6, h[1] - (12 if rope else 3)))
    m = F(L, "e", 5, (h[0] - 12, h[1] + 4), (h[0] - 5, h[1] - 12), (h[0] + 1, h[1] + 4)) if rope else F(L, "e", 6, (h[0] - 10, h[1] - 6), (h[0] - 2, h[1] + 6))
    standing((48, 49), h, "upper", m, x=-6)
d(F(tower, 92), F(pushdown, False, 27, 17.9), lo=-.65)
d(F(tower, 92), F(pushdown, True, 36, 18.6), lo=-.45)
def overheadext(): h = polar((54, 12), 18.4, 167, 268); standing((54, 12), h, "upper", F(dumbbell, h[0] + v(-2, 2), h[1] - v(-2, 5), v(90, 180), 6), x=2)
d(overheadext)
def skull(): h = polar((36, 33), 16.3, 191, 275); lying((36, 33), h, "upper", F(plate, h[0] - v(3, 0), h[1] - v(0, 3), 10))
d(skull)
d(lambda: press((39, 24), (40, 45), (45, 41), (52, 56), "upper", plate))
def kickback(): h = polar((40, 38), 21.6, 146, 78); hinge((40, 38), h, "upper", F(bell, h[0] - 3, h[1] + 2), True)
d(kickback)
def benchdip(): side(v((44, 66), (43, 79)), (66, 66), (86, 86), v((41, 38), (41, 51)), v((46, 21), (46, 34)), v((26, 42), (22, 44)), (31, 56), "upper", toe=(90, 78))
d(F(L, "g", 7, (8, 58), (34, 58)), F(L, "g", 5, (12, 60), (12, 91)), F(L, "g", 5, (30, 60), (30, 91)), benchdip)
# 62-65 forearms
d(F(seat, 26, False), lambda: side((30, 61), (56, 61), (57, 87), (34, 34), (38, 16), (40, 53), (62, 53), "fore", mid=F(plate, *polar((61, 53), 7.6, -23, 60), 9)))
d(F(curl, lambda x, y, a: plate(x + 1, y - 1, 11), "fore", -5, -28, 78, 19.2), lo=-.2)
d(F(striding, 2, 3, 22, 25, (2, -23), True, hl=False), turns=1400, still=still(lambda: side((48, 54), (60, 70), (56, 89), (50, 31), (53, 14), (49, 48), (50, 63), "fore", back=((38, 70), (28, 86)), mid=F(dumbbell, 50, 66, 0, 11))))
d(F(L, "e", 5, (10, 10), (90, 10)), lambda: front((31, 28), (32, 11), hl="fore", legs=(v((43, 80), (44, 81)), v((48, 93), (50, 94))), head=(50, v(28, 29)), y=v(42, 43)), ms=4200)
# 66-76 quads
d(F(squat, (5, 12), (-3, -1), plate, True))
d(F(squat, (18, 5), (10, -3), lambda x, y: plate(x + 1, y, 11)))
def hack():
    k = v((0, 0), (-6, -20)); m = lambda *p: plus(p, k)
    side(m(42, 62), (68, 58), (64, 82), m(33, 34), m(34, 16), m(46, 40), m(40, 28), "thigh", toe=(74, 79), mid=F(L, "e", 7, m(38, 26), m(48, 23)))
d(lambda: L("g", 6, v((22, 14), (13, -14)), (40, 78)), F(L, "e", 7, (54, 92), (84, 80)), hack)
d(F(squat, (5, 12), (-3, -1), plate, True, True))
d(F(squat, (8, 15), (14, 3), lambda x, y: dumbbell(x + 3, y, 90, 6)))
def lunge(hip, hip2, bk, bk2, ba, ankle=(62, 87), step=0, toe=None):
    h = v(hip, hip2); k = plus(h, (-hip[0], -hip[1])); m = lambda *p: plus(p, k)
    side(h, (66 + step, 62), (ankle[0] + step, ankle[1]), m(47 + step, 32), m(50 + step, 15), m(49 + step, 48), m(50 + step, 60), "thigh", back=(v(bk, bk2), ba, (ba[0] - 5, ba[1] - 6)), mid=F(bell, *m(51 + step, 65)))
d(F(L, "g", 6, (6, 68), (26, 68)), F(L, "g", 5, (16, 70), (16, 91)), lambda: lunge((44, 56), (47, 42), (36, 80), (38, 66), (20, 64)))
d(F(legpress, "thigh"), lo=-.35)
def legext():
    a = polar((63, 62), 21.4, -11, 84); side((39, 61), (63, 62), a, (36, 33), (38, 15), (44, 48), (50, 62), "thigh", toe=plus(a, v((3, -9), (10, 2))), mid=F(C, "e", 6, a[0] - 2, a[1] - v(8, 0) + 0))
d(seat, F(L, "g", 4, (56, 72), (84, 70)), legext)
d(lambda: lunge((44, 56), (49, 43), (34, 82), (38, 68), (16, 86), (64, 87)))
d(speed, lambda: lunge((50, 56), (55, 43), (42, 82), (45, 68), (24, 86), (64, 87), 8))
def stepup():
    k = v((0, 0), (17, -20)); m = lambda *p: plus(p, k)
    side(m(42, 48), (66, 50), (64, 70), m(45, 26), m(49, 10), m(44, 42), m(46, 54), "thigh", back=(v((38, 68), (56, 50)), v((32, 89), (52, 71))), mid=F(bell, *m(47, 58)))
d(F(L, "g", 6, (52, 74), (88, 74), (88, 91), (52, 91), (52, 74)), stepup)
# 77-82 hamstrings
rdl = lambda load: lift((34, 47), (45, 44), (46, 66), (44, 88), (60, 38), (47, 17), (73, 30), (52, 1), (60, 66), (53, 45), "thigh", load, (61, 54))
d(lambda: rdl(lambda x, y: plate(x, y, 12)))
d(lambda: rdl(lambda x, y: dumbbell(x, y + 4, 0, 8)))
def lyingcurl():
    a = v(0, 82); r = lambda *p: turn(p, (75, 58), a)
    L("m", 11, (52, 57), (74, 58)); L("b", 8, (75, 58), r(76, 34), r(68, 28)); C("e", 6, *r(83, 36))
d(F(L, "g", 7, (14, 66), (72, 66)), F(L, "g", 5, (24, 68), (24, 90)), F(L, "g", 5, (64, 68), (64, 90)), F(C, "b", 7.5, 16, 52), F(L, "b", 14, (32, 56), (50, 56)), lyingcurl, F(L, "b", 7, (31, 58), (24, 68), (34, 74)))
def seatedcurl():
    a = polar((63, 62), 25.6, 120.6, 8); side((39, 61), (63, 62), a, (36, 33), (38, 15), (44, 48), (50, 60), "thigh", toe=plus(a, v((8, 5), (2, -9))), mid=F(C, "e", 6, *plus(a, v((-8, -2), (-3, 8)))))
d(seat, F(L, "e", 7, (54, 50), (64, 50)), seatedcurl)
def nordic():
    r = lambda *p: turn(p, (41, 84), v(0, -26))
    L("m", 11, (41, 82), r(53, 62)); L("b", 14, r(54, 59), r(68, 36)); C("b", 7.5, *r(76, 20)); L("b", 7, r(68, 38), r(72, 54), r(84, 52))
d(floor, F(C, "e", 6, 17, 78), F(L, "b", 8, (40, 86), (16, 88)), nordic, lo=-.6)
def morning():
    s = v((59, 40), (47, 17)); plate(*plus(s, (-7, -7))); side(v((34, 47), (45, 44)), (46, 66), (44, 88), s, v((73, 34), (52, 1)), plus(s, (-1, 14)), plus(s, (-5, -4)), "thigh")
d(morning)
# 83-87 glutes
d(F(L, "g", 7, (8, 76), (30, 76)), F(L, "g", 5, (12, 78), (12, 91)), F(L, "g", 5, (27, 78), (27, 91)), F(bridge, True))
d(floor, F(bridge, False))
def hips(outside):
    a, b = ((20, 71), (36, 71)) if outside else ((33, 70), (20, 71)); k = v(a, b); pads(); front((30, 50), (34, 62), hl="glute", legs=(k, plus(k, (-1, 20))))
    for x in (k[0] - 9 if outside else k[0] + 8, 109 - k[0] if outside else 92 - k[0]): L("e", 7, (x, 62), (x, 80))
d(F(hips, True))
d(F(hips, False))
def glutekick():
    k, a = v((36, 68), (53, 71)), v((20, 78), (44, 88)); k = bend((51, 53), k, a)
    cable((90, 86), a); side((52, 52), (54, 71), (52, 89), (60, 30), (67, 14), (72, 42), (86, 42)); L("b", 10, (51, 53), k); L("b", 8, k, a, plus(a, v((-6, -4), (9, 2)))); C("m", 9, 50, 53); C("e", 4.5, a[0] + 3, a[1] - 1)
d(F(tower, 90), glutekick)
# 88-90 calves
def calfraise():
    k = v(0, 7); m = lambda x, y: (x, y + k); L("g", 4, (82, 24 + k), (56, 24 + k)); side(m(48, 50), (50, 66 + k), v((47, 81), (46, 90)), m(48, 29), m(51, 12), m(62, 40), m(66, 26), "calf", toe=(56, 88), mid=F(L, "e", 8, m(42, 22), m(56, 22)))
d(F(L, "g", 6, (52, 92), (74, 92)), F(L, "g", 4, (82, 14), (82, 98)), calfraise)
def calfseat(): k = v(0, 7); side((34, 60), (60, 58 + k), v((58, 80), (57, 88)), (36, 33), (40, 15), (46, 46), (58, 50 + k), "calf", toe=(67, 88), mid=F(L, "e", 9, (52, 49 + k), (68, 49 + k)))
d(F(seat, 30, False), F(L, "g", 6, (62, 92), (78, 92)), calfseat)
d(F(legpress, "calf", 0, 6))
# 91-99 core
def plank(): k = v(0, 1.5); L("b", 9, (50, 72 + k), (18, 82), (15, 88)); L("b", 14, (72, 67 + k * .5), (48, 72 + k)); L("m", 8.5, (62, 73 + k), (48, 76 + k)); C("b", 7.5, 86, 60 + k * .5); L("b", 7, (71, 69), (70, 87), (84, 88))
d(floor, plank, ms=4200)
def sideplank(): k = v(0, 9); L("b", 9, (50, 66 + k), (16, 86), (12, 80)); L("b", 14, (70, 54), (50, 66 + k)); L("m", 9, (63, 62 + k * .3), (51, 69 + k)); C("b", 7.5, 83, 44); L("b", 7, (70, 56), (73, 86), (86, 88)); L("b", 7, (68, 52), (63, 36), (59, 20))
d(floor, sideplank)
def crunch(): s = v((29, 66), (24, 79)); L("b", 14, s, (48, 82)); L("m", 8.5, plus(s, (9, 3)), (48, 77)); C("b", 7.5, *plus(s, v((-9, -16), (-15, -6)))); L("b", 7, plus(s, (1, -1)), plus(s, v((9, -16), (1, -20))), plus(s, v((-4, -20), (-12, -14))))
d(floor, F(L, "b", 8, (68, 60), (76, 86), (86, 87)), F(L, "b", 11, (50, 82), (68, 60)), crunch)
def cablecrunch():
    s = v((52, 46), (43, 37)); h = v((66, 34), (60, 22)); e = bend(plus(s, (2, -1)), v((66, 40), (56, 36)), h)
    cable((90, 8), h); L("b", 8, (44, 85), (22, 87)); L("b", 11, (30, 62), (45, 84)); L("b", 14, s, (32, 60)); L("m", 8.5, plus(s, (-2, 7)), (39, 62)); C("b", 7.5, *plus(s, v((13, 6), (9, -13)))); L("b", 7, plus(s, (2, -1)), e, h); L("e", 5, plus(h, (-4, -4)), plus(h, (4, 3)))
d(F(tower, 90), cablecrunch)
def legraise(): r = lambda *p: turn(p, (45, 62), v(0, 82)); L("b", 9, (45, 62), r(68, 58)); L("b", 8, r(68, 58), r(88, 52), r(90, 45))
d(F(L, "e", 5, (20, 10), (70, 10)), legraise, F(L, "b", 14, (43, 38), (43, 61)), F(L, "m", 8.5, (47, 46), (47, 60)), F(C, "b", 7.5, 53, 25), F(L, "b", 7, (43, 36), (42, 24), (43, 11)))
def abwheel():
    s, h, w = v((56, 56), (45, 47)), v((30, 66), (24, 61)), v((87, 82), (62, 82)); e = bend(plus(s, (1, 1)), v((72, 68), (54, 64)), plus(w, (-1, -2)))
    O("e", 8, 5, *w); L("b", 8, (26, 86), (8, 87)); L("b", 11, h, (27, 84)); L("b", 14, plus(h, (2, -4)), s); L("m", 8.5, plus(h, (8, 0)), plus(s, (-4, 6))); C("b", 7.5, *plus(s, (12, -9))); L("b", 7, plus(s, (1, 1)), e, plus(w, (-1, -2)))
d(floor, abwheel)
def twist(): h = v((55, 48), (40, 66)); e = bend((32, 49), v((44, 60), (28, 62)), h); L("b", 14, (30, 48), (42, 78)); L("m", 8.5, (38, 60), (45, 75)); C("b", 7.5, 27, 30); L("b", 7, (32, 49), e, h); plate(h[0] + 5, h[1] - 2, 9)
d(floor, F(L, "b", 8, (68, 60), (86, 74), (92, 68)), F(L, "b", 11, (44, 80), (67, 61)), twist)
def pallof(): h = v((47, 44), (24, 47)); g = plus(h, v((4, 0), (0, 0))); cable((92, 44), g); front(v((30, 50), (18, 52)), h, v((70, 50), (52, 58)), v((53, 44), (28, 47)), hl="core"); C("e", 5.5, *g)
d(F(L, "g", 5, (92, 10), (92, 92)), pallof)
def deadbug():
    L("b", 9, (50, 80), v((70, 74), (56, 58)), v((90, 68), (76, 56))); L("f", 9, (50, 78), v((56, 58), (70, 74))); L("f", 8, v((56, 58), (70, 74)), v((76, 56), (90, 68)))
    L("b", 14, (26, 82), (48, 81)); L("m", 8.5, (34, 78), (47, 77)); C("b", 7.5, 11, 79); a = lambda r: polar((27, 79), r, -88, -165); L("b", 7, (27, 79), a(17), a(33))
d(floor, deadbug)
# 100-105 full body
def clean(): s = v((48, 34), (57, 41)); h = v((58, 32), (60, 70)); side(v((40, 58), (36, 57)), (62, 66), (51, 87), s, v((54, 17), (69, 30)), v((64, 42), (62, 55)), h, "thigh torso", mid=F(plate, h[0] + v(2, 0), h[1]))
d(clean)
def jerk(): h = v((50, 12), (57, 38)); side((48, 60), (66, 68), (64, 88), (49, 38), (54, 24), v((52, 24), (62, 50)), h, "thigh shoulder", back=((36, 76), (20, 86)), mid=F(plate, h[0], h[1] + 1, 12))
d(jerk)
def snatch(): s = v((47, 42), (49, 13)); side(v((38, 66), (48, 39)), (63, 66), (50, 87), s, plus(s, v((11, -10), (6, -14))), plus(s, (0, -15)), plus(s, (-1, -28)), "thigh shoulder", mid=F(plate, *plus(s, (-1, -28)), 12))
d(snatch)
def swing(): h = v((78, 46), (42, 66)); side(v((36, 54), (33, 52)), (52, 68), (47, 88), v((48, 32), (57, 40)), v((58, 18), (70, 32)), v((64, 42), (52, 56)), h, "thigh glute", mid=F(kettle, h[0] + v(4, -5), h[1] - v(0, 1)))
d(swing)
def thruster(): y = v(40, 48); h = (28, v(11, 44)); longbar(h[1] - 1, 8, 92, 8); front(v((24, 28), (18, 58)), h, hl="shoulder quads", head=(50, y - 14), y=y, legs="squat")
d(thruster)
def burpee():
    k = v(0, 12); m = lambda x, y: (x, y + k); a = v((28, 20), (24, 44)); h = v((24, 7), (26, 60))
    for x, y in ((34, 78), (50, 80), (66, 78)): L("g", 3, (x, y + v(0, 6)), (x, y + 8))
    for p, q, r, s in ((45, 38, 42, 39), (55, 62, 58, 61)): L("b", 9, m(p, 54), m(q, 66), m(r, 74)); L("m", 9.5, m(p, 54), m(s, 64))
    G("b", m(41, 32), m(59, 32), m(56, 50), m(44, 50)); C("b", 7.5, *m(50, 17)); a = bend(m(37, 32), a, h); L("b", 7, m(37, 32), a, h); L("b", 7, m(63, 32), mir(a), mir(h))
d(floor, burpee, ms=1500)
# 106-117 cardio
mill = [F(L, "e", 6, (8, 92), (90, 88)), F(L, "e", 4, (82, 88), (90, 40), (78, 38))]
d(*mill, F(striding, -4, 1), turns=850, still=still(*mill, F(run, -4, 4)))
d(rushing, F(striding, 2, 2), turns=850, still=still(speed, run))
d(F(striding, 2, 2, 24, 30, (2, -23), False, 30), turns=1250, still=still(lambda: side((48, 53), (60, 69), (62, 88), (50, 30), (53, 13), (40, 40), (38, 54), "thigh", back=((40, 70), (26, 84), (32, 91))), F(L, "f", 6, (52, 32), (62, 42), (72, 40))))
def bike(static, moving=True):
    c = (44, 76); a = 2 * math.pi * now + math.pi / 2; near, far = polar(c, 9, math.degrees(a)), polar(c, 9, math.degrees(a) + 180)
    if static: L("g", 5, (18, 92), (82, 92)); L("g", 5, (34, 90), (44, 54)); O("e", 15, 5, 70, 74); L("e", 4, (40, 72), (70, 74), (72, 40))
    else:
        for x in (22, 78): O("e", 15, 4, x, 76)
        L("e", 4, (22, 76), (44, 76), (36, 54), (66, 52), (44, 76)); L("e", 4, (78, 76), (66, 46), (74, 42))
    if moving:
        w = (70, 74) if static else (78, 76)
        for q in ((w,) if static else (w, (22, 76))): L("g", 1.6, polar(q, 12, now * 360), polar(q, 12, now * 360 + 180)); L("g", 1.6, polar(q, 12, now * 360 + 90), polar(q, 12, now * 360 + 270))
    L("e", 5, (28, 51), (42, 51))
    if not moving: return side((37, 45), (56, 56), (48, 76), (52, 22), (61, 9), (62, 34), (73, 40), "thigh")
    hip = (37, 45)
    for foot, colour, w in ((far, "f", 0), (near, "b", 1)):
        n = plus(foot, (-3, -5)); k = joint(hip, n, 21.5, 21.5, (70, 50)); L("e" if w else "g", 3.5, c, foot); L(colour, 8 if w else 7.5, k, n, plus(n, (9, 2))); L("m" if w else "f", 11 if w else 9, hip, k)
    L("b", 14, (52, 22), hip); C("b", 7.5, 61, 9); L("b", 7, (52, 22), (62, 34), (73, 40))
d(F(bike, False), turns=1100, still=still(F(bike, False, False)))
d(F(bike, True), turns=1100, still=still(F(bike, True, False)))
def elliptical(moving=True):
    L("e", 5, (14, 90), (86, 90)); O("e", 10, 5, 80, 76)
    if not moving: L("e", 4, (24, 82), (76, 74)); L("g", 4, (64, 88), (76, 24)); return side((46, 50), (58, 62), (56, 78), (48, 27), (52, 10), (60, 40), (74, 34), "thigh", back=((38, 66), (28, 80)))
    a = 2 * math.pi * now; hip = (46, 48 + math.cos(2 * a)); sho = (48, hip[1] - 23); feet = [(43 + 15 * math.cos(p), 80 + 5 * math.sin(p)) for p in (a + math.pi, a)]
    for foot, p, colour, w in ((feet[0], a + math.pi, "f", 0), (feet[1], a, "b", 1)):
        L("e" if w else "g", 4, plus(foot, (-6, 5)), polar((80, 76), 7, math.degrees(p))); top = (72 - 7 * math.cos(p), 30); L("g", 4, (66, 88), top)
        k = joint(hip, foot, 18, 17, (70, 62)); L(colour, 8 if w else 7.5, k, foot, plus(foot, (10, 1))); L("m" if w else "f", 11 if w else 9, hip, k)
        if w: L("b", 14, sho, hip); C("b", 7.5, 52, sho[1] - 17)
        hand = plus(top, (-1, 5)); L(colour, 7 if w else 6, sho, joint(sho, hand, 16, 16, (58, 60)), hand)
d(elliptical, turns=1500, still=still(F(elliptical, False)))
def rower():
    hip = v((34, 66), (25, 66)); h = v((54, 54), (33, 55)); cable((84, 60), plus(h, (3, 0))); L("g", 6, plus(hip, (-10, 10)), plus(hip, (8, 10)))
    side(hip, (54, 56), (70, 74), v((32, 40), (17, 42)), v((35, 23), (14, 25)), v((34, 56), (12, 62)), h, "back thigh", toe=(76, 66), mid=F(L, "e", 5, plus(h, (3, -7)), plus(h, (3, 7))))
d(F(L, "e", 5, (4, 84), (84, 84)), F(O, "e", 10, 5, 84, 66), rower, lo=-.6)
def stairs(moving=True):
    G("g", (22, 92), (22, 88), (43, 88), (43, 76), (64, 76), (64, 65), (83, 65), (83, 92)); L("e", 4, (79, 60), (79, 33), (68, 33))
    if not moving: L("m", 11, (45, 49), (41, 63)); L("b", 8, (41, 64), (31, 79), (39, 80)); L("b", 14, (52, 27), (46, 48)); L("m", 11, (46, 49), (62, 51)); L("b", 8, (62, 51), (55, 67), (63, 68)); C("b", 7.5, 57, 12); L("b", 6.5, (52, 28), (56, 41), (70, 34)); return
    p = 2 * math.pi * now; hip = (46, 48 - 1.5 * math.cos(2 * p))
    def step(ph): return (43 - 12 * math.cos(ph), 73 + 6 * math.cos(ph) - 6 * max(0, math.sin(ph)))
    for ph, c, t in ((p + math.pi, "f", "f"), (p, "b", "m")):
        n = step(ph); k = joint(hip, n, 16.2, 17.5, (80, 50)); L(c, 8, k, n, plus(n, (8, 1))); L(t, 11 if t == "m" else 9.5, hip, k)
    s = plus(hip, (6, -21)); L("b", 14, s, hip); C("b", 7.5, *plus(s, (5, -15))); L("b", 6.5, s, joint(s, (70, 34), 14, 15, (56, 60)), (70, 34))
d(stairs, turns=1700, still=still(F(stairs, False)))
def rope():
    a = 2 * math.pi * now; k = math.cos(a); up = -5 * max(0, k - .5) * 2; m = lambda x, y: (x, y + up)
    L("e", 3, *[(50 + (x - 50) * (1 if i in (0, 6) else 1), 56 + up * .5 + (y - 56) * k * (1 if k > 0 else 1.35)) for i, (x, y) in enumerate(((22, 56), (8, 74), (24, 94), (50, 97), (76, 94), (92, 74), (78, 56)))])
    front(m(27, 48), m(22, 57), hl="calf", legs=(m(43, 71), (42, 91 + up)), head=m(50, 12), y=28 + up)
d(rope, turns=800)
def swim(moving=True):
    w = 24 * now if moving else 0
    for y, a in ((74, 0), (88, 8)): L("g", 4, *[(a - 20 + 12 * i - w, y - (5 if i % 2 else 0)) for i in range(12)][2:12 if moving else 10])
    a = 360 * now if moving else 0; kick = 4 * math.sin(4 * math.pi * now) if moving else 0
    L("f", 8, (38, 58), (10, 62 - kick)); L("b", 9, (38, 58), (10, 62 + kick)); L("b", 14, (62, 52), (38, 57)); L("m", 10, (60, 50), (46, 53)); C("b", 7.5, 77, 50)
    s = (62, 50); h = polar(s, 27, a - 34); L("b", 7, s, joint(s, h, 20, 21, polar(s, 20, a - 90)) if moving else (66, 30), h if moving else (86, 34))
d(swim, turns=2400, still=still(F(swim, False)))
def jack():
    front(v((22, 26), (22, 46)), v((34, 10), (20, 60)), hl="core", legs=(v((24, 72), (43, 79)), v((22, 92), (42, 96))), facing=True, mid=lambda: (L("g", 3.5, (6, 40), (2, 50), (6, 60)), L("g", 3.5, (94, 40), (98, 50), (94, 60))))
d(jack, ms=1300)
flag = [F(L, "e", 4, (88, 14), (88, 92)), F(G, "e", (90, 16), (90, 30), (78, 23)), F(L, "g", 4, (6, 93), (94, 93))]
d(*flag, F(striding, -6, 1), turns=850, still=still(*flag, F(run, -8, 6)))
# 118 lying crunch machine: the back stays flat; head, upper chest and arms come forward to the knees
def machinecrunch():
    hip, mid = (60, 67), (41, 68); s = v((28, 58), (23, 67)); h = v((36, 27), (7, 38)); e = bend(plus(s, (1, -2)), v((43, 43), (22, 46)), h); k = polar(hip, 25, -108, -28); n = plus(k, v((20, -2), (18, 9))); r = plus(n, (-3, -9.5))
    L("g", 6, (10, 78), (70, 78)); L("g", 5, (18, 80), (18, 93)); L("g", 5, (62, 80), (62, 93)); L("g", 4, (90, 93), r); L("g", 4, (4, 78), h); L("e", 6, plus(h, (-5, -3)), plus(h, (5, 3)))
    L("b", 14, mid, hip); L("b", 13, s, mid); L("m", 8.5, (44, 64), (57, 63.5)); L("b", 11, hip, k); L("b", 8, k, n, plus(n, (4, -8))); C("e", 6, *r); C("b", 7.5, *plus(s, v((-7, -14), (-13, -4)))); L("b", 7, plus(s, (1, -2)), e, h)
d(machinecrunch)
# 119-120 lat pulldown machines: levers, neither cable nor a bar from hand to hand
def grip(x, y): L("e", 7, (x - 5, y), (x + 5, y))
def freearms():
    """A lever for each hand, so one goes down while the other goes up."""
    a, b = v((19, 19), (18, 45)), v((82, 45), (81, 19)); L("g", 7, (32, 70), (68, 70))
    for post, pivot, h in ((3, (6, 33), a), (97, (94, 33), b)): L("g", 5, (post, 20), (post, 92)); L("g", 5, pivot, h); C("e", 6, *pivot)
    front(v((22, 38), (17, 60)), a, v((83, 60), (78, 38)), b, hl="lats", legs="sit", head=(50, 30), y=44, mid=lambda: (grip(*a), grip(*b)))
d(freearms)
def yoke():
    """Both hands move one frame, which joins them overhead; between the grips there is nothing."""
    h = v((18, 19), (18, 45)); y = h[1]; L("g", 7, (32, 70), (68, 70)); L("g", 6, (50, v(0, 0)), (50, y - 17)); L("g", 6, (h[0], y), (h[0] + 5, y - 17), (95 - h[0], y - 17), (100 - h[0], y))
    front(v((22, 38), (17, 60)), h, hl="lats", legs="sit", head=(50, 30), y=44, mid=lambda: (grip(*h), grip(100 - h[0], y)))
d(yoke)
# 121 iso-lateral row: sitting tall with a narrow grip and no chest pad, leaning back a little with the pull
def isorow():
    h, s = v((50, 47), (73, 43)), v((32, 34), (39, 33)); g = plus(h, (4, 0)); pivot = (88, 90)
    L("g", 5, pivot, g); C("e", 8, *plus(pivot, ((g[0] - pivot[0]) * .5, (g[1] - pivot[1]) * .5))); L("g", 6, (76, 74), (82, 91))
    side((39, 61), (60, 60), (70, 80), s, v((31, 16), (42, 15)), v((26, 48), (54, 50)), h, "back", mid=F(L, "e", 6, plus(g, (0, -6)), plus(g, (0, 6))), toe=(77, 72))
d(F(seat, 36, False), isorow)
# 122-140 the same movement with other equipment
def lever(c, r, a, b):
    """The arm of a machine that turns where the elbow bends."""
    p = polar(c, r, a, b); L("g", 5, c, p); C("e", 5, *c); return p
def preach(load): side((31, 61), (52, 66), (52, 88), (40, 34), (46, 17), (64, 55), polar((64, 55), 19.7, -60, 45), "upper", mid=load)
preachpad = [F(L, "e", 8, (52, 44), (70, 64)), F(L, "g", 5, (64, 60), (64, 91)), F(seat, 28, False)]
d(*preachpad, F(preach, lambda: plate(*polar((64, 55), 21, -60, 45), 11)))
def preachlever(): p = lever((66, 57), 24, -60, 45); L("e", 6, polar(p, 6, 0), polar(p, 6, 180)); L("g", 5, (66, 57), (88, 66)); L("e", 8, (88, 58), (88, 78)); L("g", 4, (88, 80), (88, 91))
d(*preachpad, F(preach, preachlever))
def armmachine(e, a, b, pad):
    def m(): L("e", 8, *pad); p = lever(e, 23, a, b); L("e", 6, polar(p, 5, v(a, b) + 90), polar(p, 5, v(a, b) - 90))
    side((37, 61), (61, 62), (62, 87), (34, 34), (38, 16), e, polar(e, 19, a, b), "upper", mid=m)
d(F(seat, 34, False), F(L, "g", 5, (56, 56), (56, 91)), F(armmachine, (57, 45), -105, 12, ((46, 52), (62, 52))))
d(F(seat, 34), F(L, "g", 5, (58, 60), (58, 91)), F(armmachine, (57, 50), 24, -108, ((46, 51), (63, 59))))
def dipmachine():
    h = v((49, 66), (51, 45)); L("g", 5, (14, 58), plus(h, (10, 0))); C("e", 6, 14, 58)
    seated(v((29, 50), (24, 46)), h, "upper", F(L, "e", 6, plus(h, (-3, 0)), plus(h, (10, 0))), sho=(37, 34))
d(F(seat, 36, False), F(L, "g", 5, (14, 58), (14, 92)), dipmachine)
def overheadcable():
    """Leaning away from a low pulley, with the rope coming up behind the back."""
    e = (64, 17); h = polar(e, 18.4, 178, 292); low = (9, 88); n = math.dist(h, low); p = lambda r: (h[0] + (low[0] - h[0]) * r / n, h[1] + (low[1] - h[1]) * r / n)
    cable(low, p(17)); L("e", 3.5, p(17), h); C("e", 4.5, *p(17))
    side((43, 56), (55, 71), (55, 89), (55, 34), (64, 19), e, h, "upper", back=((38, 72), (30, 88)), mid=F(C, "e", 5.5, *h))
d(F(L, "g", 5, (8, 40), (8, 92)), overheadcable)
def calffree(barbell):
    k = v(0, 7); m = lambda x, y: (x, y + k); e, h = (m(52, 42), m(43, 28)) if barbell else (m(49, 45), m(49, 59))
    if barbell: plate(*m(41, 26))
    side(m(48, 50), (50, 66 + k), v((47, 81), (46, 90)), m(48, 29), m(51, 12), e, h, "calf", toe=(56, 88), mid=lambda: None if barbell else bell(*m(49, 64), 8))
block = F(L, "g", 6, (52, 92), (74, 92))
d(block, F(calffree, True))
d(block, F(calffree, False))
d(F(L, "g", 3.5, (44, 2), (44, 92)), lambda: press((44, 15), (44, 31), (47, 28), (57, 42), "chest", plate, 28, 0))
d(F(curl, lambda x, y, a: dumbbell(x + 1, y - 1, a + 89, 8), "fore", -5, -28, 78, 19.2), lo=-.2)
def legpressseated():
    a = v((79, 58), (64, 58)); L("g", 5, (54, 91), (94, 91)); L("g", 5, plus(a, (9, 6)), (a[0] + 9, 91)); L("e", 7, plus(a, (9, -16)), plus(a, (9, 10)))
    side((35, 63), v((58, 52), (54, 36)), a, (25, 36), (24, 18), (32, 52), (42, 64), "thigh", toe=plus(a, (3, -10)))
d(F(L, "g", 6, (28, 74), (46, 74)), F(L, "g", 5, (36, 76), (36, 91)), F(L, "g", 6, (22, 70), (11, 30)), legpressseated)
d(F(seat, 26, False), lambda: side((30, 61), (56, 61), (57, 87), (34, 34), (38, 16), (40, 53), (62, 53), "fore", mid=F(bell, *polar((61, 53), 7, -23, 60), 7)))
def cablefly():
    h = v((8, 33), (45, 41)); cable((95, 8), h); cable((5, 8), mir(h)); front(v((21, 37), (27, 48)), h, hl="shoulder", mid=lambda: (C("e", 4.5, *h), C("e", 4.5, *mir(h))))
d(cablefly)
def inclinemachine():
    h = v((68, 27), (52, 38)); L("g", 5, (88, 90), plus(h, (2, 2))); C("e", 7, *v((80, 64), (74, 70)))
    side((41, 62), (64, 62), (65, 86), (32, 36), (30, 18), v((50, 36), (42, 52)), h, "chest", mid=F(L, "e", 6, plus(h, (-3, -5)), plus(h, (5, 5))))
d(F(L, "g", 6, (34, 73), (58, 73)), F(L, "g", 5, (46, 75), (46, 91)), F(L, "g", 6, (30, 70), (18, 30)), inclinemachine)
def lyingraise(): a = lambda r: polar((50, 81), r, -82, -7); L("b", 11, (50, 81), a(23)); L("b", 8, a(23), a(42), plus(a(42), polar((0, 0), 7, v(-20, 60) - 70)))
d(floor, F(L, "b", 14, (26, 82), (49, 81)), F(L, "m", 8.5, (35, 78), (48, 77)), F(C, "b", 7.5, 11, 79), lyingraise, F(L, "b", 7, (27, 82), (38, 87), (52, 88)))
def isolegs():
    """A plate for each foot, pushed almost level and a little upwards, one leg at a time."""
    near, far = v((78, 53), (62, 60)), v((62, 56), (78, 49))
    def plateof(a, c, x):
        p = plus(a, (8, -3)); L("g", 5, p, (x, 88)); C("e", 7, (p[0] + x) / 2, (p[1] + 88) / 2); L(c, 6, plus(p, (-2, -11)), plus(p, (2, 10)))
    plateof(far, "g", 96)
    side((35, 65), v((58, 52), (54, 38)), near, (25, 38), (24, 20), (32, 54), (42, 66), "thigh", toe=plus(near, (2, -10)), back=(v((54, 36), (58, 48)), far, plus(far, (2, -10))), mid=F(plateof, near, "e", 92))
d(F(L, "g", 6, (28, 76), (46, 76)), F(L, "g", 5, (36, 78), (36, 91)), F(L, "g", 6, (22, 72), (11, 32)), F(L, "g", 5, (54, 91), (98, 91)), isolegs)
def verticalcrunch():
    """Upright, held by the forearms with the back on the pad, bringing the knees up to the chest."""
    hip = v((44, 55), (47, 54)); ankle = v((45, 87), (67, 56)); sho = (42, 27)
    L("e", 6, (40, 47), (64, 45)); L("e", 6, (64, 45), (64, 34)); L("b", 7, sho, (43, 41), (61, 39))
    side(hip, v((51, 70), (64, 39)), ankle, sho, v((44, 10), (48, 11)), sho, sho, "", toe=plus(ankle, v((8, 1), (8, 5))))
    L("m", 9, v((45, 36), (46, 36)), v((47, 53), (49, 51)))
d(F(L, "g", 5, (26, 8), (26, 92)), F(L, "g", 5, (16, 92), (56, 92)), F(L, "e", 7, (31, 20), (31, 56)), F(L, "g", 4, (28, 50), (42, 47)), verticalcrunch)
def pullover():
    s = (36, 59); h = polar(s, 37, v(-80, -168)); side((60, 61), (76, 60), (77, 87), s, (21, 57), polar(s, 19, v(-72, -160)), h, "back", mid=F(bell, *h, 8))
d(F(L, "g", 6, (16, 71), (62, 71)), F(L, "g", 5, (24, 74), (24, 91)), F(L, "g", 5, (54, 74), (54, 91)), pullover)
def wristroller():
    h = (81, 35); L("g", 2.4, h, (81, v(82, 50))); plate(81, v(84, 52), 9); C("e", 5, *h)
    standing((64, 38), h, "fore")
d(wristroller)


NAMES = [l.split("|")[0] for l in open(os.path.join(os.path.dirname(__file__), "../app/src/main/java/app/gymtracker/data/Seed.kt"), encoding="utf8").read().split('"""')[1].strip().split("\n")]
assert len(D) == len(NAMES), (len(D), len(NAMES))
def drawn(f, t):
    global now
    now = t; out.clear(); joints[0] = 0; f(); return list(out)
STILL, MOTION = [], []
for f, lo, alone, turns, ms in D:
    lengths.clear(); first = drawn(alone or f, 0); STILL.append(first)
    if alone: lengths.clear(); drawn(f, 0)
    n = 16 if turns else 8
    MOTION.append((f"c{turns}" if turns else f"p{ms}", [drawn(f, i / n if turns else lo + (1 - lo) * i / n) for i in range(n if turns else n + 1)]))

num = lambda x: f"{round(x, 1):g}"
def text(item):
    k, c, w, p = item
    size = "/".join(map(num, w)) if isinstance(w, tuple) else num(w)
    return f"{k}{c} {size} " + " ".join(f"{num(x)},{num(y)}" for x, y in p)
moves = lambda frame: " ".join(f"{num(x)},{num(y)}" for item in frame for x, y in item[3])
assets = os.path.join(os.path.dirname(__file__), "../app/src/main/assets/")
open(assets + "exercise-icons.txt", "w", encoding="utf8", newline="\n").write("\n".join(";".join(map(text, icon)) for icon in STILL) + "\n")
open(assets + "exercise-motion.txt", "w", encoding="utf8", newline="\n").write("\n".join(k + "|" + ";".join(map(text, frames[0])) + "|" + "|".join(map(moves, frames[1:])) for k, frames in MOTION) + "\n")

if len(sys.argv) > 1:
    light = dict(b="#8FA3B8", f="#BCC9D6", m="#FF6B4A", e="#33455A", g="#A9B8C8", h="#DCE4EC")
    def svg(icon, s, box="0 0 100 100"):
        r = ""
        for k, c, w, p in icon:
            pts = " ".join(f"{x:.1f},{y:.1f}" for x, y in p); x, y = p[0]
            if k == "L": r += f'<polyline points="{pts}" fill="none" stroke="{light[c]}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"/>'
            elif k == "C": r += f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{w}" fill="{light[c]}"/>'
            elif k == "O": r += f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{w[0]}" fill="none" stroke="{light[c]}" stroke-width="{w[1]}"/>'
            else: r += f'<polygon points="{pts}" fill="{light[c]}" stroke="{light[c]}" stroke-width="{w}" stroke-linejoin="round"/>'
        return f'<svg width="{s}" height="{s}" viewBox="{box}">{r}</svg>'
    page = '<meta charset=utf8><body style="font:11px sans-serif;margin:8px;display:flex;flex-wrap:wrap;gap:6px;width:1290px">'
    for i, (k, frames) in enumerate(MOTION):
        picks = [frames[j] for j in ((0, 4, 8, 12) if k[0] == "c" else (0, 4, 8))]
        page += f'<div style="width:{len(picks) * 82}px;height:104px;background:#E3F2FE;border-radius:14px">' + "".join(svg(x, 80, "-8 -18 116 116") for x in [*picks]) + f"<br>&nbsp;{i + 1} {NAMES[i][:36]}</div>"
    open(sys.argv[1], "w", encoding="utf8").write(page)
