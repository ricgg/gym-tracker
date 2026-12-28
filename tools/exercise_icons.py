"""Draws the catalogue's exercise icons.

    python tools/exercise_icons.py [preview.html]

Writes app/src/main/assets/exercise-icons.txt, one line per exercise in the order of Seed.kt, and
optionally a page to look at them all. A drawing is a list of strokes on a 100 x 100 square:
L line, C disc, O ring, G rounded shape; colours: b body, f far limb, m muscle, e equipment,
g lighter equipment, h the light centre of a plate.
"""
import math
import os
import sys

out = []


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


def side(hip, knee, ankle, sho, head, elbow, hand, hl="", foot=1, mid=lambda: None, back=None, toe=None, arm=True):
    """A figure from the side. hl: thigh torso back chest core glute shoulder upper fore calf."""
    c = lambda k: "m" if k in hl.split() else "b"
    if back: L("f", 9, hip, back[0]); L("f", 7.5, back[0], back[1], back[2] if len(back) > 2 else (back[1][0] + 9 * foot, back[1][1] + 1))
    L("b", 8, knee, ankle, toe or (ankle[0] + 10 * foot, ankle[1] + 1))
    if "calf" in hl: L("m", 9, (knee[0] * .8 + ankle[0] * .2, knee[1] * .8 + ankle[1] * .2), (knee[0] * .35 + ankle[0] * .65, knee[1] * .35 + ankle[1] * .65))
    L("b", 14, sho, hip); L(c("thigh"), 11, hip, knee)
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
    if arm:
        L("b", 7, sho, elbow, hand)
        if "upper" in hl: L("m", 8.5, sho, elbow)
        if "fore" in hl: L("m", 8, elbow, hand)
        if "shoulder" in hl: C("m", 7.5, *sho)


def front(el, ha, er=None, hr=None, hl="", legs="stand", head=(50, 17), y=34, mid=lambda: None):
    """A figure from the front (or back). Arms are given for the left side and mirrored unless both are."""
    mir = lambda p: (100 - p[0], p[1])
    er, hr = er or mir(el), hr or mir(ha)
    kn = {"stand": ((42, 78), (41, 92)), "wide": ((24, 72), (22, 92)), "sit": ((31, 70), (31, 91)), "squat": ((27, 66), (33, 90)), "hang": ((43, 80), (48, 93)), "open": ((20, 71), (18, 91)), "bent": ((42, 76), (46, 80)), "closed": ((43, 71), (42, 91))}[legs]
    hy = y + 28
    for k, a, x in ((kn[0], kn[1], 45), (mir(kn[0]), mir(kn[1]), 55)):
        L("b", 8, k, a); L("m" if "quads" in hl else "b", 10, (x, hy), k)
        if "calf" in hl: L("m", 8.5, k, (k[0], k[1] + 8))
    G("b", (40, y), (60, y), (56, y + 25), (44, y + 25))
    if "lats" in hl: G("m", (38, y + 1), (47, y + 3), (47, y + 18), (44, y + 18)); G("m", (62, y + 1), (53, y + 3), (53, y + 18), (56, y + 18))
    if "chest" in hl: G("m", (40, y + 2), (46, y + 2), (46, y + 8), (42, y + 7)); G("m", (60, y + 2), (54, y + 2), (54, y + 8), (58, y + 7))
    if "traps" in hl: G("m", (50, y - 8), (38, y), (62, y))
    if "core" in hl: G("m", (45, y + 13), (55, y + 13), (54, y + 25), (46, y + 25))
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
    px, py = 62, 57
    def r(x, y): t = math.radians(angle); return (px + (x - px) * math.cos(t) - (y - py) * math.sin(t), py + (x - px) * math.sin(t) + (y - py) * math.cos(t))
    L("g", 6, r(14, 67), (68, 67) if angle else (70, 67)); L("g", 5, (60, 70), (60, 89)); a = r(26, 70); L("g", 5, a, (a[0], 89))
    L("b", 8, (79, 60), (80, 87), (90, 88)); L("b", 11, (62, 57), (79, 59)); L("b", 14, r(34, 57), (61, 57))
    if "chest" in hl: L("m", 9, r(34, 53), r(47, 53.5))
    C("b", 7.5, *r(19, 56)); s = r(34, 54); mid(); L("b", 7, s, elbow, hand)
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
def squat(elbow, hand, hl="thigh", mid=lambda: None, before=lambda: None):
    before(); side((37, 61), (63, 63), (49, 86), (50, 35), (57, 19), elbow, hand, hl, mid=mid, back=((59, 66), (45, 86)))
def run(dx=0, dy=0, hl=True):
    p = lambda *q: [(x + dx, y + dy) for x, y in q]
    L("f", 6.5, *p((53, 28), (66, 38), (76, 28))); L("m", 10.5, *p((46, 51), (37, 68))); L("b", 8, *p((37, 68), (19, 69), (15, 62)))
    L("b", 14, *p((55, 29), (47, 50))); L("m", 11, *p((47, 51), (65, 59))); L("b", 8, *p((65, 59), (63, 78), (73, 80)))
    C("b", 7.5, 61 + dx, 13 + dy); L("b", 6.5, *p((53, 29), (39, 37), (43, 51)))
def speed(): [L("g", 3, (a, y), (b, y)) for a, b, y in ((8, 24, 30), (5, 18, 42), (10, 22, 54))]
def hang(hl, wide=True, pad=False):
    L("e", 5, (10, 12), (90, 12))
    if pad: L("g", 7, (32, 84), (68, 84)); L("g", 4, (76, 20), (76, 92)); L("g", 4, (66, 84), (76, 84))
    e, h = ((23, 29), (28, 13)) if wide else ((33, 27), (41, 13))
    front(e, h, hl=hl, legs="bent" if pad else "hang", head=(50, 25), y=40)
def legpress(hl):
    L("g", 7, (12, 52), (26, 80), (48, 84)); L("e", 6, (66, 14), (90, 38)); L("g", 4, (40, 90), (92, 42))
    side((38, 72), (52, 46), (72, 30), (22, 56), (16, 40), (30, 70), (42, 78), hl, toe=(80, 24))
    if "calf" in hl: L("m", 9, (57, 42), (66, 35))
def cardio_floor(): L("g", 4, (8, 93), (92, 93))


D = []
def add(f): out.clear(); f(); D.append(list(out))
def d(*steps): add(lambda: [s() for s in steps])
F = lambda f, *a, **k: (lambda: f(*a, **k))

# 1-15 chest
d(F(lying, (41, 39), (35, 24), "chest", F(plate, 35, 22)))
d(F(lying, (41, 39), (35, 26), "chest", F(bell, 35, 21, 8.5)))
d(F(lying, (47, 28), (43, 15), "chest", F(plate, 43, 15), 28))
d(F(lying, (47, 28), (43, 15), "chest", F(bell, 43, 12, 8.5), 28))
d(F(lying, (43, 46), (38, 30), "chest", F(plate, 38, 28), -14))
d(seat, F(L, "g", 5, (84, 18), (84, 91)), F(L, "g", 4, (84, 44), (68, 44)), F(seated, (50, 48), (67, 41), "chest", F(L, "e", 5, (68, 32), (68, 50))))
d(F(lying, (41, 39), (35, 24), "chest", F(plate, 35, 22), 0, True))
d(F(L, "g", 8, (50, 30), (50, 66)), F(front, (20, 40), (9, 26), hl="chest", legs="sit", mid=lambda: (bell(8, 22), bell(92, 22))))
d(F(L, "g", 34, (50, 48), (50, 60)), F(front, (20, 32), (13, 15), hl="chest", legs="sit", mid=lambda: (bell(13, 11), bell(87, 11))))
d(F(L, "g", 34, (50, 48), (50, 60)), F(front, (19, 40), (20, 19), hl="chest", legs="sit", mid=lambda: (L("e", 7, (13, 16), (13, 40)), L("e", 7, (87, 16), (87, 40)))))
d(F(cable, (5, 6), (42, 60)), F(cable, (95, 6), (58, 60)), F(front, (25, 48), (43, 61), hl="chest"))
d(F(cable, (5, 92), (42, 27)), F(cable, (95, 92), (58, 27)), F(front, (27, 44), (43, 27), hl="chest", head=(50, 14)))
d(cardio_floor, F(L, "b", 9, (50, 66), (18, 82), (15, 88)), F(L, "b", 14, (72, 57), (48, 67)), F(L, "m", 8.5, (70, 61), (60, 65)), F(C, "b", 7.5, 85, 50), F(L, "b", 7, (71, 59), (72, 74), (72, 88)))
d(F(L, "e", 5, (14, 58), (32, 58)), F(L, "e", 5, (68, 58), (86, 58)), F(L, "g", 4, (18, 60), (18, 92)), F(L, "g", 4, (82, 60), (82, 92)), F(front, (24, 42), (28, 57), hl="chest", legs="bent", head=(50, 13), y=30))
d(F(L, "e", 5, (14, 58), (32, 58)), F(L, "e", 5, (68, 58), (86, 58)), F(L, "g", 4, (18, 60), (18, 92)), F(L, "g", 4, (82, 60), (82, 92)), F(L, "e", 7, (34, 84), (66, 84)), F(front, (24, 42), (28, 57), hl="chest", legs="bent", head=(50, 13), y=30))
# 16-34 back
d(F(hang, "lats"))
d(F(hang, "lats upper", False))
d(F(hang, "lats", True, True))
d(F(cable, (50, 4), (50, 18)), F(L, "g", 7, (32, 70), (68, 70)), F(front, (22, 38), (17, 20), hl="lats", legs="sit", head=(50, 30), y=44, mid=F(L, "e", 5, (8, 24), (18, 18), (82, 18), (92, 24))))
d(F(cable, (50, 4), (50, 16)), F(L, "g", 7, (32, 70), (68, 70)), F(front, (27, 36), (44, 20), hl="lats", legs="sit", head=(50, 31), y=44, mid=F(L, "e", 6, (42, 18), (58, 18))))
d(F(tower, 90), F(cable, (90, 8), (72, 46)), F(standing, (64, 38), (76, 48), "back", F(L, "e", 6, (72, 42), (82, 53)), x=-10))
d(F(hinge, (47, 34), (54, 55), "back", F(plate, 55, 60)))
d(F(hinge, (62, 58), (62, 74), "back", F(plate, 62, 78), True))
d(F(L, "g", 6, (52, 66), (92, 66)), F(L, "g", 5, (60, 68), (60, 90)), F(L, "g", 5, (86, 68), (86, 90)), F(L, "f", 7, (64, 38), (76, 50), (78, 62)), F(side, (36, 47), (38, 68), (35, 88), (64, 38), (78, 32), (48, 32), (52, 54), "back", mid=F(bell, 52, 58, 8)))
d(F(tower, 92, 40), F(cable, (92, 50), (58, 50)), F(L, "g", 6, (14, 76), (46, 76)), F(L, "g", 6, (82, 60), (86, 84)), F(side, (28, 66), (54, 60), (76, 74), (32, 38), (36, 20), (26, 54), (52, 50), "back", mid=F(L, "e", 6, (56, 44), (56, 56)), toe=(80, 66)))
d(F(seat, 36, False), F(L, "g", 5, (86, 16), (86, 91)), F(L, "g", 4, (86, 44), (60, 44)), F(seated, (28, 46), (54, 45), "back", lambda: (L("e", 8, (50, 32), (50, 54)), L("e", 5, (59, 38), (59, 52)))))
d(F(L, "e", 4, (8, 88), (80, 52)), F(hinge, (48, 38), (60, 62), "back", F(plate, 78, 54, 12)))
d(F(side, (36, 56), (57, 67), (49, 86), (57, 38), (69, 27), (60, 56), (61, 73), "torso", mid=F(plate, 61, 74)))
d(F(front, (37, 54), (40, 74), hl="lats", legs="wide", mid=F(longbar, 76, 8, 92, 13)))
d(F(L, "g", 5, (50, 78), (78, 78)), F(L, "g", 5, (64, 78), (64, 92)), F(side, (38, 52), (48, 69), (42, 89), (52, 31), (61, 17), (58, 46), (62, 62), "torso", mid=F(plate, 63, 63)))
d(F(L, "g", 7, (44, 62), (58, 50)), F(L, "g", 5, (52, 58), (62, 92)), F(L, "g", 5, (22, 92), (70, 92)), F(L, "g", 5, (22, 80), (30, 90)), F(L, "b", 9, (50, 50), (26, 82), (20, 76)), F(L, "b", 14, (50, 50), (74, 28)), F(L, "m", 11, (52, 46), (68, 32)), F(C, "b", 7.5, 84, 16), F(L, "b", 7, (73, 31), (64, 42), (76, 44)))
d(F(seat, 36, False), F(L, "e", 9, (18, 26), (22, 40)), F(L, "g", 4, (20, 40), (32, 74)), F(side, (39, 61), (63, 62), (64, 86), (30, 34), (30, 16), (44, 44), (42, 28), "back"))
d(F(front, (31, 50), (33, 64), hl="traps", mid=F(longbar, 65)))
d(F(front, (28, 50), (25, 64), hl="traps", mid=lambda: (dumbbell(23, 67, 90, 5), dumbbell(77, 67, 90, 5))))
# 35-46 shoulders
d(F(longbar, 11, 8, 92, 9), F(front, (24, 30), (27, 12), hl="shoulder", head=(50, 25), y=42, legs="closed"))
d(F(L, "g", 34, (50, 50), (50, 60)), F(front, (20, 40), (24, 20), hl="shoulder", legs="sit", mid=lambda: (dumbbell(24, 15, 0, 6), dumbbell(76, 15, 0, 6))))
d(F(L, "g", 4, (10, 91), (10, 10), (90, 10), (90, 91)), F(L, "g", 34, (50, 50), (50, 60)), F(front, (20, 42), (24, 24), hl="shoulder", legs="sit", mid=lambda: (L("e", 6, (12, 22), (30, 22)), L("e", 6, (70, 22), (88, 22)))))
d(F(front, (30, 52), (36, 31), hl="shoulder", mid=lambda: (dumbbell(34, 25, 0, 5), dumbbell(66, 25, 0, 5))))
d(F(front, (22, 35), (10, 33), hl="shoulder", mid=lambda: (bell(9, 34, 7.5), bell(91, 34, 7.5))))
d(F(L, "g", 5, (8, 40), (8, 92)), F(cable, (8, 86), (50, 74), (88, 36)), F(front, (31, 50), (36, 60), (78, 36), (90, 34), "shoulder", mid=F(L, "e", 6, (90, 29), (90, 40))))
d(F(L, "g", 34, (50, 48), (50, 60)), F(front, (19, 37), (26, 52), hl="shoulder", legs="sit", mid=lambda: (L("e", 8, (12, 31), (12, 45)), L("e", 8, (88, 31), (88, 45)))))
d(F(standing, (61, 33), (76, 31), "shoulder", F(bell, 78, 31, 8), x=-8))
d(F(L, "b", 9, (45, 62), (42, 78), (41, 92)), F(L, "b", 9, (55, 62), (58, 78), (59, 92)), F(G, "b", (40, 44), (60, 44), (56, 60), (44, 60)), F(L, "b", 7, (36, 44), (22, 40), (10, 30)), F(L, "b", 7, (64, 44), (78, 40), (90, 30)), F(C, "m", 7.5, 36, 44), F(C, "m", 7.5, 64, 44), F(C, "b", 8, 50, 50), F(bell, 9, 28), F(bell, 91, 28))
d(F(L, "g", 34, (50, 48), (50, 60)), F(front, (21, 36), (8, 36), hl="shoulder", legs="sit", mid=lambda: (L("e", 6, (8, 26), (8, 46)), L("e", 6, (92, 26), (92, 46)))))
d(F(tower, 92), F(cable, (92, 20), (60, 22)), F(standing, (32, 25), (54, 22), "shoulder", F(L, "e", 5, (54, 15), (60, 22), (54, 29)), x=-6))
d(F(front, (18, 26), (40, 40), hl="shoulder", head=(50, 15), mid=F(longbar, 41, 14, 86, 9)))
# 47-54 biceps
d(F(standing, (48, 49), (65, 38), "upper", F(plate, 66, 36, 12), x=-5))
d(F(front, (29, 52), (35, 38), hl="upper", mid=lambda: (L("e", 4, (6, 38), (28, 38), (36, 42), (44, 36), (56, 36), (64, 42), (72, 38), (94, 38)), L("e", 7, (10, 31), (10, 45)), L("e", 7, (90, 31), (90, 45)))))
d(F(standing, (48, 49), (65, 38), "upper", F(dumbbell, 66, 37, 56, 8)))
d(F(front, (28, 52), (27, 34), hl="upper", mid=lambda: (dumbbell(25, 30, 90, 7), dumbbell(75, 30, 90, 7))))
d(F(L, "g", 7, (40, 72), (14, 28)), F(L, "g", 6, (36, 74), (60, 74)), F(L, "g", 5, (48, 76), (48, 91)), F(side, (44, 63), (68, 64), (69, 87), (28, 36), (22, 18), (32, 54), (34, 72), "upper", mid=F(bell, 34, 76)))
d(F(L, "e", 8, (52, 44), (70, 64)), F(L, "g", 5, (64, 60), (64, 91)), F(seat, 28, False), F(side, (31, 61), (52, 66), (52, 88), (40, 34), (46, 17), (64, 55), (74, 38), "upper", mid=F(bell, 76, 35)))
d(F(tower, 92, 40), F(cable, (92, 86), (62, 40)), F(standing, (48, 49), (64, 38), "upper", F(L, "e", 6, (60, 32), (69, 44)), x=-6))
d(F(seat, 26, False), F(side, (30, 61), (58, 60), (60, 87), (42, 34), (52, 18), (56, 54), (62, 36), "upper", mid=F(bell, 63, 33)))
# 55-61 triceps
d(F(tower, 92), F(cable, (92, 8), (64, 54)), F(standing, (48, 49), (64, 57), "upper", F(L, "e", 6, (60, 51), (68, 63)), x=-6))
d(F(tower, 92), F(cable, (92, 8), (64, 48)), F(standing, (48, 49), (63, 60), "upper", F(L, "e", 5, (57, 64), (64, 48), (70, 64)), x=-6))
d(F(standing, (54, 12), (36, 16), "upper", F(dumbbell, 32, 18, 90, 6), x=2))
d(F(lying, (36, 33), (20, 30), "upper", F(plate, 17, 30, 10)))
d(F(lying, (45, 41), (39, 24), "upper", F(plate, 39, 22)))
d(F(hinge, (40, 38), (22, 50), "upper", F(bell, 19, 52), True))
d(F(L, "g", 7, (8, 58), (34, 58)), F(L, "g", 5, (12, 60), (12, 91)), F(L, "g", 5, (30, 60), (30, 91)), F(side, (44, 66), (66, 66), (86, 86), (41, 38), (46, 21), (26, 42), (31, 56), "upper", toe=(90, 78)))
# 62-65 forearms
d(F(seat, 26, False), F(side, (30, 61), (56, 61), (57, 87), (34, 34), (38, 16), (40, 53), (62, 53), "fore", mid=F(plate, 68, 50, 9)))
d(F(standing, (48, 49), (65, 40), "fore", F(plate, 66, 39, 11), x=-5))
d(F(side, (48, 54), (60, 70), (56, 89), (50, 31), (53, 14), (49, 48), (50, 63), "fore", back=((38, 70), (28, 86)), mid=F(dumbbell, 50, 66, 0, 11)))
d(F(L, "e", 5, (10, 10), (90, 10)), F(front, (31, 28), (32, 11), hl="fore", legs="hang", head=(50, 28), y=42))
# 66-76 quads
d(F(squat, (55, 47), (47, 34), before=F(plate, 43, 31)))
d(F(squat, (68, 40), (60, 32), before=lambda: None, mid=F(plate, 61, 32, 11)))
d(F(L, "g", 6, (22, 14), (40, 78)), F(L, "e", 7, (54, 92), (84, 80)), F(side, (42, 62), (68, 58), (64, 82), (33, 34), (34, 16), (46, 40), (40, 28), "thigh", toe=(74, 79), mid=F(L, "e", 7, (38, 26), (48, 23))))
d(F(L, "g", 4, (43, 5), (43, 92)), F(squat, (55, 47), (47, 34), before=F(plate, 43, 31)))
d(F(squat, (58, 50), (64, 38), mid=F(dumbbell, 67, 38, 90, 6)))
d(F(L, "g", 6, (6, 68), (26, 68)), F(L, "g", 5, (16, 70), (16, 91)), F(side, (44, 56), (66, 62), (62, 87), (47, 32), (50, 15), (49, 48), (50, 60), "thigh", back=((36, 80), (20, 64), (12, 62)), mid=F(bell, 51, 65)))
d(F(legpress, "thigh"))
d(F(seat), F(L, "g", 4, (56, 72), (84, 70)), F(seated, (44, 48), (50, 62), "thigh", ankle=(84, 58), toe=(87, 49), mid=F(C, "e", 6, 82, 50)))
d(F(side, (44, 56), (66, 62), (64, 87), (45, 32), (48, 15), (47, 48), (48, 60), "thigh", back=((34, 82), (16, 86), (12, 80)), mid=F(bell, 49, 65)))
d(speed, F(side, (50, 56), (74, 60), (72, 87), (51, 32), (54, 15), (53, 48), (54, 60), "thigh", back=((42, 82), (24, 86), (20, 80)), mid=F(bell, 55, 65)))
d(F(L, "g", 6, (52, 74), (88, 74), (88, 91), (52, 91), (52, 74)), F(side, (42, 48), (66, 50), (64, 70), (45, 26), (49, 10), (44, 42), (46, 54), "thigh", back=((38, 68), (32, 89)), mid=F(bell, 47, 58)))
# 77-82 hamstrings
d(F(side, (34, 47), (46, 66), (44, 88), (60, 38), (73, 30), (61, 54), (60, 66), "thigh", mid=F(plate, 60, 66, 12)))
d(F(side, (34, 47), (46, 66), (44, 88), (60, 38), (73, 30), (61, 54), (60, 66), "thigh", mid=F(dumbbell, 60, 70, 0, 8)))
d(F(L, "g", 7, (14, 66), (72, 66)), F(L, "g", 5, (24, 68), (24, 90)), F(L, "g", 5, (64, 68), (64, 90)), F(C, "b", 7.5, 16, 52), F(L, "b", 14, (32, 56), (50, 56)), F(L, "m", 11, (52, 57), (74, 58)), F(L, "b", 8, (75, 58), (76, 34), (68, 28)), F(C, "e", 6, 83, 36), F(L, "b", 7, (31, 58), (24, 68), (34, 74)))
d(F(seat), F(L, "e", 7, (54, 50), (64, 50)), F(seated, (44, 48), (50, 60), "thigh", ankle=(50, 84), toe=(58, 89), mid=F(C, "e", 6, 42, 82)))
d(cardio_floor, F(C, "e", 6, 17, 78), F(L, "b", 8, (40, 86), (16, 88)), F(L, "m", 11, (41, 82), (53, 62)), F(L, "b", 14, (54, 59), (68, 36)), F(C, "b", 7.5, 76, 20), F(L, "b", 7, (68, 38), (72, 54), (84, 52)))
d(F(plate, 52, 33), F(side, (34, 47), (46, 66), (44, 88), (59, 40), (73, 34), (58, 54), (54, 36), "thigh"))
# 83-87 glutes
def bridge(x=0, y=0): L("b", 8, (72, 48 + y), (72, 86), (83, 87)); L("b", 11, (46, 54 + y), (71, 49 + y)); L("b", 14, (24, 62 + y * 1.6), (46, 54 + y)); C("m", 9.5, 47, 55 + y); C("b", 7.5, 11, 58 + y * 2)
d(F(L, "g", 7, (8, 76), (30, 76)), F(L, "g", 5, (12, 78), (12, 91)), F(L, "g", 5, (27, 78), (27, 91)), bridge, F(plate, 47, 40), F(L, "b", 7, (25, 60), (38, 58), (46, 42)))
d(cardio_floor, F(bridge, 0, 13), F(L, "b", 7, (25, 85), (36, 88), (50, 88)))
def hipm(outside):
    L("g", 34, (50, 48), (50, 60)); front((30, 50), (34, 62), hl="glute", legs="open" if outside else "sit")
    x = 11 if outside else 40
    for a in (x, 100 - x): L("e", 7, (a, 62), (a, 80))
d(F(hipm, True))
d(F(hipm, False))
d(F(tower, 90), F(cable, (90, 86), (24, 78)), F(side, (52, 52), (54, 71), (52, 89), (60, 30), (67, 14), (72, 42), (86, 42), "", mid=lambda: None), F(L, "b", 10, (51, 53), (36, 68)), F(L, "b", 8, (36, 68), (20, 78), (14, 74)), F(C, "m", 9, 50, 53), F(C, "e", 4.5, 23, 77))
# 88-90 calves
d(F(L, "g", 6, (40, 92), (74, 92)), F(L, "g", 4, (82, 14), (82, 92)), F(L, "g", 4, (82, 24), (56, 24)), F(side, (48, 50), (50, 66), (47, 81), (48, 29), (51, 12), (62, 40), (66, 26), "calf", toe=(56, 88), mid=F(L, "e", 8, (42, 22), (56, 22))))
d(F(seat, 30, False), F(L, "g", 6, (56, 92), (76, 92)), F(side, (34, 60), (60, 58), (58, 80), (36, 33), (40, 15), (46, 46), (58, 50), "calf", toe=(67, 88), mid=F(L, "e", 9, (52, 49), (68, 49))))
d(F(legpress, "calf"))
# 91-99 core
d(cardio_floor, F(L, "b", 9, (50, 72), (18, 82), (15, 88)), F(L, "b", 14, (72, 67), (48, 72)), F(L, "m", 8.5, (62, 73), (48, 76)), F(C, "b", 7.5, 86, 60), F(L, "b", 7, (71, 69), (70, 87), (84, 88)))
d(cardio_floor, F(L, "b", 9, (50, 66), (16, 86), (12, 80)), F(L, "b", 14, (70, 54), (50, 66)), F(L, "m", 9, (63, 62), (51, 69)), F(C, "b", 7.5, 83, 44), F(L, "b", 7, (70, 56), (73, 86), (86, 88)), F(L, "b", 7, (68, 52), (63, 36), (59, 20)))
d(cardio_floor, F(L, "b", 8, (68, 60), (76, 86), (86, 87)), F(L, "b", 11, (50, 82), (68, 60)), F(L, "b", 14, (29, 66), (48, 82)), F(L, "m", 8.5, (38, 69), (48, 77)), F(C, "b", 7.5, 20, 50), F(L, "b", 7, (30, 65), (38, 50), (25, 46)))
d(F(tower, 90), F(cable, (90, 8), (66, 34)), F(L, "b", 8, (44, 85), (22, 87)), F(L, "b", 11, (30, 62), (45, 84)), F(L, "b", 14, (52, 46), (32, 60)), F(L, "m", 8.5, (50, 53), (39, 62)), F(C, "b", 7.5, 65, 52), F(L, "b", 7, (54, 45), (66, 40), (66, 34)), F(L, "e", 5, (62, 30), (70, 37)))
d(F(L, "e", 5, (20, 10), (70, 10)), F(L, "b", 9, (45, 62), (68, 58)), F(L, "b", 8, (68, 58), (88, 52), (90, 45)), F(L, "b", 14, (43, 38), (43, 61)), F(L, "m", 8.5, (47, 46), (47, 60)), F(C, "b", 7.5, 53, 25), F(L, "b", 7, (43, 36), (42, 24), (43, 11)))
d(cardio_floor, F(O, "e", 8, 5, 87, 82), F(L, "b", 8, (26, 86), (8, 87)), F(L, "b", 11, (30, 66), (27, 84)), F(L, "b", 14, (32, 62), (56, 56)), F(L, "m", 8.5, (38, 66), (52, 62)), F(C, "b", 7.5, 68, 47), F(L, "b", 7, (57, 57), (72, 68), (86, 80)))
d(cardio_floor, F(L, "b", 8, (68, 60), (86, 74), (92, 68)), F(L, "b", 11, (44, 80), (67, 61)), F(L, "b", 14, (30, 48), (42, 78)), F(L, "m", 8.5, (38, 60), (45, 75)), F(C, "b", 7.5, 27, 30), F(L, "b", 7, (32, 49), (44, 60), (55, 48)), F(plate, 60, 46, 9))
d(F(L, "g", 5, (92, 10), (92, 92)), F(cable, (92, 44), (52, 44)), F(front, (30, 50), (47, 44), hl="core", mid=lambda: None), F(C, "e", 5.5, 51, 44))
d(cardio_floor, F(L, "b", 9, (50, 80), (70, 74), (90, 68)), F(L, "f", 9, (50, 78), (56, 58)), F(L, "f", 8, (56, 58), (76, 56)), F(L, "b", 14, (26, 82), (48, 81)), F(L, "m", 8.5, (34, 78), (47, 77)), F(C, "b", 7.5, 11, 79), F(L, "b", 7, (27, 79), (28, 62), (27, 46)))
# 100-105 full body
d(F(side, (40, 58), (62, 66), (51, 87), (48, 34), (54, 17), (64, 42), (58, 32), "thigh torso", mid=F(plate, 60, 32)))
d(F(side, (48, 60), (66, 68), (64, 88), (49, 38), (54, 24), (52, 24), (50, 12), "thigh shoulder", back=((36, 76), (20, 86)), mid=F(plate, 50, 13, 12)))
d(F(side, (38, 66), (63, 66), (50, 87), (47, 42), (58, 32), (47, 27), (46, 14), "thigh shoulder", mid=F(plate, 46, 14, 12)))
d(F(side, (36, 54), (52, 68), (47, 88), (48, 32), (58, 18), (64, 42), (78, 46), "thigh glute", mid=F(kettle, 82, 46)))
d(F(longbar, 10, 8, 92, 8), F(front, (24, 28), (28, 11), hl="shoulder quads", head=(50, 26), y=40, legs="squat"))
d(F(cardio_floor), F(L, "g", 3, (34, 78), (34, 86)), F(L, "g", 3, (50, 80), (50, 88)), F(L, "g", 3, (66, 78), (66, 86)), F(L, "b", 9, (45, 54), (38, 66), (42, 74)), F(L, "b", 9, (55, 54), (62, 66), (58, 74)), F(L, "m", 9.5, (45, 54), (39, 64)), F(L, "m", 9.5, (55, 54), (61, 64)), F(G, "b", (41, 32), (59, 32), (56, 50), (44, 50)), F(C, "b", 7.5, 50, 17), F(L, "b", 7, (37, 32), (28, 20), (24, 7)), F(L, "b", 7, (63, 32), (72, 20), (76, 7)))
# 106-117 cardio
d(F(L, "e", 6, (8, 92), (90, 88)), F(L, "e", 4, (82, 88), (90, 40), (78, 38)), F(run, -4, 4))
d(speed, run)
d(F(side, (48, 53), (60, 69), (62, 88), (50, 30), (53, 13), (40, 40), (38, 54), "thigh", back=((40, 70), (26, 84), (32, 91))), F(L, "f", 6, (52, 32), (62, 42), (72, 40)))
def bike(static):
    if static: L("g", 5, (18, 92), (82, 92)); L("g", 5, (34, 90), (44, 54)); O("e", 15, 5, 70, 74); L("e", 4, (40, 72), (70, 74), (72, 40))
    else:
        for x in (22, 78): O("e", 15, 4, x, 76)
        L("e", 4, (22, 76), (44, 76), (36, 54), (66, 52), (44, 76)); L("e", 4, (78, 76), (66, 46), (74, 42))
    L("e", 5, (28, 51), (42, 51))
    side((37, 45), (56, 56), (48, 76), (52, 22), (61, 9), (62, 34), (73, 40), "thigh")
d(F(bike, False))
d(F(bike, True))
d(F(L, "e", 5, (14, 90), (86, 90)), F(O, "e", 10, 5, 80, 76), F(L, "e", 4, (24, 82), (76, 74)), F(L, "g", 4, (64, 88), (76, 24)), F(side, (46, 50), (58, 62), (56, 78), (48, 27), (52, 10), (60, 40), (74, 34), "thigh", back=((38, 66), (28, 80))))
d(F(L, "e", 5, (10, 84), (84, 84)), F(O, "e", 10, 5, 84, 66), F(cable, (84, 60), (56, 54)), F(L, "g", 6, (24, 76), (42, 76)), F(side, (34, 66), (54, 56), (70, 74), (32, 40), (35, 23), (34, 56), (54, 54), "back thigh", toe=(76, 66), mid=F(L, "e", 5, (57, 47), (57, 61))))
def stairs():
    G("g", (22, 92), (22, 88), (43, 88), (43, 76), (64, 76), (64, 65), (83, 65), (83, 92))
    L("e", 4, (79, 60), (79, 33), (68, 33)); L("m", 11, (45, 49), (41, 63)); L("b", 8, (41, 64), (31, 79), (39, 80)); L("b", 14, (52, 27), (46, 48))
    L("m", 11, (46, 49), (62, 51)); L("b", 8, (62, 51), (55, 67), (63, 68)); C("b", 7.5, 57, 12); L("b", 6.5, (52, 28), (56, 41), (70, 34))
d(stairs)
d(F(L, "e", 3, (22, 56), (8, 74), (24, 94), (50, 97), (76, 94), (92, 74), (78, 56)), F(front, (27, 48), (22, 57), hl="calf", legs="closed", head=(50, 12), y=28))
d(F(L, "g", 4, (4, 74), (16, 69), (28, 74), (40, 69), (52, 74), (64, 69), (76, 74), (88, 69), (96, 73)), F(L, "g", 4, (12, 88), (24, 83), (36, 88), (48, 83), (60, 88), (72, 83), (84, 88)), F(L, "b", 9, (38, 58), (10, 62)), F(L, "b", 14, (62, 52), (38, 57)), F(L, "m", 10, (60, 50), (46, 53)), F(C, "b", 7.5, 77, 50), F(L, "b", 7, (62, 50), (66, 30), (86, 34)))
d(F(front, (22, 26), (34, 10), hl="core", legs="wide", mid=lambda: (L("g", 3.5, (10, 40), (6, 50), (10, 60)), L("g", 3.5, (90, 40), (94, 50), (90, 60)))))
d(F(L, "e", 4, (88, 14), (88, 92)), F(G, "e", (90, 16), (90, 30), (78, 23)), F(run, -8, 6), F(L, "g", 4, (6, 93), (94, 93)))

# 118 lying crunch machine: arms back on the handles, knees to elbows
d(F(L, "g", 6, (10, 76), (66, 76)), F(L, "g", 5, (18, 78), (18, 92)), F(L, "g", 5, (58, 78), (58, 92)), F(L, "g", 4, (90, 92), (86, 60), (76, 30)), F(L, "g", 4, (10, 76), (8, 30)), F(L, "e", 6, (8, 24), (8, 36)), F(L, "b", 14, (30, 58), (55, 66)), F(L, "m", 9, (38, 58), (52, 62)), F(L, "b", 11, (56, 64), (54, 40)), F(L, "b", 8, (54, 39), (74, 38), (78, 30)), F(C, "e", 6, 70, 28), F(C, "b", 7.5, 21, 45), F(L, "b", 7, (31, 56), (40, 38), (24, 30), (10, 30)))


NAMES = [l.split("|")[0] for l in open(os.path.join(os.path.dirname(__file__), "../app/src/main/java/app/gymtracker/data/Seed.kt"), encoding="utf8").read().split('"""')[1].strip().split("\n")]
assert len(D) == len(NAMES), (len(D), len(NAMES))
num = lambda v: f"{round(v, 1):g}"
def text(item):
    k, c, w, p = item
    size = "/".join(map(num, w)) if isinstance(w, tuple) else num(w)
    return f"{k}{c} {size} " + " ".join(f"{num(x)},{num(y)}" for x, y in p)
target = os.path.join(os.path.dirname(__file__), "../app/src/main/assets/exercise-icons.txt")
open(target, "w", encoding="utf8", newline="\n").write("\n".join(";".join(map(text, icon)) for icon in D) + "\n")

if len(sys.argv) > 1:
    light = dict(b="#8FA3B8", f="#BCC9D6", m="#FF6B4A", e="#33455A", g="#A9B8C8", h="#DCE4EC")
    dark = dict(b="#8FA3B8", f="#5F748A", m="#FF6B4A", e="#DCE6F0", g="#5A6F86", h="#33455A")
    def svg(icon, s, col):
        r = ""
        for k, c, w, p in icon:
            pts = " ".join(f"{x},{y}" for x, y in p); x, y = p[0]
            if k == "L": r += f'<polyline points="{pts}" fill="none" stroke="{col[c]}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"/>'
            elif k == "C": r += f'<circle cx="{x}" cy="{y}" r="{w}" fill="{col[c]}"/>'
            elif k == "O": r += f'<circle cx="{x}" cy="{y}" r="{w[0]}" fill="none" stroke="{col[c]}" stroke-width="{w[1]}"/>'
            else: r += f'<polygon points="{pts}" fill="{col[c]}" stroke="{col[c]}" stroke-width="{w}" stroke-linejoin="round"/>'
        return f'<svg width="{s}" height="{s}" viewBox="0 0 100 100">{r}</svg>'
    page = '<meta charset=utf8><body style="font:11px sans-serif;margin:8px;display:flex;flex-wrap:wrap;gap:6px;width:1290px">'
    for i, icon in enumerate(D):
        page += f'<div style="width:100px;text-align:center"><div style="background:#E3F2FE;border-radius:20px;padding:6px 6px 2px">{svg(icon, 88, light)}</div>{i + 1} {NAMES[i][:34]}</div>'
    page += '<div style="width:100%;background:#0D1421;padding:6px">' + "".join(f'<span style="display:inline-block;background:#1D3247;border-radius:15px;padding:3px;margin:2px">{svg(i, 38, dark)}</span>' for i in D) + "</div>"
    open(sys.argv[1], "w", encoding="utf8").write(page)
