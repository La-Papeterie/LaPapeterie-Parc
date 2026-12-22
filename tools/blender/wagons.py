# Exécuté par atelier.py. Wagons : origine au centre du rail, avant vers +z, pixels. Assises en x = ±4, z = 4 et -7,2 ; charnières des barres en y = 20,5, z = 0 et -11,2.
PLACES = [(x, z) for z in (4.0, -7.2) for x in (-4.0, 4.0)]


def ell(c, r, mat, seg=14, rings=8, spin=0, pitch=0):
    V, F = [], []
    for i in range(rings + 1):
        a = math.pi * i / rings - math.pi / 2
        for k in range(seg):
            t = 2 * math.pi * k / seg
            V.append((r[0] * math.cos(a) * math.cos(t), r[1] * math.sin(a), r[2] * math.cos(a) * math.sin(t)))
    for i in range(rings):
        for k in range(seg): F.append((i * seg + k, (i + 1) * seg + k, (i + 1) * seg + (k + 1) % seg, i * seg + (k + 1) % seg))
    cp, sp, cy, sy = math.cos(math.radians(pitch)), math.sin(math.radians(pitch)), math.cos(math.radians(spin)), math.sin(math.radians(spin))
    out = []
    for x, y, z in V:
        y, z = y * cp - z * sp, y * sp + z * cp
        x, z = x * cy + z * sy, -x * sy + z * cy
        out.append((x + c[0], y + c[1], z + c[2]))
    return Part(out, F, mat, 60)


def both(fn): return [q for s in (-1, 1) for q in (lambda r: r if isinstance(r, list) else [r])(fn(s))]


def grid(P, mat, closed_v=False, smooth=50):
    nu, nv = len(P), len(P[0])
    V = [p for row in P for p in row]
    F = [(i * nv + j, (i + 1) * nv + j, (i + 1) * nv + (j + 1) % nv, i * nv + (j + 1) % nv) for i in range(nu - 1) for j in range(nv if closed_v else nv - 1)]
    return Part(V, F, mat, smooth)


def bouchon(row, mat):
    """Ferme une section symétrique : relie chaque point de gauche à son vis-à-vis."""
    h = len(row) // 2
    return grid([[row[k], row[-1 - k]] for k in range(h)] + [[row[h], row[h]]], mat, smooth=30)


class Coque:
    """Cuve ouverte : section en U arrondie le long de z. demi(z), bas(z), haut(z) en pixels ; r = rayon des flancs bas, evase = élargissement en haut."""
    def __init__(self, zr, zf, demi, bas, haut, r=3.4, evase=0.0, n=26, m=4, ep=0.75):
        u = [i / (n - 1) for i in range(n)]
        self.zs = [zr + (zf - zr) * (0.55 * t + 0.45 * (1 - math.cos(math.pi * t)) / 2) for t in u]
        self.demi, self.bas, self.haut, self.r, self.evase, self.m, self.ep = demi, bas, haut, r, evase, m, ep

    def section(self, z, off=0.0):
        W, y0, y1 = max(0.15, self.demi(z) - off), self.bas(z) + off, self.haut(z)
        r = min(max(0.1, self.r - off), W * 0.95, (y1 - y0) * 0.8)
        ev = lambda y: 1 + self.evase * max(0, (y - y0) / max(0.1, y1 - y0))
        half = [(W * ev(y1 + (y0 + r - y1) * k / 4), y1 + (y0 + r - y1) * k / 4) for k in range(5)]
        half += [((W - r + r * math.cos(a)) * ev(y0), y0 + r - r * math.sin(a)) for a in (math.pi / 2 * k / self.m for k in range(1, self.m + 1))]
        return [(-x, y, z) for x, y in half] + [(0, y0, z)] + [(x, y, z) for x, y in reversed(half)]

    def parts(self, body='body', dedans='interieur', bord='cuir', rb=0.62):
        out = [self.section(z) for z in self.zs]
        inn = [self.section(z, self.ep) for z in self.zs[1:-1]]
        c = (0, 13, (self.zs[0] + self.zs[-1]) / 2)
        P = [loin(q, c) for q in (grid(out, body), bouchon(out[0], body), bouchon(out[-1], body))] + [vers(q, c) for q in (grid(inn, dedans), bouchon(inn[0], dedans), bouchon(inn[-1], dedans))]
        for k in (0, -1): P.append(loin(grid([[out[i + 1][k], inn[i][k]] for i in range(len(inn))], body), (0, -99, 0)))
        edge = [r[0] for r in out] + [r[-1] for r in reversed(out)]
        P.append(tube([(x * 0.985, y + rb * 0.35, z) for x, y, z in edge] + [(edge[0][0] * 0.985, edge[0][1] + rb * 0.35, edge[0][2])], rb, bord, 7))
        return P

    def filet(self, y, r, mat, z0=None, z1=None, dy=lambda z: 0, seg=5):
        """Moulure qui court sur les deux flancs à la hauteur y."""
        out = []
        for s in (-1, 1):
            pts = []
            for z in self.zs:
                if (z0 is not None and z < z0) or (z1 is not None and z > z1): continue
                sec = [p for p in self.section(z) if p[0] * s > 0]
                yy = y + dy(z)
                q = min(sec, key=lambda p: abs(p[1] - yy))
                near = sorted(sec, key=lambda p: abs(p[1] - yy))[:2]
                a, b = near
                t = 0 if abs(a[1] - b[1]) < 1e-6 else (yy - a[1]) / (b[1] - a[1])
                pts.append(np.array((a[0] + (b[0] - a[0]) * max(0, min(1, t)), yy, z)))
            dec = []
            for i, p in enumerate(pts):   # décalée vers l'extérieur, perpendiculairement au flanc (aux bouts il tourne)
                d = pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)]
                n = np.array((d[2], 0, -d[0])) * s; dec.append(p + n / np.linalg.norm(n) * r * 0.6)
            out.append(tube(dec, r, mat, seg))
        return out


def lisse(*pts):
    """Fonction lisse passant par (z, valeur)."""
    zs, vs = zip(*pts)
    def f(z):
        if z <= zs[0]: return vs[0]
        if z >= zs[-1]: return vs[-1]
        i = max(k for k in range(len(zs)) if zs[k] <= z)
        t = (z - zs[i]) / (zs[i + 1] - zs[i]); t = t * t * (3 - 2 * t)
        return vs[i] + (vs[i + 1] - vs[i]) * t
    return f


def arrondi(W, zr, zf, rr, rf, bout=0.35, p=2.2):
    """Demi-largeur : pleine au milieu, arrondie aux deux bouts."""
    def f(z):
        k = 1.0
        if z < zr + rr: k = min(k, bout + (1 - bout) * max(0, 1 - ((zr + rr - z) / rr) ** p) ** (1 / p))
        if z > zf - rf: k = min(k, bout + (1 - bout) * max(0, 1 - ((z - zf + rf) / rf) ** p) ** (1 / p))
        return W * k
    return f


def phare(c, r, axe=(0, 0, 1), feu='phare', jante='chrome'):
    c = np.array(c, float); d = np.array(axe, float) / np.linalg.norm(axe)
    return [lathe(c - d * r * 0.9, d, [(0, 0), (r * 0.75, r * 0.15), (r * 1.05, r * 0.7), (r * 1.18, r * 0.95), (r * 1.05, r * 1.08), (r * 0.95, r * 1.0)], jante, 20),
            lathe(c - d * r * 0.9, d, [(r * 0.98, r * 0.98), (r * 0.7, r * 1.16), (0, r * 1.25)], feu, 18)]


def coussin(x0, z0, x1, z1, y0, y1, mat='cuir', coin=1.0): return slab(x0, z0, x1, z1, y0, y1, mat, coin, 0.55, 2, 60)


def nez(zs, demi, bas, haut, mat='body', n=3.0, seg=28):
    """Capot fermé : sections superellipse le long de z."""
    V = [[(x, (bas(z) + haut(z)) / 2 + y, z) for x, y in sup(max(0.05, demi(z)), max(0.05, (haut(z) - bas(z)) / 2), n, seg)] for z in zs]
    a, b = np.mean(V[0], axis=0), np.mean(V[-1], axis=0)
    return grid([[tuple(a)] * seg] + V + [[tuple(b)] * seg], mat, True, 60)


# ------------------------------------------------------------------ classique : wagon de fête foraine à moulures dorées
def classique(tete):
    c = Coque(-14, 13, arrondi(10, -14, 13, 4.5, 4.5, 0.55), lisse((-14, 4.6), (-9, 3.6), (8, 3.6), (13, 4.4)), lisse((-14, 16.0), (-10, 15.6), (-1, 11.6), (5, 11.6), (13, 14.6)), 3.2, 0.05)
    P = c.parts() + c.filet(7.2, 0.34, 'accent') + c.filet(10.4, 0.30, 'accent', -13, 12.4, lambda z: 0.7 * math.cos(z * 0.56))
    P += both(lambda s: [lathe((s * 10.35, 8.9, z), (s, 0, 0), [(0, 0.35), (0.7, 0.3), (0.95, 0.05), (0.95, -0.25)], 'accent', 10) for z in (-9, -2.4, 4.6)])
    P += [box(-7.5, 5.4, -15.2, 7.5, 7.0, -14.0, 'chrome', 0.5)] + both(lambda s: phare((s * 5.6, 10.6, -14.6), 0.95, (0, 0, -1), 'feu'))
    if tete:
        zs = np.linspace(12.2, 22, 13)
        k = lambda z: max(0.0, 1 - ((z - 12.2) / 9.9) ** 2.3) ** (1 / 2.0)
        P += [nez(zs, lambda z: 1.2 + 8.6 * k(z), lambda z: 8.2 - 4.4 * k(z), lambda z: 8.4 + 5.0 * k(z) ** 0.8)]
        P += both(lambda s: phare((s * 5.2, 9.4, 21.2), 1.6, (s * 0.12, 0, 1)))
        P += [lathe((0, 7.9, 21.3), (0, 0, 1), [(2.7, -1.0), (2.8, 0.6), (2.5, 1.1), (2.1, 1.0)], 'chrome', 20), lathe((0, 7.9, 22.1), (0, 0, 1), [(2.3, 0), (0, 0.05)], 'pupille', 16)] + [box(x - 0.16, 7.9 - math.sqrt(5.2 - x * x), 21.9, x + 0.16, 7.9 + math.sqrt(5.2 - x * x), 22.4, 'chrome', 0.1) for x in np.linspace(-1.6, 1.6, 5)]
        P += [tube(bezier((-9.6, 5.0, 15.6), (-8.2, 4.6, 24.6), (8.2, 4.6, 24.6), (9.6, 5.0, 15.6), 14), 0.8, 'chrome', 8)]
        P += [tube([(0, 13.6, 12.5), (0, 13.0, 16), (0, 11.2, 19.6), (0, 9.2, 21.6)], 0.4, 'accent', 8), blob_fleche()]
    else: P += [box(-3, 6, 13.0, 3, 8, 13.6, 'chrome', 0.25)]
    return P


def blob_fleche(): return lathe((0, 13.4, 13.4), (0, 0.35, 1), [(0, 0), (0.9, 0.6), (0.6, 2.6), (0, 4.4)], 'accent', 12)


# ------------------------------------------------------------------ fusée : grand huit moderne, carénage lisse
def fusee(tete):
    c = Coque(-14, 13, arrondi(10.2, -14, 13, 6, 3.5, 0.5, 2.6), lisse((-14, 6.0), (-7, 3.4), (13, 3.2)), lisse((-14, 17.0), (-9, 15.6), (1, 10.4), (6, 10.4), (13, 12.6)), 4.4, 0.0)
    P = c.parts('body', 'interieur', 'noir', 0.45) + c.filet(8.2, 0.55, 'accent', -13, 12.5, lambda z: 0.10 * z) + c.filet(6.9, 0.22, 'chrome', -13, 12.5, lambda z: 0.10 * z)
    def aileron(s):
        a = [(s * 9.2, 9, -7), (s * 9.4, 13.6, -12), (s * 9.0, 9.6, -14)]
        q = [(s * 10.1, 8.0, -6), (s * 13.0, 14.4, -14.8), (s * 12.7, 13.2, -17.2), (s * 9.1, 8.0, -13)]
        d = s * 0.42
        V = [(x - d, y, z) for x, y, z in q] + [(x + d, y, z) for x, y, z in q]
        return Part(V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3), (3, 7, 4, 0)], 'accent', 30)
    P += both(aileron)
    P += both(lambda s: [lathe((s * 5, 8.4, -13.9), (0, 0, -1), [(1.4, 0), (1.9, 0.8), (1.7, 2.6), (2.0, 3.6), (1.7, 3.7), (1.3, 1.8), (0, 1.6)], 'chrome', 20), lathe((s * 5, 8.4, -15.4), (0, 0, -1), [(1.25, 0.0), (0, 0.12)], 'feu', 16)])
    if tete:
        zs = np.concatenate([np.linspace(12.2, 24, 9), np.linspace(25, 29.6, 7)])
        k = lambda z: max(0.0, 1 - ((z - 12.2) / 17.5) ** 1.9) ** 0.72
        P += [nez(zs, lambda z: 0.3 + 9.6 * k(z), lambda z: 6.2 - 3.0 * k(z), lambda z: 6.6 + 6.2 * k(z), 'body', 2.4, 32)]
        P += [grid([[(x * (1 - 0.30 * t), 11.0 + 5.2 * t * math.sqrt(max(0, 1 - (x / 9.4) ** 2)) + 1.2 * math.sqrt(max(0, 1 - (x / 9.4) ** 2)), 15.4 - 4.6 * t - (x / 9.4) ** 2 * 4.0) for x in np.linspace(-9.0, 9.0, 17)] for t in np.linspace(0, 1, 7)], 'verre')]
        loin(P[-1], (0, 8, 4))
        P += both(lambda s: [ell((s * 5.4, 7.9, 22.4), (1.7, 0.75, 2.4), 'phare', 16, 8, s * 24)])
        P += [lathe((0, 6.4, 29.0), (0, 0, 1), [(0.75, 0), (0.6, 0.8), (0, 1.3)], 'chrome', 14)]
    return P


# ------------------------------------------------------------------ dragon
BLOBS.update(cou=(0.42, 1700), chen=(0.55, 800))


def dragon(tete):
    c = Coque(-14, 13, arrondi(9.8, -14, 13, 5, 4, 0.5), lisse((-14, 5.0), (-8, 3.4), (13, 3.6)), lisse((-14, 16.2), (-10, 15.4), (0, 11.4), (5, 11.4), (13, 14.0)), 4.0, 0.03)
    P = c.parts('body', 'interieur', 'accent', 0.7)
    # écailles en relief : trois rangs qui se recouvrent
    for r, y in enumerate((9.4, 7.4, 5.6)):
        for j in range(9):
            z = -11.4 + j * 2.75 + (r % 2) * 1.35
            if z > 12: continue
            sec = c.section(z)
            for s in (-1, 1):
                x = min((p for p in sec if p[0] * s > 0), key=lambda p: abs(p[1] - y))[0]
                P.append(lathe((x - s * 0.35, y + 0.2, z), (s, -0.18, -0.18), [(1.6, 0), (1.2, 0.6), (0, 0.9)], 'body', 7, 70))
    if not tete:
        return P
    b = lambda p: blob(p, 'cou')
    P += [b(tube(bezier((0, 6.5, 9), (0, 7.5, 17), (0, 15, 14.5), (0, 20.5, 18.0), 12), 4, 'body', 18, radii=[7.0, 6.8, 6.5, 6.1, 5.7, 5.3, 4.9, 4.6, 4.3, 4.1, 4.0, 3.9, 3.9]))]
    P += [b(ell((0, 21.6, 20.0), (4.3, 3.7, 4.8), 'body')), b(ell((0, 21.0, 25.0), (2.9, 2.2, 5.0), 'body', pitch=8)), b(ell((0, 20.9, 28.6), (2.5, 1.7, 2.0), 'body'))]
    P += [b(ell((0, 17.2, 23.4), (2.4, 1.15, 5.4), 'body', pitch=14))]                                                    # mâchoire ouverte
    P += both(lambda s: [b(ell((s * 2.3, 23.9, 22.2), (1.35, 1.0, 2.2), 'body', spin=s * 14, pitch=12)), b(ell((s * 1.35, 22.2, 29.0), (0.85, 0.75, 1.0), 'body')), b(ell((s * 3.4, 19.6, 20.0), (1.4, 1.9, 2.6), 'body'))])
    P += both(lambda s: [ell((s * 3.05, 22.7, 22.9), (0.95, 1.0, 1.15), 'iris', 12, 7), ell((s * 3.72, 22.75, 23.35), (0.35, 0.78, 0.35), 'pupille', 12, 7), ell((s * 1.5, 22.35, 30.0), (0.34, 0.26, 0.2), 'pupille', 12, 7)])
    P += both(lambda s: tube(bezier((s * 2.6, 24.4, 19.0), (s * 4.0, 27.5, 17.0), (s * 5.2, 28.5, 13.5), (s * 4.4, 32.0, 10.5), 9), 1, 'ivoire', 10, radii=[1.15, 1.1, 1.0, 0.9, 0.78, 0.64, 0.5, 0.36, 0.2, 0.04]))
    P += both(lambda s: [tube(bezier((s * (3.9 - j * 0.2), 20.2 - j * 1.7, 17.2), (s * 6.4, 21.0 - j * 1.6, 15.6), (s * 7.2, 21.6 - j * 2.0, 13.4), (s * 7.8, 23.0 - j * 2.8, 11.4), 6), 1, 'accent', 8, radii=[1.0, 0.95, 0.85, 0.7, 0.5, 0.28, 0.03]) for j in range(3)])
    P += both(lambda s: [lathe((s * (2.35 - 0.05 * i), 19.75, 22.6 + i * 1.35), (s * 0.05, -1, 0.05), [(0.36, 0), (0.25, 0.65), (0, 1.35 if i in (0, 5) else 1.0)], 'ivoire', 7) for i in range(6)])
    P += both(lambda s: [lathe((s * (1.9 - 0.08 * i), 17.7 + 0.15 * i, 23.2 + i * 1.3), (0, 1, 0), [(0.3, 0), (0.2, 0.5), (0, 0.95)], 'ivoire', 7) for i in range(5)])
    P += [ell((0, 18.6, 24.4), (1.35, 0.35, 4.0), 'langue', 14, 8, pitch=10)]
    P += [lathe(p, d, [(1.0, 0), (0.62, 1.5), (0, 3.2)], 'accent', 8, 60) for p, d in (((0, 24.8, 18.2), (0, 1, -0.7)), ((0, 21.4, 14.6), (0, 0.6, -1)), ((0, 17.4, 11.9), (0, 0.45, -1)))]
    P += both(lambda s: tube(bezier((s * 2.2, 20.6, 28.6), (s * 5.5, 20.0, 30.5), (s * 6.5, 17.0, 28.5), (s * 7.6, 15.4, 24.0), 8), 0.2, 'accent', 6, radii=[0.34, 0.32, 0.3, 0.27, 0.24, 0.2, 0.15, 0.1, 0.03]))
    return P


# ------------------------------------------------------------------ chenille
def chenille(tete):
    c = Coque(-14, 13, arrondi(10.6, -14, 13, 7, 7, 0.52, 2.0), lisse((-14, 5.4), (-8, 3.0), (8, 3.0), (13, 5.0)), lisse((-14, 15.4), (-9, 15.0), (0, 11.8), (5, 11.8), (13, 13.8)), 5.4, -0.05)
    P = c.parts('body', 'interieur', 'accent', 0.95)
    for z0 in (-10.4, -1.2, 8.0):   # anneaux dodus
        sec = [c.section(z0)]
        P.append(tube([(x * 1.012, y - 0.05, z0) for x, y, z in sec[0]], 0.7, 'accent', 8))
    P += both(lambda s: [lathe((s * 10.55, 8.2, z), (s, 0.02, 0), [(1.9, -0.3), (1.8, 0.12), (1.2, 0.34), (0, 0.42)], 'accent', 18, 60) for z in (-5.8, 3.4)])
    P += both(lambda s: [q for z in (-6, 3.6) for q in (tube([(s * 7.4, 4.6, z), (s * 9.8, 3.2, z), (s * 10.4, 1.2, z)], 0.9, 'noir', 10, radii=[1.0, 0.9, 0.8]), ell((s * 10.7, 0.6, z + 0.5), (1.3, 0.9, 1.8), 'rouge', 14, 8))])
    if not tete: return P
    b = lambda p: blob(p, 'chen')
    P += [b(ell((0, 11.6, 17.4), (9.0, 8.4, 7.4), 'body', 28, 18)), b(ell((0, 8.8, 19.4), (7.0, 4.9, 6.4), 'body'))]
    P += both(lambda s: [b(ell((s * 5.6, 9.2, 20.8), (2.8, 2.5, 2.6), 'body'))])
    P += both(lambda s: [ell((s * 3.1, 14.6, 23.0), (2.55, 3.1, 1.7), 'oeil', 12, 7, s * 12, -14), ell((s * 2.75, 14.3, 24.45), (1.35, 1.75, 0.65), 'iris', 12, 7, s * 8, -12), ell((s * 2.65, 14.3, 24.95), (0.8, 1.15, 0.35), 'pupille', 12, 7, s * 8, -12), ell((s * 2.3, 15.1, 25.2), (0.3, 0.36, 0.16), 'oeil', 12, 7)])
    P += both(lambda s: tube([(s * 1.4, 18.4, 21.9), (s * 3.2, 19.1, 21.2), (s * 5.0, 18.2, 20.4)], 0.42, 'noir', 8, radii=[0.3, 0.45, 0.25]))
    P += [ell((0, 11.0, 26.0), (1.7, 1.35, 1.25), 'rouge', 18, 12)]
    P += [tube([(5.2 * math.sin(a), 8.4 - 2.3 * math.cos(a) + 0.4, 25.0 - 1.5 * abs(math.sin(a)) ** 2) for a in np.linspace(-1.25, 1.25, 15)], 0.42, 'pupille', 8)]
    P += both(lambda s: [tube(bezier((s * 3.0, 19.0, 17.2), (s * 3.6, 22.6, 16.6), (s * 5.6, 23.6, 17.2), (s * 5.9, 25.6, 19.0), 8), 0.4, 'noir', 8), ell((s * 5.95, 26.2, 19.4), (1.35, 1.35, 1.35), 'accent', 16, 10)])
    return P


# ------------------------------------------------------------------ tronc : barque taillée dans une grosse bûche
def tronc(tete):
    global CERNE
    CERNE = 9.0
    rnd = np.random.RandomState(4)
    zr, zf, R = -14.2, (17.5 if tete else 13.2), 10.2
    A_ = np.linspace(-0.62 * math.pi + math.pi * 1.5, 0.62 * math.pi + math.pi * 1.5, 34)   # le dessus est ouvert
    bosse = {i: rnd.uniform(-0.38, 0.38) for i in range(34)}
    def pt(a, i, z, r):
        w = 1 + 0.028 * math.sin(3 * a + z * 0.21) + 0.018 * math.sin(7 * a - z * 0.33)
        return (r * w * math.cos(a) + 0.0, 12.6 + (r * 0.96 * w) * math.sin(a), z)
    zs = np.linspace(zr, zf, 20)
    out = [[pt(a, i, z, R + bosse[i]) for i, a in enumerate(A_)] for z in zs]
    top = lambda row: [row[0]] + row + [row[-1]]
    ax = (0, 14, (zr + zf) / 2)
    P = [loin(grid(out, 'ecorce', smooth=75), ax)]
    zi = np.linspace(zr + 1.8, 12.0, 14)
    inn = [[(8.0 * math.cos(a), max(4.6, 12.6 + 8.2 * math.sin(a)), z) for a in A_] for z in zi]
    P += [vers(q, ax) for q in (grid(inn, 'bois'), bouchon(inn[0], 'bois'), bouchon(inn[-1], 'bois'))]
    # chant du dessus : bois clair, puis pont à l'avant et à l'arrière
    for k in (0, -1):
        s = -1 if out[0][k][0] < 0 else 1
        P += [tube([(s * 8.75, out[0][k][1] + 0.05, z) for z in np.linspace(zr + 0.2, zf - 0.2, 12)], 1.0, 'aubier', 8, radii=[1.25] * 12)]
    y1 = out[0][0][1]
    P += [slab(-8.4, zr + 0.1, 8.4, zr + 2.2, y1 - 1.2, y1 + 0.5, 'aubier', 0.6, 0.3), slab(-8.4, 11.6, 8.4, zf - 0.1, y1 - 1.2, y1 + 0.5, 'aubier', 0.6, 0.3)]
    for z, d in ((zr, -1), (zf, 1)):   # bouts sciés : cernes
        row = [pt(a, i, z, R + bosse[i]) for i, a in enumerate(A_)]
        dedans = [(x * 0.93, 12.6 + (y - 12.6) * 0.93, z + d * 0.22) for x, y, _ in row]
        P += [loin(bouchon(dedans, 'aubier'), ax), loin(grid([dedans, row], 'ecorce', smooth=30), ax)]
    for z in (-9.6, 7.8):   # cerclages de fer à la couleur choisie
        ring = [pt(a, i, z, R + 0.55) for i, a in enumerate(A_)]
        P += [loin(grid([[(x, y, z - 0.75) for x, y, _ in ring], [(x * 1.018, 12.6 + (y - 12.6) * 1.018, z - 0.6) for x, y, _ in ring], [(x * 1.018, 12.6 + (y - 12.6) * 1.018, z + 0.6) for x, y, _ in ring], [(x, y, z + 0.75) for x, y, _ in ring]], 'body', smooth=30), (0, 14, z))]
        P += both(lambda s: [lathe((s * 10.75, 11.2, z), (s, 0, 0), [(0.55, -0.3), (0.5, 0.2), (0, 0.42)], 'acier', 10)])
    for (s, z, a, h) in ((1, -2.0, 25, 1.9), (-1, 3.4, -10, 1.5), (1, 12.2, 5, 1.4)):   # moignons de branches
        d = (s * math.cos(math.radians(a)), math.sin(math.radians(a)), 0.2)
        p = (s * 9.6 * math.cos(math.radians(a)), 11.0 + 9.4 * math.sin(math.radians(a)) * 0.5, z)
        P += [lathe(p, d, [(1.7, -0.6), (1.35, 0.5), (1.25, h)], 'ecorce', 12), lathe(p, d, [(1.24, h - 0.02), (0, h + 0.05)], 'aubier', 12)]
    if tete: P += both(lambda s: [tube([(s * 6.2, y1 + 0.3, 14.6), (s * 6.2, y1 + 2.6, 14.6)], 0.35, 'fonte', 8), lathe((s * 6.2, y1 + 2.2, 14.6), (0, 1, 0), [(0.0, 0), (1.0, 0.1), (0.9, 0.3), (0.9, 2.1), (1.15, 2.3), (0.4, 3.0), (0, 3.1)], 'fonte', 12), lathe((s * 6.2, y1 + 2.6, 14.6), (0, 1, 0), [(0.93, 0), (0.98, 0.7), (0.93, 1.5)], 'ampoule', 12)])
    return P


# ------------------------------------------------------------------ bateau : grande barque de glissière, comme sur la photo
def bateau(tete):
    zf = 21.0 if tete else 13.4
    c = Coque(-14.4, zf, arrondi(10.8, -14.4, zf, 3.0, 10.0 if tete else 3.0, 0.72 if not tete else 0.30, 2.4), lisse((-14.4, 4.4), (-10, 3.4), (8, 3.4), (zf, 8.4 if tete else 4.4)), lisse((-14.4, 13.6), (-6, 12.4), (8, 12.4), (zf, 16.4 if tete else 13.4)), 3.0, 0.10, 24)
    P = c.parts('body', 'fibre', 'blanc', 0.95)
    P += c.filet(10.6, 0.75, 'caoutchouc', -14, zf, lambda z: max(0, (z - 8) / 13) ** 2 * 3.6 if tete else 0, 8) + c.filet(8.2, 0.45, 'accent', -14, zf, lambda z: max(0, (z - 8) / 13) ** 2 * 3.8 if tete else 0)
    P += [box(-8.6, 4.0, z - 0.45, 8.6, 5.0, z + 0.45, 'jaune', 0.2) for z in (-12.4, 8.6)]
    P += [tube([(-7.6, 14.6, z), (-7.6, 15.8, z + 0.3), (7.6, 15.8, z + 0.3), (7.6, 14.6, z)], 0.42, 'chrome', 10) for z in (10.2,)]
    P += both(lambda s: tube([(s * 7.6, 12.6, 10.2), (s * 7.6, 15.6, 10.4)], 0.42, 'chrome', 10))
    if tete:
        P += [tube([(-3.9, y, zf + 0.2), (3.9, y, zf + 0.2)], r, m, 7) for y, r, m in ((14.2, 0.75, 'caoutchouc'), (12.0, 0.45, 'accent'))]   # le bourrelet fait le tour de l'étrave
        P += [slab(-7.2, 12.0, 7.2, 14.4, 12.6, 13.2, 'blanc', 1.2, 0.2), ell((0, 14.6, 16.6), (1.9, 0.9, 2.2), 'chrome', 18, 10)] + both(lambda s: phare((s * 4.4, 14.4, 16.2), 1.0))
        P += [lathe((0, 16.2, 19.6), (0, 1, 0.1), [(0.8, 0), (0.55, 0.6), (0.4, 1.6), (0.75, 2.0), (0.6, 2.5), (0, 2.7)], 'laiton', 14)]
    return P


VUE_W = {'c': (0, 10, 3), 'span': 46, 'yaw': 142, 'pitch': 20}
COULEURS = {'tronc': {'body': (0.03, 0.03, 0.035), 'accent': (0.6, 0.3, 0.03)}, 'dragon': {'body': (0.04, 0.22, 0.05), 'accent': (0.75, 0.33, 0.02)}, 'chenille': {'body': (0.12, 0.42, 0.03), 'accent': (0.85, 0.55, 0.03)},
            'fusee': {'body': (0.55, 0.57, 0.6), 'accent': (0.55, 0.02, 0.02)}, 'bateau': {'body': (0.02, 0.16, 0.42), 'accent': (0.80, 0.42, 0.03)}}
for i, fn in enumerate((classique, fusee, dragon, chenille, tronc, bateau)):
    for tete in (False, True):
        asset(f'hull_{i}_{"head" if tete else "car"}', (lambda fn=fn, t=tete: fn(t)), 1024 if tete else 512, True, VUE_W, reduit=0.32, colors=COULEURS.get(fn.__name__))


# ------------------------------------------------------------------ sièges (x4)
def siege(style):
    P = []
    for i, (x, z) in enumerate(PLACES):
        d = z - 4.0   # dossier à z = -4 par rapport à l'assise
        back = z - 4.0
        if style == 1 and i % 2: continue
        if style == 1:   # banquette capitonnée
            P += [coussin(-8.6, z - 3.4, 8.6, z + 3.6, 4.9, 7.3, 'cuir_brun', 1.2)]
            P += [spin_x(slab(-8.6, back - 1.5, 8.6, back + 0.5, 6.6, 16.6, 'cuir_brun', 0.9, 0.6, 2, 60), -8, 7, back)]
            P += [ell((bx, by, back + 0.72 - (by - 7) * 0.14), (0.3, 0.3, 0.16), 'laiton', 6, 4) for bx in np.linspace(-7, 7, 8) for by in (9.4, 11.8, 14.2)]
            P += [tube([(-8.2, 16.6, back - 1.9), (-8.2, 17.8, back - 2.0), (8.2, 17.8, back - 2.0), (8.2, 16.6, back - 1.9)], 0.42, 'laiton', 10)]
            P += [tube([(q, 16.0, back - 1.4), (q, 20.6, back - 0.4)], 0.45, 'acier', 8) for q in (-4, 4)]
            continue
        w = 3.75
        coque = 'noir' if style == 0 else 'accent'
        haut = 19.6 if style == 0 else 20.6
        # coque moulée derrière, joues latérales, mousse en deux parties
        prof = [(z + 3.9, 5.2), (z + 2.0, 4.6), (z - 2.2, 4.4), (back - 0.6, 5.6), (back - 1.3, 9.0), (back - 1.9, 14.0), (back - 1.9, haut - 1.4), (back - 1.5, haut)]
        larg = [0.86, 0.98, 1.0, 1.0, 1.0, 0.98, 0.80 if style == 0 else 0.92, 0.55 if style == 0 else 0.72]
        joue = [0.8, 1.7, 2.3, 3.4, 3.0, 2.6, 1.4 if style == 0 else 2.6, 0.5 if style == 0 else 1.4]
        rows = []
        for k, ((zz, yy), l, j) in enumerate(zip(prof, larg, joue)):
            t = np.array(prof[min(k + 1, 7)]) - np.array(prof[max(k - 1, 0)]); t = t / np.linalg.norm(t); n = (-t[1], t[0]) if True else None   # normale vers le passager
            nz, ny = (-t[1], t[0])
            if ny * 1 + nz * 0.5 < 0: nz, ny = -nz, -ny
            rows.append([(x + w * l * u, yy + ny * j * abs(u) ** 5, zz + nz * j * abs(u) ** 5) for u in (-1, -0.95, -0.82, -0.5, 0, 0.5, 0.82, 0.95, 1)])
        P += [grid(rows, coque, smooth=70), tube([r[0] for r in rows] + [rows[-1][4]] + [r[-1] for r in reversed(rows)], 0.3, coque, 5)]
        P += [coussin(x - 2.9, z - 2.7, x + 2.9, z + 3.3, 5.0, 7.2, 'cuir', 1.1)]
        P += [spin_x(slab(x - 2.6, back - 1.1, x + 2.6, back + 0.3, 7.0, 14.6, 'cuir', 0.6, 0.5, 2, 60), -7, 7, back)]
        P += [spin_x(slab(x - 1.9, back - 1.3, x + 1.9, back - 0.1, 15.4, haut - 0.5, 'cuir', 0.5, 0.45, 2, 60), -5, 7, back)]
        P += [tube([(x, haut - 1.2, back - 1.7), (x, 20.4, back - 0.5)], 0.5, 'acier', 10)]
    P += [tube([(x - 2.3, 20.5, z - 4.0), (x + 2.3, 20.5, z - 4.0)], 0.55, 'acier', 10) for x, z in PLACES]
    return P


for k in range(3): asset(f'seat_{k}', (lambda k=k: siege(k)), 512, True, dict(VUE_W, c=(0, 12, -2), span=30, yaw=135), reduit=0.35)


# ------------------------------------------------------------------ roues : trois par coin (porteuse, latérale, sous le rail)
def roue(c, axe, r, l, bande, jante):
    a = np.array(axe, float); c = np.array(c, float) - a * l / 2
    return [lathe(c, axe, [(r * 0.62, 0), (r, l * 0.1), (r, l * 0.9), (r * 0.62, l)], bande, 14, 60),
            lathe(c, axe, [(0, l + 0.15), (r * 0.3, l - 0.25), (r * 0.64, l - 0.02), (r * 0.64, 0.02), (0, 0.2)], jante, 8, 40)]


def roues(k):
    bande, jante = (('acier', 'fonte'), ('caoutchouc', 'acier'), ('poly_jaune', 'acier'))[k]
    P = []
    for z in (11.0, -11.0):
        for s in (-1, 1):
            for dz in (-1.75, 1.75): P += roue((s * 6.08, 2.75, z + dz), (s, 0, 0), 1.62, 1.7, bande, jante)
            P += roue((s * 8.35, 0.0, z), (0, 1, 0), 1.15, 1.2, bande, jante) + roue((s * 6.08, -2.35, z), (s, 0, 0), 1.15, 1.4, bande, jante)
    return P


for k in range(3): asset(f'wheel_{k}', (lambda k=k: roues(k)), 256, True, dict(VUE_W, c=(0, 1, 0), span=34), reduit=0.45)


def chassis():
    P = [box(-1.3, 2.9, -13.6, 1.3, 4.7, 13.4, 'fonte', 0.3)]
    for z in (11.0, -11.0):
        P += [box(-8.6, 4.4, z - 1.1, 8.6, 5.6, z + 1.1, 'fonte', 0.3)]
        for s in (-1, 1):
            # flasque découpé qui porte les trois galets
            prof = [(-3.0, 5.2), (3.0, 5.2), (3.2, 2.4), (1.7, 0.4), (1.5, -2.9), (-1.5, -2.9), (-1.7, 0.4), (-3.2, 2.4)]
            V = [(s * x, y, z + dz) for x in (9.6, 10.2) for dz, y in prof]; n = len(prof)
            P += [Part(V, [tuple(range(n)), tuple(reversed(range(n, 2 * n)))] + [(i, i + n, (i + 1) % n + n, (i + 1) % n) for i in range(n)], 'acier', 30)]
            P += [tube([(s * 7.0, y, z + dz), (s * 10.6, y, z + dz)], 0.42, 'chrome', 10) for y, dz in ((2.75, -1.75), (2.75, 1.75), (-2.35, 0))]
            P += [lathe((s * 10.2, y, z + dz), (s, 0, 0), [(0.75, 0), (0.7, 0.35), (0.35, 0.5), (0, 0.5)], 'fonte', 6, 20) for y, dz in ((2.75, -1.75), (2.75, 1.75), (-2.35, 0))]
            P += [box(min(s * 8.0, s * 9.8), 1.0, z - 0.7, max(s * 8.0, s * 9.8), 1.7, z + 0.7, 'acier', 0.15)]
    P += [tube([(0, 3.8, 13.0), (0, 3.8, 16.6)], 0.6, 'acier', 10), ell((0, 3.8, 17.0), (1.0, 1.0, 1.0), 'fonte', 12, 8), tube([(0, 3.8, -13.4), (0, 3.8, -15.4)], 0.75, 'acier', 10)]
    P += [box(-0.9, 0.6, -3.0, 0.9, 3.0, 3.0, 'acier', 0.25), box(-0.55, -0.9, -1.4, 0.55, 0.8, 0.6, 'acier', 0.2)]   # crochet de chaîne
    return P


asset('chassis', chassis, 512, True, dict(VUE_W, c=(0, 2, 0), span=38), reduit=0.4)


# ------------------------------------------------------------------ barres : origine à la charnière ; pivotent autour de x
def harnais():
    P = [tube([(-2.6, 0, 0), (2.6, 0, 0)], 0.75, 'acier', 8)]
    for s in (-1, 1):
        cen = bezier((s * 1.9, 0, 0), (s * 1.95, 2.2, 3.4), (s * 2.25, 1.2, 6.2), (s * 2.0, -3.2, 6.6), 6) + bezier((s * 2.0, -3.2, 6.6), (s * 1.9, -6.0, 6.7), (s * 1.6, -8.6, 6.5), (s * 0.4, -9.4, 6.3), 3)[1:]
        P += [tube(cen, 0.5, 'acier', 6), tube(cen[1:-2], 1.05, 'cuir', 8, radii=[0.8] + [1.12] * (len(cen) - 5) + [0.8])]
        P += [tube([(s * 1.9, -7.2, 7.0), (s * 1.9, -7.0, 9.0), (s * 1.7, -5.0, 9.2), (s * 1.75, -4.6, 7.1)], 0.34, 'poly_jaune', 5)]
    P += [spin_x(slab(-1.9, 5.3, 1.9, 7.3, -10.4, -6.6, 'cuir', 0.8, 0.6, 2, 60), 0, 0, 0), box(-0.8, -11.6, 5.9, 0.8, -10.2, 6.8, 'acier', 0.2)]
    return P


def barre_t():
    P = [tube([(-2.6, 0, 0), (2.6, 0, 0)], 0.6, 'acier', 12)]
    P += both(lambda s: tube([(s * 3.4, 0, 0)] + bezier((s * 3.4, 0, 0.2), (s * 3.45, -3.0, 4.6), (s * 3.4, -8.5, 6.4), (s * 3.2, -10.8, 6.6), 9), 0.42, 'chrome', 10))
    P += [tube([(-3.3, -10.8, 6.6), (3.3, -10.8, 6.6)], 1.15, 'cuir', 14, radii=None), tube([(-3.7, -10.8, 6.6), (3.7, -10.8, 6.6)], 0.5, 'chrome', 10)]
    return P


asset('bar_0', harnais, 256, True, {'c': (0, -4, 4), 'span': 18}, reduit=0.4)
asset('bar_1', barre_t, 256, True, {'c': (0, -5, 4), 'span': 18}, reduit=0.4)
