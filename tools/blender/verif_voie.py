"""verif_voie.py : refait en Python les formules de TrackRenderer (Builder) et vérifie que chaque face regarde du bon côté (entitySolid masque les faces arrière)."""
import math, numpy as np
t = np.array((0, 0, -1.)); up = np.array((0, 1., 0)); right = np.cross(t, up); O = np.zeros(3)
aire = lambda q: np.cross(q[2] - q[0], q[3] - q[1])
off = lambda p, r, u: p + right * r + up * u

def ring(a, b, na, nb):
    for k in range(len(a)):
        j = (k + 1) % len(a); assert aire([a[k], b[k], b[j], a[j]]) @ na[k] > 0, 'ring'

def pipe(sides=10, r=0.07):
    n = [right * math.cos(g) + up * math.sin(g) for g in (2 * math.pi * (k + 0.5) / sides for k in range(sides))]
    ring([O + r * x for x in n], [O + t + r * x for x in n], n, n)

def rod(a, b, sides=8, r=0.05):
    d = (b - a) / np.linalg.norm(b - a); x = np.cross(d, up if abs(d @ up) < 0.9 else t); x /= np.linalg.norm(x); y = np.cross(x, d)
    n = [x * math.cos(2 * math.pi * k / sides) + y * math.sin(2 * math.pi * k / sides) for k in range(sides)]
    ra, rb = [a + r * v for v in n], [b + r * v for v in n]
    ring(ra, rb, n, n)
    for k in range(0, sides - 2, 2):
        k3 = min(k + 3, sides - 1)
        assert aire([ra[0], ra[k + 1], ra[k + 2], ra[k3]]) @ -d > 0, 'bout a'
        assert aire([rb[0], rb[k3], rb[k + 2], rb[k + 1]]) @ d > 0, 'bout b'

def strip(r0, u0, r1, u1, attendu):
    l = math.hypot(r1 - r0, u1 - u0); n = right * (-(u1 - u0) / l) + up * ((r1 - r0) / l); p, q = O, O + t
    assert aire([off(p, r0, u0), off(p, r1, u1), off(q, r1, u1), off(q, r0, u0)]) @ n > 0, 'strip'
    assert n @ attendu > 0, 'strip mal tournée'

pipe(); pipe(4); pipe(14)
for a, b in ((O, right), (O, up), (O, t), (right, O), (up * 0.4 + right, O)): rod(a, b); rod(a, b, 14); rod(a, b, 4)
strip(-1, 0, 1, 0, up); strip(-1, 1, -1, 0, right); strip(1, 0, 1, 1, -right)          # fond et parois intérieures d'une cuvette
strip(0.9, 0.5, 0.9, -0.1, right); strip(0.7, -0.3, -0.7, -0.3, -up); strip(-0.9, -0.1, -0.9, 0.5, -right)   # dehors
print('faces de la voie : OK')
