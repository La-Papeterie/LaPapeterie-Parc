# Exécuté par atelier.py. Blocs : pixels 0..16, face au nord (-z), le sol est en y = 0.
def boulons(cx, cz, r, y, n, mat='acier', t=0.42, h=0.5, d=(0, 1, 0)):
    return [lathe((cx + r * math.cos(2 * math.pi * (k + 0.5) / n), y, cz + r * math.sin(2 * math.pi * (k + 0.5) / n)), d, [(t, 0), (t, h * 0.7), (t * 0.7, h), (0, h)], mat, 6, 20) for k in range(n)]


def tour(profil, mat, seg=24, y=0, c=(8, 8), sm=40): return lathe((c[0], y, c[1]), (0, 1, 0), profil, mat, seg, sm)


def rayures(cx, cz, rings, mats, seg, nb):
    """Toile tendue sur des anneaux (rayon x, rayon z, y), découpée en `nb` lés de couleurs alternées."""
    P = []
    for k in range(nb):
        a = [2 * math.pi * (k + j / seg) / nb for j in range(seg + 1)]
        c = (cx, min(y for *_, y in rings) - 1, cz)
        for e in (1.0, 0.985):   # dessus et dessous de la toile
            q = grid([[(cx + e * rx * math.cos(t), y - (1 - e) * 8, cz + e * rz * math.sin(t)) for t in a] for rx, rz, y in rings], mats[k % len(mats)], smooth=60)
            P.append(loin(q, c) if e == 1 else vers(q, c))
    return P


B = lambda **k: dict({'c': (8, 8, 8), 'span': 25, 'yaw': 35, 'pitch': 24}, **k)

# ------------------------------------------------------------------ piliers : tube d'acier peint, comme sur les vrais grands huit
asset('poteau', [tube([(8, 0, 8), (8, 5.33, 8), (8, 10.67, 8), (8, 16, 8)], 4.4, 'bleu', 24, (False, False)), tube([(12.35, 0, 8), (12.35, 16, 8)], 0.28, 'bleu', 6, (False, False))], 256, sol=None)
def bride(y, h): return [tour([(0, 0), (6.3, 0), (6.4, 0.1), (6.4, h - 0.1), (6.3, h), (0, h)], 'bleu', 24, y)]
asset('poteau_bas', bride(0, 1.0) + boulons(8, 8, 5.4, 1.0, 8) + [Part([(8 + (4.3 * c - 0.16 * s), y, 8 + (4.3 * s + 0.16 * c)) if False else (8 + r * c + o * s, y, 8 + r * s - o * c) for o in (-0.2, 0.2) for r, y in ((4.3, 1), (6.0, 1), (4.3, 4.6))], [(0, 1, 2), (5, 4, 3), (0, 3, 4, 1), (1, 4, 5, 2), (2, 5, 3, 0)], 'bleu', 20) for c, s in ((math.cos(k * math.pi / 4), math.sin(k * math.pi / 4)) for k in range(0, 8, 2))], 256)
asset('poteau_haut', bride(15.0, 1.0) + boulons(8, 8, 5.4, 15.0, 8, h=0.5, d=(0, -1, 0)), 256, sol=None)
sup_ = [tube([(8, 0, 8), (8, 6, 8), (8, 11.4, 8)], 4.4, 'bleu', 24, (False, True)), tour([(4.4, 0), (6.4, 0), (6.5, 0.12), (6.5, 0.9), (6.4, 1.0), (4.4, 1.0)], 'bleu', 24, 10.4), tour([(0, 0), (6.4, 0), (6.5, 0.12), (6.5, 0.9), (6.4, 1.0), (0, 1.0)], 'bleu', 24, 11.45)]
sup_ += boulons(8, 8, 5.5, 12.45, 8) + boulons(8, 8, 5.5, 10.4, 8, d=(0, -1, 0)) + [tour([(3.4, 0), (2.7, 1.2), (2.5, 2.6), (3.1, 3.6), (0, 3.6)], 'bleu', 20, 12.4)]
sup_ += [Part([(8 + r * c + o * s, y, 8 + r * s - o * c) for o in (-0.25, 0.25) for r, y in ((2.3, 12.4), (5.0, 12.4), (2.6, 15.6))], [(0, 1, 2), (5, 4, 3), (0, 3, 4, 1), (1, 4, 5, 2), (2, 5, 3, 0)], 'bleu', 20) for c, s in ((math.cos(k * math.pi / 2), math.sin(k * math.pi / 2)) for k in range(4))]
asset('support_coaster', sup_, 256, sol=None)
asset('icone_poteau', [tube([(8, 0, 8), (8, 16, 8)], 4.4, 'bleu', 28)] + bride(0, 1.0) + boulons(8, 8, 5.4, 1.0, 8) + bride(15, 1.0), 256, icone='poteau_coaster', view=B(), vignette=True)
asset('icone_support', sup_ + bride(0, 1.0) + boulons(8, 8, 5.4, 1.0, 8), 256, icone='support_coaster', view=B(), vignette=True)

bet = [slab(0.8, 0.8, 15.2, 15.2, 0, 3.0, 'beton', 0.6, 0.4)]
def ob(y0, a, y1, b_, mat):   # tronc de pyramide aux angles cassés
    ra, rb = [(8 + x, y0, 8 + z) for x, z in sup(a, a, 7, 24)], [(8 + x, y1, 8 + z) for x, z in sup(b_, b_, 7, 24)]
    return grid([ra, rb], mat, True, 40)
bet += [ob(3.0, 5.6, 11.0, 4.4, 'beton'), ob(11.0, 4.4, 13.4, 6.4, 'beton'), ob(13.4, 6.4, 14.6, 6.4, 'beton'), slab(2.3, 2.3, 13.7, 13.7, 13.6, 14.62, 'beton', 0.8, 0.02)]
bet += [slab(3.6, 3.6, 12.4, 12.4, 14.6, 15.3, 'acier', 0.4, 0.12)] + boulons(8, 8, 5.0, 15.3, 4) + [tour([(2.8, 0), (2.4, 0.7), (0, 0.7)], 'caoutchouc', 16, 15.3)]
asset('support_beton', bet, 256, icone='support_beton', view=B())

att = [tube(arc((8, 8, 8), 4.3, 0, 360, ((1, 0, 0), (0, 1, 0)), 24), 1.15, 'bleu', 10, (False, False)), tube(arc((8, 8, 8), 4.3, 0, 360, ((0, 0, 1), (0, 1, 0)), 24), 1.15, 'bleu', 10, (False, False)), tube(arc((8, 8, 8), 4.3, 0, 360, ((1, 0, 0), (0, 0, 1)), 24), 1.15, 'bleu', 10, (False, False))]
att += [lathe(np.array((8, 8, 8)) + 4.6 * np.array(d), d, [(1.5, 0), (1.5, 0.9), (1.1, 1.2), (0.8, 1.2), (0.7, 1.7), (0, 1.75)], 'acier', 6, 20) for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]
asset('attache_rail', att, 256, sol=None, icone='attache_rail', view=B(span=20))


# ------------------------------------------------------------------ moteur de chaîne (roue dentée animée à part, axe x, au nord)
def moteur(haut):
    P = [lathe((8, 8, 6.4), (0, 0, 1), [(3.4, 0), (4.0, 0.3), (4.0, 8.0), (3.5, 8.3)], 'gris', 24)]
    P += [lathe((8, 8, 7.0 + 0.95 * k), (0, 0, 1), [(4.0, 0), (4.75, 0.05), (4.75, 0.35), (4.0, 0.4)], 'gris', 24, 25) for k in range(8)]    # ailettes
    P += [lathe((8, 8, 14.6), (0, 0, 1), [(4.5, 0), (4.5, 0.9), (3.6, 1.35), (1.5, 1.35), (1.4, 1.0), (0, 1.0)], 'noir', 24), tube([(8, 8, 15.4), (8, 8, 18.4)], 1.0, 'acier', 14)]
    P += [box(5.4, 11.9, 8.2, 10.6, 14.2, 13.0, 'gris', 0.4), tube([(10.4, 13.0, 9.6), (12.4, 13.0, 9.6), (13.0, 11.6, 9.6), (13.0, 1.0, 9.6)], 0.45, 'caoutchouc', 8)]
    P += [box(3.2, 3.0, 1.2, 12.8, 13.0, 6.5, 'jaune', 0.8)] + [lathe((x, y, 1.25), (0, 0, -1), [(0.55, 0), (0.5, 0.4), (0, 0.45)], 'acier', 6, 20) for x in (4.3, 11.7) for y in (4.1, 11.9)]
    P += [box(2.6, 0, 6.6, 13.4, 1.4, 14.4, 'fonte', 0.3)] + [box(x, 1.2, 7.4, x + 1.4, 5.4, 13.6, 'fonte', 0.2) for x in (4.2, 10.4)]
    if haut:   # posé à côté du pilier : un carter monte jusqu'à la chaîne, un bloc plus haut
        P += [box(6.2, 11.5, 2.2, 9.8, 25.6, 5.8, 'jaune', 0.7), box(6.7, 20.8, -1.6, 9.3, 24.0, 5.0, 'jaune', 0.5), tube([(6.0, 22.4, -3.2), (10.0, 22.4, -3.2)], 0.7, 'acier', 12), box(5.6, 21.6, -3.8, 6.3, 23.2, 2.4, 'acier', 0.15), box(9.7, 21.6, -3.8, 10.4, 23.2, 2.4, 'acier', 0.15)]
    else: P += [box(5.6, 5.6, -3.8, 6.3, 7.2, 2.0, 'acier', 0.15), box(9.7, 5.6, -3.8, 10.4, 7.2, 2.0, 'acier', 0.15), tube([(5.4, 6.4, -3.2), (10.6, 6.4, -3.2)], 0.7, 'acier', 12)]
    return P


asset('moteur_chaine', lambda: moteur(False), 512, icone='moteur_chaine', view=B(span=27))
asset('moteur_chaine_haut', lambda: moteur(True), 512)
def pignon():
    prof, n = [], 12
    for k in range(n):
        for da, r in ((-0.30, 3.7), (-0.16, 4.9), (0.16, 4.9), (0.30, 3.7)): prof.append(((k + da) * 2 * math.pi / n, r))
    V = [(x, 8 + r * math.sin(a), 8 + r * math.cos(a)) for x in (7.35, 8.65) for a, r in prof]; m = len(prof)
    P = [Part(V, [(i, (i + 1) % m, (i + 1) % m + m, i + m) for i in range(m)], 'acier', 25)]
    P += [grid([[(x, 8 + 1.6 * math.sin(a), 8 + 1.6 * math.cos(a)) for a, r in prof], [(x, 8 + r * math.sin(a), 8 + r * math.cos(a)) for a, r in prof]], 'acier', True, 20) for x in (7.35, 8.65)]
    return P + [tube([(6.4, 8, 8), (9.6, 8, 8)], 1.9, 'fonte', 14), tube([(6.2, 8, 8), (9.8, 8, 8)], 0.8, 'chrome', 6)]
asset('chaine_roue', pignon, 128, sol=None)


# ------------------------------------------------------------------ pupitre de commande
def pupitre():
    P = [box(2.6, 0, 5.4, 13.4, 1.2, 13.6, 'noir', 0.3)]
    prof = [(5.8, 1.0), (5.8, 9.2), (3.4, 10.6), (3.0, 11.4), (12.2, 16.6), (13.2, 16.2), (13.2, 1.0)]    # (z, y) : caisson et plan incliné
    n = len(prof); V = [(x, y, z) for x in (2.2, 13.8) for z, y in prof]
    P += [Part(V, [tuple(range(n)), tuple(reversed(range(n, 2 * n)))] + [(i, i + n, (i + 1) % n + n, (i + 1) % n) for i in range(n)], 'gris', 20)]
    u, o = np.array((0, 5.2, 9.2)) / math.hypot(5.2, 9.2), np.array((0, 11.4, 3.0)); nrm = np.array((0, 9.2, -5.2)) / math.hypot(5.2, 9.2)
    at = lambda x, t, h=0: tuple(np.array((x, 0, 0)) + o + u * t + nrm * h)
    def plaque(x0, x1, t0, t1, h0, h1, mat, b=0.12):
        q = box(x0, h0, t0, x1, h1, t1, mat, b); q.v = [at(x, t, h) for x, h, t in q.v]; return q
    P += [plaque(2.8, 13.2, 0.5, 10.0, -0.1, 0.18, 'acier')]
    P += [plaque(3.5, 8.6, 5.6, 9.4, 0.1, 0.5, 'noir'), plaque(3.8, 8.3, 5.9, 9.1, 0.4, 0.56, 'ecran', 0.05)] + [plaque(4.1, 4.1 + w, t, t + 0.25, 0.5, 0.6, 'blanc', 0.02) for w, t in ((3.2, 8.5), (2.2, 7.8), (2.8, 7.1), (1.4, 6.4))]
    P += [lathe(at(5.2, 2.6, 0.1), nrm, [(1.55, 0), (1.55, 0.35), (1.25, 0.4), (1.2, 0.35), (1.15, 0.95), (0.8, 1.2), (0, 1.25)], 'led_verte', 20)] + [lathe(at(5.2, 2.6, 0.1), nrm, [(1.75, 0), (1.75, 0.3), (1.5, 0.38)], 'chrome', 20)]
    P += [lathe(at(11.0, 2.6, 0.1), nrm, [(1.9, 0), (1.9, 0.3), (0, 0.3)], 'jaune', 20), lathe(at(11.0, 2.6, 0.3), nrm, [(0.7, 0), (0.7, 0.7), (1.45, 0.9), (1.5, 1.3), (1.1, 1.65), (0, 1.75)], 'rouge', 20)]
    P += [lathe(at(8.1, 2.4, 0.1), nrm, [(0.85, 0), (0.8, 0.4), (0.3, 0.45), (0, 0.45)], 'chrome', 16), plaque(7.95, 8.25, 1.7, 3.1, 0.4, 1.5, 'acier', 0.05)]
    P += [lathe(at(x, 8.3, 0.1), nrm, [(0.55, 0), (0.55, 0.3), (0.42, 0.55), (0, 0.65)], m, 12) for x, m in ((9.8, 'led_verte'), (11.1, 'ampoule'), (12.4, 'feu'))]
    P += [q for x in (9.8, 11.1, 12.4) for q in (lathe(at(x, 6.2, 0.1), nrm, [(0.5, 0), (0.45, 0.25), (0, 0.25)], 'noir', 10), tube([at(x, 6.2, 0.2), at(x, 6.6, 1.3)], 0.16, 'chrome', 6))]
    P += [box(4.6, 2.2, 5.62, 11.4, 8.0, 5.86, 'gris', 0.08), lathe((10.6, 5.2, 5.6), (0, 0, -1), [(0.4, 0), (0.35, 0.2), (0, 0.2)], 'chrome', 10)] + [box(5.6, y, 5.5, 9.0, y + 0.25, 5.7, 'noir', 0.03) for y in (6.0, 6.6, 7.2)]
    P += [tube([(12.9, 15.8, 12.4), (12.9, 20.5, 12.6)], 0.3, 'noir', 8), lathe((12.9, 20.4, 12.6), (0, 1, 0), [(0.8, 0), (0.9, 0.2), (0.9, 1.4), (0.6, 1.9), (0, 2.0)], 'ampoule', 14)]
    return P


asset('pupitre', pupitre, 512, icone='pupitre', view=B(c=(8, 9.5, 8), span=27))


# ------------------------------------------------------------------ atelier : établi avec étau, outils et maquette de wagon
def etabli():
    P = [slab(0.2, 1.0, 15.8, 15.0, 10.4, 11.8, 'bois', 0.3, 0.2)] + [box(x, 0, z, x + 1.5, 10.5, z + 1.5, 'fonte', 0.15) for x in (0.8, 13.7) for z in (1.8, 12.7)]
    P += [box(1.6, 2.2, 2.4, 14.4, 2.9, 13.8, 'fonte', 0.1), box(9.2, 4.6, 1.9, 14.6, 10.4, 13.6, 'rouge', 0.25)] + [q for y in (4.9, 6.75, 8.6) for q in (box(9.5, y, 1.6, 14.3, y + 1.6, 2.0, 'rouge', 0.1), tube([(10.6, y + 0.9, 1.6), (10.6, y + 0.9, 1.15), (13.2, y + 0.9, 1.15), (13.2, y + 0.9, 1.6)], 0.16, 'chrome', 6))]
    P += [box(2.2, 2.9, 4.0, 6.6, 6.0, 9.0, 'bois', 0.2), roue((7.7, 4.6, 11.5), (1, 0, 0), 1.7, 1.6, 'poly_jaune', 'acier')[0], roue((7.7, 4.6, 11.5), (1, 0, 0), 1.7, 1.6, 'poly_jaune', 'acier')[1]]
    P += [box(0.4, 11.6, 14.2, 15.6, 22.4, 14.9, 'gris', 0.15)]                                                                                        # panneau perforé
    P += [tube([(x, 20.6, 14.0), (x, 15.4, 14.0)], 0.3, 'chrome', 7) for x in (2.2, 3.7, 5.2)] + [q for x, k in ((2.2, 0.85), (3.7, 0.7), (5.2, 0.55)) for q in (disc_plate((x, 20.9, 14.2), (0, 0, -1), k, 0.45, 0.1, 'chrome', 6), disc_plate((x, 15.2, 14.2), (0, 0, -1), k * 0.9, 0.45, 0.1, 'chrome', 6))]
    P += [tube([(8.4, 20.8, 13.9), (8.4, 14.6, 13.9)], 0.38, 'bois', 8), box(7.0, 20.2, 13.3, 9.8, 21.6, 14.2, 'acier', 0.2)]
    P += [q for x, m in ((11.2, 'rouge'), (12.6, 'jaune'), (14.0, 'bleu')) for q in (tube([(x, 20.8, 13.9), (x, 18.2, 13.9)], 0.5, m, 8), tube([(x, 18.2, 13.9), (x, 15.6, 13.9)], 0.16, 'chrome', 6))]
    P += [box(1.0, 11.8, 2.4, 4.6, 12.6, 5.6, 'bleu', 0.2), box(1.6, 12.4, 1.0, 4.0, 14.6, 2.6, 'bleu', 0.25), box(1.6, 12.4, 4.2, 4.0, 14.6, 5.8, 'bleu', 0.25), box(1.5, 13.4, 2.55, 4.1, 14.7, 2.85, 'acier', 0.05), box(1.5, 13.4, 3.95, 4.1, 14.7, 4.25, 'acier', 0.05)]
    P += [tube([(2.8, 13.0, -0.6), (2.8, 13.0, 4.4)], 0.4, 'acier', 8), tube([(1.2, 13.0, -0.3), (4.4, 13.0, -0.3)], 0.18, 'chrome', 6)]                                     # étau
    m = Coque(-14, 13, arrondi(10, -14, 13, 5, 4, 0.5), lisse((-14, 5), (13, 4)), lisse((-14, 16), (-1, 11.6), (5, 11.6), (13, 14.4)), 3.6, 0, 12, 3)
    au = lambda p: (9.8 + p[2] * 0.20, 11.1 + p[1] * 0.20, 7.2 - p[0] * 0.20)
    for q in m.parts('rouge', 'interieur', 'laiton', 0.9):
        q.v = [au(p) for p in q.v]; P.append(q)
        for k in ('loin', 'vers'):
            if hasattr(q, k): setattr(q, k, au(getattr(q, k)))                           # maquette
    P += [slab(6.4, 9.4, 11.0, 13.0, 11.8, 11.86, 'bleu', 0.05, 0.01)] + [tube([(7.0, 11.95, 10.2 + k), (10.4 - k * 0.6, 11.95, 10.2 + k)], 0.05, 'blanc', 4) for k in (0, 0.8, 1.6)]   # plan
    P += [tube([(13.6, 11.8, 11.6), (13.6, 16.0, 12.6), (12.0, 18.2, 9.4)], 0.22, 'noir', 7), lathe((12.0, 18.3, 9.4), (-0.25, -1, -0.45), [(0.3, 0), (0.6, 0.4), (1.5, 1.9), (1.4, 1.9)], 'noir', 16), lathe((11.8, 17.4, 9.0), (-0.25, -1, -0.45), [(0.9, 0.3), (0.6, 0.9), (0, 1.0)], 'ampoule', 12)]
    return P


asset('atelier_wagons', etabli, 1024, icone='atelier_wagons', view=B(c=(8, 11, 8), span=30))


# ------------------------------------------------------------------ canal : fibre de verre blanchie, bords roulés (courant vers -z)
prof_ = [(0.4, 13.6), (0.4, 1.2), (1.4, 0.0), (14.6, 0.0), (15.6, 1.2), (15.6, 13.6)]
creux = [(2.2, 13.2), (2.2, 5.2), (2.6, 3.8), (3.8, 3.0), (6.4, 2.7), (9.6, 2.7), (12.2, 3.0), (13.4, 3.8), (13.8, 5.2), (13.8, 13.2)]
def cuve(f, zs):
    c, h = f(8, 7, (zs[0] + zs[-1]) / 2), f(8, 14, (zs[0] + zs[-1]) / 2)
    P = [loin(grid([[f(x, y, z) for x, y in prof_] for z in zs], 'beton', smooth=35), c), vers(grid([[f(x, y, z) for x, y in creux] for z in zs], 'beton', smooth=50), h)]
    P += [tube([f(x, 13.5, z) for z in zs], 1.15, 'blanc', 10) for x in (1.2, 14.8)]
    for z in (zs[0], zs[-1]):   # tranche, visible au bout du canal
        a, b_ = [f(x, y, z) for x, y in prof_], [f(x, y, z) for x, y in creux]
        P += [loin(Part(a[:3] + b_[:5] + [a[3]] + b_[5:] + a[4:], [(0, 1, 4, 3), (1, 2, 5, 4), (2, 6, 5), (2, 8, 9, 7), (2, 7, 6), (8, 14, 11, 10), (8, 10, 9), (14, 15, 13, 12), (14, 12, 11)], 'beton', 10), c)]
    return P
asset('canal_eau', lambda: cuve(lambda x, y, z: (x, y, z), [0, 8, 16]), 256, sol=None, icone='canal_eau', view=B(pitch=34))
asset('canal_eau_pente', lambda: cuve(lambda x, y, z: (x, y + z, z), [0, 5.33, 10.67, 16]), 256, sol=None, icone='canal_eau_pente', view=B(c=(8, 15, 8), span=34, yaw=60))


# ------------------------------------------------------------------ barrière de file : poteau inox à boule, deux lisses
asset('barriere_poteau', [tour([(0, 0), (2.6, 0), (2.7, 0.2), (2.4, 0.6), (1.2, 0.9), (0.95, 1.2)], 'chrome', 18), tube([(8, 1, 8), (8, 14.6, 8)], 0.95, 'chrome', 14), tour([(0.95, 0), (1.35, 0.1), (1.35, 0.5), (0.8, 0.8), (1.1, 1.2), (1.35, 1.8), (1.1, 2.4), (0.5, 2.8), (0, 2.85)], 'laiton', 16, 14.4)], 128)
asset('barriere_cote', [tube([(8, y, 8), (8, y, 0)], 0.6, 'chrome', 10, (False, False)) for y in (12.6, 6.6)] + [tube([(8, 6.6, z), (8, 12.6, z)], 0.3, 'chrome', 7) for z in (2.0, 6.0)], 128, sol=None)
asset('icone_barriere', [q for x in (1.5, 14.5) for q in (tube([(x, 0, 8), (x, 14.6, 8)], 0.95, 'chrome', 14), ell((x, 15.6, 8), (1.3, 1.3, 1.3), 'laiton'), lathe((x, 0, 8), (0, 1, 0), [(0, 0), (2.6, 0), (2.4, 0.6), (0.95, 1.2)], 'chrome', 18))] + [tube([(1.5, y, 8), (14.5, y, 8)], 0.6, 'chrome', 10) for y in (12.6, 6.6)] + [tube([(x, 6.6, 8), (x, 12.6, 8)], 0.3, 'chrome', 7) for x in (4.7, 8, 11.3)], 128, icone='barriere_file', view=B(span=22), vignette=True)


# ------------------------------------------------------------------ guichet, chariots
def auvent(x0, m):
    """Lé de store, dessus et dessous."""
    f = lambda e: grid([[(x0, y - e, z), (x0 + 1.52, y - e, z)] for y, z in ((25.4, 9.0), (24.4, 2.0), (23.0, -1.6), (21.7, -2.0))], m, smooth=60)
    return [loin(f(0), (x0, 0, 12)), vers(f(0.12), (x0, 0, 12))]


def guichet():
    P = [box(0.6, 0, 1.4, 15.4, 1.0, 15.0, 'bois', 0.2), box(1.0, 0.8, 1.8, 15.0, 9.6, 14.8, 'rouge', 0.3)] + [box(x, 2.0, 1.5, x + 3.6, 8.6, 1.95, 'blanc', 0.15) for x in (1.9, 6.2, 10.5)] + [box(x + 0.5, 2.5, 1.35, x + 3.1, 8.1, 1.6, 'rouge', 0.1) for x in (1.9, 6.2, 10.5)]
    P += [slab(0.2, 0.2, 15.8, 15.2, 9.6, 10.5, 'bois', 0.4, 0.2)] + [box(x, 10.4, z, x + 1.1, 23.0, z + 1.1, 'blanc', 0.15) for x in (1.0, 13.9) for z in (1.8, 13.6)]
    P += [box(2.0, 10.5, 14.0, 14.0, 23.0, 14.5, 'rouge', 0.1), box(1.2, 10.5, 2.9, 1.6, 23.0, 13.6, 'rouge', 0.05), box(14.4, 10.5, 2.9, 14.8, 23.0, 13.6, 'rouge', 0.05)]
    P += [box(2.1, 13.4, 2.2, 13.9, 22.6, 2.4, 'verre', 0.03), box(2.0, 13.1, 2.0, 14.0, 13.6, 2.7, 'laiton', 0.08)]
    P += [box(0.4, 22.8, 1.0, 15.6, 24.2, 15.2, 'blanc', 0.3)] + [q for k, x0 in enumerate(0.4 + 1.52 * np.arange(10)) for q in auvent(x0, 'toile_rouge' if k % 2 else 'toile')]
    P += [box(3.2, 24.6, 3.2, 12.8, 29.0, 4.2, 'jaune', 0.3), box(3.7, 25.1, 2.95, 12.3, 28.5, 3.3, 'rouge', 0.1)] + texte('TICKETS', 8, 26.2, 2.9, 1.35, 'blanc') + [ell((x, y, 2.95), (0.32, 0.32, 0.25), 'ampoule', 8, 5) for x in np.linspace(3.5, 12.5, 8) for y in (24.85, 28.75)]
    P += [box(9.6, 10.5, 5.0, 12.8, 13.0, 7.6, 'noir', 0.3), box(9.9, 11.4, 4.75, 12.5, 12.7, 5.05, 'ecran', 0.03), tour([(1.2, 0), (1.2, 0.8), (0, 0.8)], 'papier', 14, 10.5, (4.6, 5.6))]
    return P


def texte(t, cx, y, z, h, mat, ep=0.18):
    """Lettres en relief, face au nord."""
    cu = bpy.data.curves.new('t', 'FONT'); cu.body = t; cu.size = h * 1.38; cu.align_x = 'CENTER'; cu.resolution_u = 2; cu.extrude = 0
    o = bpy.data.objects.new('t', cu); bpy.context.collection.objects.link(o)
    bpy.context.view_layer.update()
    me = o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
    V, F = [(v.co.x, v.co.y) for v in me.vertices], [tuple(p.vertices) for p in me.polygons]
    bpy.data.objects.remove(o)
    return [loin(Part([(cx - x, y + yy, z - ep) for x, yy in V], F, mat, 10), (cx, y, z + 99))]


def chariot(corps, bande, lettres, haut, toile, garniture):
    P = [box(1.6, 5.0, 2.0, 14.4, 11.4, 14.0, corps, 0.5), box(1.2, 11.2, 1.6, 14.8, 12.1, 14.4, 'laiton', 0.25), box(1.4, 4.6, 1.8, 14.6, 5.3, 14.2, 'laiton', 0.2), box(3.0, 6.4, 1.8, 13.0, 10.2, 2.1, bande, 0.12)] + texte(lettres, 8, 7.6, 1.78, 1.3 if len(lettres) < 8 else 1.05, corps)
    for x in (0.9, 15.1):   # grandes roues à rayons
        P += [tube([(x, 4.0 + 3.7 * math.sin(a), 10.2 + 3.7 * math.cos(a)) for a in np.linspace(0, 2 * math.pi, 21)], 0.38, 'laiton', 7, (False, False)), tube([(x - 0.5, 4.0, 10.2), (x + 0.5, 4.0, 10.2)], 0.8, 'laiton', 12)] + [tube([(x, 4.0, 10.2), (x, 4.0 + 3.6 * math.sin(a), 10.2 + 3.6 * math.cos(a))], 0.17, 'blanc', 5) for a in np.linspace(0, 2 * math.pi, 11)[:-1]]
    P += [tube([(x, 5.0, 3.6), (x, 0.6, 3.6)], 0.5, 'laiton', 8) for x in (3.0, 13.0)] + [tour([(0.7, 0), (0.9, 0.2), (0.6, 0.7)], 'caoutchouc', 10, 0, (x, 3.6)) for x in (3.0, 13.0)] + [tube([(2.4, 10.4, 14.0), (2.4, 11.0, 17.0), (13.6, 11.0, 17.0), (13.6, 10.4, 14.0)], 0.42, 'laiton', 8)]
    P += [tube([(x, 12.0, z), (x, haut, z)], 0.36, 'laiton', 8) for x in (2.3, 13.7) for z in (2.7, 13.3)] + garniture
    P += rayures(8, 8, [(0.3, 0.3, haut + 5.0), (4.2, 4.0, haut + 3.7), (7.6, 7.2, haut + 1.5), (8.9, 8.5, haut + 0.2), (8.9, 8.5, haut - 1.3)], toile, 3, 12) + [ell((8, haut + 5.4, 8), (0.7, 0.8, 0.7), 'laiton', 12, 8)]
    return P


vitre = lambda y0, y1: [box(2.5, y0, 2.6, 13.5, y1, 2.72, 'verre', 0.01)] if False else []
def popcorn():
    g = [slab(2.6, 3.0, 13.4, 13.0, 12.0, 14.4, 'popcorn', 1.0, 0.8)] + [ell((3.6 + 1.5 * i + (j % 2) * 0.7, 14.3 + 0.7 * math.sin(i * 2.1 + j * 1.3), 4.0 + 1.6 * j), (1.05, 0.85, 1.05), 'popcorn', 8, 5) for i in range(7) for j in range(6)]
    g += [tube([(8, 23.6, 8), (8, 20.4, 8)], 0.3, 'chrome', 8), tour([(0, 0), (2.0, 0), (2.4, 0.5), (2.5, 2.4), (2.2, 2.8), (0, 2.9)], 'chrome', 20, 18.0)] + [ell((8 + 2.0 * math.cos(a), 17.3 - 0.4 * k, 8 + 2.0 * math.sin(a)), (0.6, 0.5, 0.6), 'popcorn', 7, 4) for k, a in enumerate(np.linspace(0, 6, 6))]
    return chariot('rouge', 'blanc', 'POPCORN', 23.4, ('toile_rouge', 'toile'), g)
def barbe():
    g = [tour([(0, 0), (4.4, 0), (4.9, 0.6), (5.0, 2.6), (4.7, 2.8), (4.4, 1.0), (1.2, 0.8), (1.1, 2.0), (0, 2.2)], 'chrome', 26, 12.0)]
    for x, z, y, m in ((4.6, 5.2, 17.4, 'barbapapa'), (11.4, 5.2, 17.8, 'barbapapa_bleue'), (8.0, 11.6, 19.0, 'barbapapa')):
        g += [tube([(x, 12.2, z), (x, y + 1, z)], 0.2, 'blanc', 6)] + [ell((x + 0.7 * math.cos(k * 2.4), y + 0.5 * k, z + 0.7 * math.sin(k * 2.4)), (1.7 - 0.12 * k, 1.5, 1.7 - 0.12 * k), m, 10, 7) for k in range(5)]
    return chariot('blanc', 'rouge', 'BARBAPAPA', 24.4, ('toile_rose', 'toile'), g)


asset('guichet', guichet, 1024, icone='guichet', view=B(c=(8, 14.5, 7), span=35, pitch=14))
asset('stand_popcorn', popcorn, 1024, icone='stand_popcorn', view=B(c=(8, 14, 8), span=34, pitch=14))
asset('stand_barbe_a_papa', barbe, 1024, icone='stand_barbe_a_papa', view=B(c=(8, 14.5, 8), span=35, pitch=14))


# ------------------------------------------------------------------ panneau, lampion, ballons
def panneau():
    P = [tube([(8, 0, 9), (8, 15.4, 9)], 0.75, 'fonte', 12), lathe((8, 0, 9), (0, 1, 0), [(0, 0), (2.8, 0), (2.8, 0.5), (1.4, 0.9), (1.0, 1.8), (0.75, 2.0)], 'fonte', 18), lathe((8, 15.2, 9), (0, 1, 0), [(0.75, 0), (1.2, 0.3), (0.7, 0.8), (0.9, 1.3), (0, 2.2)], 'laiton', 14)]
    for y, d, m, t in ((10.9, 1, 'rouge', 'LE PARC'), (6.9, -1, 'bleu', 'SENSATIONS')):
        q = [(8 - d * 6.6, y), (8 + d * 5.4, y), (8 + d * 7.9, y + 1.55), (8 + d * 5.4, y + 3.1), (8 - d * 6.6, y + 3.1)]
        for z0, z1, k, mm in ((7.2, 8.2, 0, 'blanc'), (7.0, 7.25, 0.35, m)):
            c = (8, y + 1.55); V = [(c[0] + (x - c[0]) * (1 - k / 7), c[1] + (yy - c[1]) * (1 - k / 1.7), z) for z in (z0, z1) for x, yy in q]
            P += [Part(V, [(0, 1, 2, 3, 4), (9, 8, 7, 6, 5)] + [(i, i + 5, (i + 1) % 5 + 5, (i + 1) % 5) for i in range(5)], mm, 15)]
        P += texte(t, 8 - d * 0.4, y + 0.95, 6.9, 1.5 if len(t) < 8 else 1.25, 'blanc', 0.06)
    return P


asset('panneau_parc', panneau, 512, icone='panneau_parc', view=B(span=21, yaw=20, pitch=12))
def lampion(y):
    P, n, k = [], 16, 9
    prof = [(1.6, 0.0)] + [(1.6 + 2.6 * math.sin(math.pi * (i + 0.5) / k) ** 0.75 + (0.16 if i % 1 == 0 else 0), 0.35 + 6.4 * (i + 0.5) / k) for i in range(k)] + [(1.6, 7.1)]
    fin = [prof[0]]
    for a, b_ in zip(prof[1:-1], prof[2:]): fin += [a, ((a[0] + b_[0]) / 2 - 0.22, (a[1] + b_[1]) / 2)]
    P += [tour(fin + [prof[-1]], 'papier', n, y), tour([(0, -0.3), (1.7, -0.3), (1.8, 0.2), (1.5, 0.3)], 'bois', 14, y), tour([(1.5, 6.9), (1.8, 7.0), (1.7, 7.5), (0, 7.5)], 'bois', 14, y)]
    P += [tube([(8, y - 0.3, 8), (8, y - 0.8, 8)], 0.14, 'laiton', 6), lathe((8, y - 0.7, 8), (0, -1, 0), [(0.2, 0), (0.45, 0.3), (0.38, 1.0 if y > 2 else 0.2), (0, 1.0 if y > 2 else 0.2)], 'laiton', 8)]
    return P
asset('lampion', lambda: lampion(1.0) + [tube([(8, 8.4, 8), (8, 9.4, 8)], 0.2, 'laiton', 6)], 256, icone='lampion', view=B(c=(8, 4.6, 8), span=13))
asset('lampion_suspendu', lambda: lampion(3.4) + [tube([(8, 10.8, 8), (8, 16, 8)], 0.16, 'laiton', 6)], 256, sol=None)
for nom in ('rouge', 'jaune', 'bleu'):
    m = 'ballon_' + nom
    P = [lathe((8, 6.0, 8), (0, 1, 0), [(0.35, 0.0), (0.9, 0.5), (2.6, 2.2), (4.1, 4.6), (4.6, 6.8), (4.2, 8.9), (3.0, 10.4), (1.5, 11.1), (0, 11.3)], m, 20, 80), lathe((8, 6.1, 8), (0, -1, 0), [(0.35, 0), (0.7, 0.6), (0.6, 0.75), (0, 0.6)], m, 8), tube(bezier((8, 5.5, 8), (8.7, 3.6, 8.3), (7.3, 1.8, 7.7), (8, 0, 8), 8), 0.09, 'corde', 4)]
    asset(m, P, 256, icone=m, view=B(span=19))


# ------------------------------------------------------------------ icônes des rails et des outils
def voie(rail, traverse, plus=()):
    P = [tube([(x, 9, z) for z in (-4, 8, 20)], 1.15, rail, 14) for x in (2.6, 13.4)] + [tube([(8, 2.6, z) for z in (-4, 8, 20)], 2.0, rail, 18)]
    for z in (-1, 5, 11, 17): P += [tube([(2.6, 8.8, z), (8, 3.0, z)], 0.7, traverse, 8), tube([(13.4, 8.8, z), (8, 3.0, z)], 0.7, traverse, 8), tube([(2.6, 8.8, z), (13.4, 8.8, z)], 0.6, traverse, 8)]
    return P + list(plus)
def bassin(bord): return [grid([[(x, y, z) for x, y in ((0, 11), (0.2, 4), (1.6, 1.6), (4, 0.8), (12, 0.8), (14.4, 1.6), (15.8, 4), (16, 11))] for z in (-4, 8, 20)], 'beton'), grid([[(x, y, z) for x, y in ((-1.2, 11), (-1.2, 0), (1, -1.6), (15, -1.6), (17.2, 0), (17.2, 11))] for z in (-4, 8, 20)], 'beton', smooth=20), box(0.2, 5.2, -4, 15.8, 5.8, 20, 'ecran', 0.02)] + [tube([(x, 11, z) for z in (-4, 8, 20)], 1.3, bord, 12) for x in (-0.6, 16.6)]
V = dict(c=(8, 6, 8), span=30, yaw=38, pitch=34)
for nom, P in (('rail_parcours', voie('rouge', 'rouge')), ('rail_station', voie('rouge', 'bleu')), ('rail_depot', voie('gris', 'acier')),
               ('rail_frein', voie('rouge', 'jaune', [box(x, 7.2, z, x + 0.7, 10.4, z + 5, 'fonte', 0.15) for x in (6.6, 8.7) for z in (-1, 9)])),
               ('rail_eau', [tube([(8, 5, z) for z in (-4, 8, 20)], 3.2, 'bleu', 20)] + [box(6.4, 8.0, z, 9.6, 8.7, z + 1.5, 'acier', 0.15) for z in np.arange(-3.8, 19, 2.3)] + [tube([(6.9, 8.4, z), (9.1, 8.4, z)], 0.5, 'chrome', 8) for z in np.arange(-1.9, 19, 2.3)]),
               ('rail_glisse', bassin('blanc')), ('rail_station_eau', bassin('bleu')), ('rail_depot_eau', bassin('gris'))):
    asset(nom, P, 64, vignette=True, view=V)
asset('outil_inclinaison', [box(0, 4, 6.4, 16, 8.4, 9.6, 'jaune', 0.5), box(0.6, 5, 6.2, 15.4, 7.6, 6.5, 'noir', 0.1), box(5.4, 5.3, 6.0, 10.6, 7.3, 6.3, 'ecran', 0.05), tube([(1.6, 6.3, 6.1), (4.2, 6.3, 6.1)], 0.7, 'led_verte', 10), tube([(11.8, 6.3, 6.1), (14.4, 6.3, 6.1)], 0.7, 'led_verte', 10),
      spin_x(box(0.2, 8.4, 6.6, 1.8, 9.4, 9.4, 'noir', 0.2), 0, 8, 8), lathe((8, 8.2, 8), (0, 1, 0), [(2.4, 0), (2.4, 1.2), (1.8, 1.5), (0, 1.5)], 'acier', 20)] + texte('12.5', 8, 5.75, 5.95, 1.3, 'blanc', 0.05), 64, vignette=True, view=B(c=(8, 6.4, 8), span=20, yaw=28, pitch=22))
def maillons():
    P = []
    for k in range(6):
        y = 1.2 + 2.6 * k
        P += [tube([(5.4, y, 8), (10.6, y, 8)], 0.95, 'chrome', 12), tube([(4.6, y, 8), (11.4, y, 8)], 0.42, 'acier', 8)]
        if k < 5: P += [slab(-1.05, -1.0, 1.05, 3.6, 0, 0.5, 'acier', 1.0, 0.1) for _ in ()] + [Part([(x, y + py, 8 + pz) for x in (x0, x0 + 0.45) for pz, py in [(1.05 * math.cos(a), 1.05 * math.sin(a) + (2.6 if math.sin(a) > 0 else 0)) for a in np.linspace(0, 2 * math.pi, 15)[:-1] + 0.1]], [tuple(range(14)), tuple(reversed(range(14, 28)))] + [(i, i + 14, (i + 1) % 14 + 14, (i + 1) % 14) for i in range(14)], 'acier', 20) for x0 in ((4.6, 11.0) if k % 2 else (5.2, 10.4))]
    return P
asset('chaine_montee', maillons, 64, vignette=True, view=B(span=19, yaw=40, pitch=18))
