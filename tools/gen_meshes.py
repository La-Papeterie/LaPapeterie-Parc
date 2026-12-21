# Maillages lisses des wagons (OBJ) pour l'atelier : coques, sièges, roues, châssis. Exécuté par gen_wagon_parts.py (A défini).
# Unités : blocs, origine au centre du rail (y = 0 au niveau du rail), avant du wagon = +z, comme les modèles d'objets.
# Les matériaux (usemtl) sont colorés par le rendu : body = couleur de la coque, accent = couleur des motifs, le reste est fixe.
import math, os
import numpy as np

PI = math.pi

class Mesh:
    def __init__(self): self.V, self.N, self.F = [], [], []

    def _add(self, p, n):
        self.V.append(p); self.N.append(n); return len(self.V)

    def grid(self, P, mat, cu=False, cv=False, center=None, side=1):
        """Surface P[u][v] en quads ; cu/cv : la grille se referme sur elle-même ; normales lissées, orientées selon side par rapport à center."""
        P = np.asarray(P, float); nu, nv, _ = P.shape
        iu = range(nu if cu else nu - 1); iv = range(nv if cv else nv - 1)
        Nn = np.zeros_like(P)
        for i in iu:
            for j in iv:
                i2, j2 = (i + 1) % nu, (j + 1) % nv
                n = np.cross(P[i2, j2] - P[i, j], P[i, j2] - P[i2, j])
                for a, b in ((i, j), (i2, j), (i2, j2), (i, j2)): Nn[a, b] += n
        if center is not None and np.sum(np.einsum('ijk,ijk->ij', Nn, P - np.asarray(center, float))) * side < 0: Nn = -Nn
        L = np.linalg.norm(Nn, axis=2, keepdims=True); L[L < 1e-12] = 1; Nn = Nn / L
        idx = [[self._add(P[i, j], Nn[i, j]) for j in range(nv)] for i in range(nu)]
        for i in iu:
            for j in iv:
                mm = mat[i] if isinstance(mat, (list, tuple)) else mat
                self.F.append((mm, [idx[i][j], idx[(i + 1) % nu][j], idx[(i + 1) % nu][(j + 1) % nv], idx[i][(j + 1) % nv]]))

    def write(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'w', encoding='utf8') as f:
            for v in self.V: f.write('v %.4f %.4f %.4f\n' % tuple(v))
            for n in self.N: f.write('vn %.3f %.3f %.3f\n' % tuple(n))
            cur = None
            for mat, vs in self.F:
                if mat != cur: f.write(f'usemtl {mat}\n'); cur = mat
                f.write('f ' + ' '.join(f'{i}//{i}' for i in vs) + '\n')

def lin(a, b, n): return np.linspace(a, b, n)

def ellipsoid(m, c, r, mat, nu=14, nv=8):
    P = [[[c[0] + r[0] * math.cos(v) * math.cos(u), c[1] + r[1] * math.sin(v), c[2] + r[2] * math.cos(v) * math.sin(u)]
          for v in lin(-PI / 2, PI / 2, nv)] for u in lin(0, 2 * PI, nu + 1)[:-1]]
    m.grid(P, mat, cu=True, center=c)

def sbox(m, c, h, mat, n=5, tilt=0, nu=10, nv=6):
    """Pavé aux arêtes arrondies (super-ellipsoïde) ; tilt : inclinaison autour de x, en degrés."""
    e = 2.0 / n; sg = lambda x: math.copysign(abs(x) ** e, x)
    ca, sa = math.cos(math.radians(tilt)), math.sin(math.radians(tilt))
    P = []
    for u in lin(0, 2 * PI, nu + 1)[:-1]:
        row = []
        for v in lin(-PI / 2, PI / 2, nv):
            x, y, z = h[0] * sg(math.cos(v)) * sg(math.cos(u)), h[1] * sg(math.sin(v)), h[2] * sg(math.cos(v)) * sg(math.sin(u))
            row.append([c[0] + x, c[1] + y * ca - z * sa, c[2] + y * sa + z * ca])
        P.append(row)
    m.grid(P, mat, cu=True, center=c)

def tube(m, pts, radii, mat, nv=14, caps=True):
    pts = np.array(pts, float); n = len(pts); rings = []
    for i in range(n):
        t = pts[min(i + 1, n - 1)] - pts[max(i - 1, 0)]; t = t / np.linalg.norm(t)
        ref = np.array([0, 1, 0]) if abs(t[1]) < 0.9 else np.array([1, 0, 0])
        a = np.cross(t, ref); a /= np.linalg.norm(a); b = np.cross(t, a)
        rings.append([pts[i] + radii[i] * (math.cos(th) * a + math.sin(th) * b) for th in lin(0, 2 * PI, nv + 1)[:-1]])
    m.grid(rings, mat, cv=True, center=pts.mean(0))
    if caps:
        for k in (0, -1):
            m.grid([[pts[k], r] for r in rings[k]], mat, cu=True, center=pts.mean(0))

def cyl(m, c, axis, r, length, mat, nv=12, r1=None):
    """Cylindre (ou cône tronqué) d'axe x, y ou z centré en c."""
    d = {'x': np.array([1., 0, 0]), 'y': np.array([0, 1., 0]), 'z': np.array([0, 0, 1.])}[axis]
    c = np.array(c, float)
    tube(m, [c - d * length / 2, c + d * length / 2], [r, r if r1 is None else r1], mat, nv)

def ring_se(W, y0, y1, n=2.6, k=28):
    """Anneau fermé (super-ellipse) de demi-largeur W entre y0 et y1, centré sur x = 0."""
    e = 2.0 / n; sg = lambda x: math.copysign(abs(x) ** e, x)
    return [[W * sg(math.cos(t)), (y0 + y1) / 2 + (y1 - y0) / 2 * sg(math.sin(t))] for t in lin(0, 2 * PI, k + 1)[:-1]]

def loft_closed(m, secs, mat, center=None):
    """secs : liste de (z, W, y0, y1) ; surface fermée lisse le long de z."""
    rings = [[[x, y, z] for x, y in ring_se(max(W, 0.004), y0, y1)] for z, W, y0, y1 in secs]
    m.grid(rings, mat, cv=True, center=center or (0, (secs[0][2] + secs[0][3]) / 2, (secs[0][0] + secs[-1][0]) / 2))
    for k in (0, -1):
        z = secs[k][0]
        m.grid([[[0, (secs[k][2] + secs[k][3]) / 2, z], r] for r in rings[k]], mat, cu=True, center=(0, (secs[0][2] + secs[0][3]) / 2, (secs[0][0] + secs[-1][0]) / 2))

# ---------------------------------------------------------------- coque ouverte (baignoire lisse)
ZR, ZF = -0.88, 0.82           # arrière et avant de la cuve
Y0, TOP, W0 = 0.24, 0.88, 0.62

def tub_path(W, y0, top, R, tumble):
    pts = [[-W * (1 - tumble) + 2 * W * (1 - tumble) * 0, top]]
    pts = [(-W * (1 - tumble), top)]
    for k in range(1, 3): pts.append((-W * (1 - tumble * (1 - k / 2)), top + (y0 + R - top) * k / 2))
    for k in range(1, 5): a = PI + PI / 2 * k / 4; pts.append((-W + R + R * math.cos(a), y0 + R + R * math.sin(a)))
    for k in range(0, 5): a = 1.5 * PI + PI / 2 * k / 4; pts.append((W - R + R * math.cos(a), y0 + R + R * math.sin(a)))
    for k in range(1, 3): pts.append((W * (1 - tumble * k / 2), y0 + R + (top - y0 - R) * k / 2))
    return pts

def tub(m, w=W0, top=TOP, R=0.24, tumble=0.0, rr=0.22, bands=(), th=0.045, rim_mat='accent', zr=ZR, zf=ZF, skirt=False, inner='leather_floor'):
    zs = [zr + (zf - zr) * (1 - math.cos(PI * i / 16)) / 2 for i in range(17)]
    def taper(z):
        d = min(z - zr, zf - z)
        return 1.0 if d >= rr else max(0.18, math.sqrt(max(0.0, 1 - ((rr - d) / rr) ** 2)))
    def rings(off):
        out = []
        for z in zs:
            s = taper(z)
            out.append([[x, y, z] for x, y in tub_path(max(0.04, w * s - off), Y0 + off, top, max(0.05, R * s - off), tumble)])
        return out
    outer, inner_rings = rings(0), rings(th)
    ctr = (0, 0.5, (zr + zf) / 2)
    mats = ['accent' if i in bands else 'body' for i in range(len(zs))]
    m.grid(outer, mats, center=ctr)
    m.grid(inner_rings, inner, center=ctr, side=-1)
    for k in (0, -1):  # lèvre : bord supérieur
        m.grid([[outer[i][k], inner_rings[i][k]] for i in range(len(zs))], rim_mat, center=(0, 0, (zr + zf) / 2))
    for k, zc, sd in ((0, zr, 1), (-1, zf, 1)):  # plaques d'extrémité (arrière / avant)
        c = np.mean(outer[k], axis=0)
        m.grid([[c, p] for p in outer[k]], 'body', center=ctr)
        c2 = np.mean(inner_rings[k], axis=0)
        m.grid([[c2, p] for p in inner_rings[k]], inner, center=ctr, side=-1)
    return zs

def log(m, c, axis, r, length, seg=5, nv=10, jitter=0.05):
    """Bûche : écorce irrégulière (matériau bark, teinté par face au rendu) et deux bouts clairs avec cernes."""
    perm = {'z': (0, 1, 2), 'x': (2, 1, 0), 'y': (0, 2, 1)}[axis]
    def T(a, b, wv):
        out = [0, 0, 0]
        for i, q in enumerate(perm): out[q] = (a, b, wv)[i]
        return [c[0] + out[0], c[1] + out[1], c[2] + out[2]]
    ph = (c[0] * 7 + c[1] * 13 + c[2] * 5) % 6.28
    ws = [-length / 2 + length * k / seg for k in range(seg + 1)]
    P = [[T(r * (1 + jitter * math.sin(3 * th + 4 * (wv / length) + ph)) * math.cos(th), r * (1 + jitter * math.sin(3 * th + 4 * (wv / length) + ph)) * math.sin(th), wv)
          for wv in ws] for th in lin(0, 2 * PI, nv + 1)[:-1]]
    m.grid(P, 'bark', cu=True, center=c)
    rings = [1.0, 0.86, 0.66, 0.46, 0.26, 0.0]
    mats = ['bark', 'wood_cut', 'wood_ring', 'wood_cut', 'wood_ring']
    for wv in (-length / 2, length / 2):
        for k in range(5):
            Q = [[T(rings[k] * r * math.cos(th), rings[k] * r * math.sin(th), wv), T(rings[k + 1] * r * math.cos(th), rings[k + 1] * r * math.sin(th), wv)]
                 for th in lin(0, 2 * PI, nv + 1)[:-1]]
            m.grid(Q, mats[k], cu=True, center=c)

def hull(style, head):
    m = Mesh()
    if style == 4:  # tronc : vraies bûches écorcées, bouts clairs avec cernes, plancher et sangles à la couleur choisie
        sbox(m, (0, 0.27, -0.02), (0.6, 0.04, 0.9), 'body', n=6)
        for sx in (-1, 1):
            for y, dx in ((0.34, 0.0), (0.62, -0.03)):
                log(m, (sx * (0.58 + dx), y, -0.02), 'z', 0.16, 1.84)
        for z in (-0.55, 0.45):  # sangles qui serrent les bûches
            for sx in (-1, 1): sbox(m, (sx * 0.56, 0.48, z), (0.2, 0.31, 0.03), 'body', n=5)
        log(m, (0, 0.5, -0.86), 'x', 0.13, 1.5)
        if head:
            log(m, (0, 0.5, 0.94), 'x', 0.17, 1.5)
            for sx in (-1, 1): ellipsoid(m, (sx * 0.5, 0.78, 0.98), (0.07, 0.07, 0.07), 'yellow', 10, 6)
        return m
    if style == 5:  # bateau de glissière : coque évasée à bouts arrondis, bord blanc, intérieur jaune, étrave relevée
        tub(m, w=0.7, top=0.84, R=0.34, tumble=-0.12, rr=0.55, rim_mat='white', inner='yellow', th=0.06)
        if head:
            loft_closed(m, [(0.62, 0.62, 0.3, 0.74), (0.95, 0.54, 0.34, 0.78), (1.22, 0.38, 0.42, 0.84), (1.4, 0.18, 0.52, 0.9), (1.47, 0.04, 0.58, 0.94)], 'body')
            sbox(m, (0, 0.8, 0.6), (0.6, 0.03, 0.04), 'white', n=4)
        return m
    cfg = {0: dict(R=0.24), 1: dict(R=0.3, tumble=0.07, top=0.84, bands=(3, 4)), 2: dict(R=0.26, tumble=0.04, w=0.6),
           3: dict(R=0.3, tumble=0.3, top=0.96, w=0.64, bands=(1, 8, 15), rim_mat='accent')}[style]
    tub(m, **cfg)
    if style == 1:  # flancs : bande d'accent le long de la coque
        pass
    if style == 0:  # petit pare-chocs arrière à rebord chromé
        sbox(m, (0, 0.5, ZR - 0.01), (0.5, 0.03, 0.02), 'accent', n=4)
    if head:
        if style == 0:  # museau arrondi
            loft_closed(m, [(0.74, 0.56, 0.28, 0.7), (0.9, 0.55, 0.28, 0.66), (1.05, 0.5, 0.3, 0.6), (1.2, 0.38, 0.32, 0.52), (1.3, 0.2, 0.36, 0.46), (1.34, 0.06, 0.39, 0.43)], 'body')
            sbox(m, (0, 0.56, 1.0), (0.28, 0.025, 0.08), 'accent', n=4)
        elif style == 1:  # nez de fusée allongé + pare-brise
            loft_closed(m, [(0.74, 0.58, 0.28, 0.72), (1.0, 0.56, 0.28, 0.66), (1.25, 0.5, 0.3, 0.56), (1.5, 0.38, 0.32, 0.47), (1.72, 0.22, 0.34, 0.42), (1.86, 0.08, 0.36, 0.4), (1.9, 0.01, 0.37, 0.39)], 'body')
            ellipsoid(m, (0, 0.74, 0.68), (0.5, 0.22, 0.12), 'glass', nu=24, nv=10)
            sbox(m, (0, 0.52, 1.35), (0.5, 0.018, 0.4), 'accent', n=4)
        elif style == 2:  # tête de dragon
            tube(m, [(0, 0.5, 0.7), (0, 0.72, 0.9), (0, 0.98, 1.0), (0, 1.12, 1.12)], [0.3, 0.26, 0.22, 0.2], 'body', nv=12)
            ellipsoid(m, (0, 1.12, 1.3), (0.26, 0.21, 0.32), 'body', 16, 10)
            ellipsoid(m, (0, 1.05, 1.6), (0.17, 0.11, 0.22), 'body', 16, 10)
            ellipsoid(m, (0, 0.93, 1.52), (0.15, 0.05, 0.22), 'red', 20, 10)
            for s in (-1, 1):
                ellipsoid(m, (s * 0.19, 1.22, 1.38), (0.065, 0.075, 0.06), 'white', 14, 8)
                ellipsoid(m, (s * 0.215, 1.22, 1.42), (0.03, 0.04, 0.03), 'black', 10, 6)
                ellipsoid(m, (s * 0.07, 1.08, 1.8), (0.025, 0.02, 0.02), 'black', 10, 6)
                tube(m, [(s * 0.12, 1.28, 1.2), (s * 0.18, 1.42, 1.1), (s * 0.24, 1.58, 0.95)], [0.045, 0.03, 0.006], 'accent', nv=10)
                ellipsoid(m, (s * 0.29, 1.12, 1.16), (0.02, 0.15, 0.17), 'accent', 14, 8)
                for k in range(3): cyl(m, (s * 0.06, 0.995, 1.62 + 0.06 * k), 'y', 0.012, 0.07, 'white', nv=8, r1=0.0)
            for k, (y, z) in enumerate(((0.8, 0.88), (0.95, 0.96), (1.1, 1.02))):
                tube(m, [(0, y + 0.1, z - 0.02), (0, y + 0.22, z - 0.1)], [0.04, 0.004], 'accent', nv=8)
        elif style == 3:  # tête de chenille
            ellipsoid(m, (0, 0.6, 0.98), (0.62, 0.5, 0.46), 'body', 20, 12)
            for s in (-1, 1):
                ellipsoid(m, (s * 0.27, 0.93, 1.32), (0.2, 0.22, 0.12), 'white', 20, 12)
                ellipsoid(m, (s * 0.27, 0.93, 1.42), (0.085, 0.1, 0.05), 'black', 12, 8)
                ellipsoid(m, (s * 0.46, 0.55, 1.3), (0.09, 0.07, 0.05), 'red', 12, 8)
                tube(m, [(s * 0.2, 1.02, 1.05), (s * 0.28, 1.26, 1.1), (s * 0.3, 1.42, 1.18)], [0.025, 0.022, 0.02], 'accent', nv=8)
                ellipsoid(m, (s * 0.3, 1.46, 1.2), (0.07, 0.07, 0.07), 'accent', 12, 8)
            ellipsoid(m, (0, 0.67, 1.42), (0.15, 0.1, 0.09), 'black', 16, 10)
            ellipsoid(m, (0, 0.34, 1.34), (0.38, 0.1, 0.14), 'red', 24, 10)
            for s in (-1, 1): sbox(m, (s * 0.13, 0.46, 1.42), (0.07, 0.08, 0.02), 'white', n=4)
    return m

# ---------------------------------------------------------------- sièges, roues, châssis
HING = ((-0.25, 0.0), (0.25, 0.0), (-0.25, -0.7), (0.25, -0.7))   # (x, z) des dossiers
def seats(style):
    m = Mesh()
    for zc, zb in ((0.25, 0.0), (-0.45, -0.7)):
        if style == 1:  # banquette
            sbox(m, (0, 0.385, zc), (0.45, 0.075, 0.21), 'leather', n=4)
            sbox(m, (0, 0.66, zb), (0.45, 0.28, 0.05), 'leather', n=4, tilt=-8)
            sbox(m, (0, 0.5, zc), (0.025, 0.1, 0.17), 'metal', n=4)
        else:
            for x in (-0.25, 0.25):
                sbox(m, (x, 0.385, zc), (0.2, 0.075, 0.21), 'leather', n=4)
                sbox(m, (x, 0.66 if style == 0 else 0.72, zb), (0.2, 0.28 if style == 0 else 0.36, 0.05), 'leather', n=3 if style == 2 else 4, tilt=-8)
                if style == 0:
                    sbox(m, (x, 1.0, zb - 0.02), (0.13, 0.1, 0.05), 'leather', n=3)
                    for s in (-1, 1): sbox(m, (x + s * 0.18, 0.46, zc), (0.025, 0.09, 0.19), 'leather', n=4)
                else:
                    for s in (-1, 1): sbox(m, (x + s * 0.19, 0.65, zb + 0.09), (0.03, 0.26, 0.13), 'leather', n=4)
    for x, z in HING:
        cyl(m, (x, 1.14 if style != 1 else 1.07, z), 'y', 0.035, 0.28 if style != 1 else 0.42, 'metal', nv=8)
    return m

def wheels(style):
    m = Mesh()
    if style > 2: return m
    tyre, hub = [('metal', 'black'), ('rubber', 'metal'), ('yellow', 'metal')][style]
    r = [0.1, 0.118, 0.105][style]
    for z in (0.72, -0.72):
        for x in (-0.38, 0.38):
            for y in (0.17, -0.17):
                cyl(m, (x, y, z), 'x', r, 0.13, tyre, nv=12)
                cyl(m, (x, y, z), 'x', r * 0.45, 0.16, hub, nv=6)
        cyl(m, (0, 0.17, z), 'x', 0.022, 0.8, 'black', nv=5)
    return m

def chassis():
    m = Mesh()
    for z in (0.72, -0.72):
        sbox(m, (0, 0.215, z), (0.64, 0.04, 0.15), 'metal', n=5)
        for x in (-0.62, 0.62): sbox(m, (x, 0.04, z), (0.028, 0.22, 0.1), 'metal', n=5)
        sbox(m, (0, 0.1, z), (0.5, 0.025, 0.04), 'black', n=4)
    cyl(m, (0, 0.215, 0.98), 'z', 0.03, 0.3, 'metal'); ellipsoid(m, (0, 0.215, 1.12), (0.05, 0.05, 0.05), 'black', 12, 8)
    sbox(m, (0, 0.23, -0.9), (0.55, 0.05, 0.03), 'metal', n=4)
    for s in (-1, 1): ellipsoid(m, (s * 0.4, 0.4, -0.9), (0.055, 0.04, 0.02), 'red', 12, 8)
    return m

MESH = f'{A}/../../../../src/main/resources/assets/{M}/meshes' if False else f'{A}/meshes'
for style in range(6):
    for head in (False, True):
        hull(style, head).write(f'{MESH}/hull_{style}_{"head" if head else "car"}.obj')
for k in range(4):
    if k < 3: seats(k).write(f'{MESH}/seat_{k}.obj')
    wheels(k).write(f'{MESH}/wheel_{k}.obj')
chassis().write(f'{MESH}/chassis.obj')
