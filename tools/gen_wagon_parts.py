# Pièces des wagons personnalisables (atelier). Exécuté à la fin de gen_coaster.py (w, tex, b, A, M, BB, json, math disponibles).
# Une seule pièce-objet `wagon_piece` ; son modèle dépend de custom_model_data :
#   100+style coque (wagon)   150+style coque (tête)   200+style sièges   300+style roues   401 barre en T
#   501..504 motifs (rayures, écailles, flammes, damier)   600 châssis
# Les faces avec tintindex 0 prennent la couleur de la coque, tintindex 1 la couleur d'accent (voir WagonPieceColors côté client).
WAG = json.load(open(os.path.join(BB, 'wagon.json'), encoding='utf8'))['elements']
WTEX = b('wagon')
def tc(f, t, tx, ti=None, top=None):
    faces = {d: {'uv': [0, 0, 16, 16], 'texture': tx} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
    if ti is not None:
        for fc in faces.values(): fc['tintindex'] = ti
    return {'from': f, 'to': t, 'faces': faces}
def tr(e, angle, axis, origin): e['rotation'] = {'angle': angle, 'axis': axis, 'origin': origin}; return e
def named(*prefixes): return [e for e in WAG if e.get('name', '').startswith(prefixes)]

tex('block/coque', lambda x, y: (206, 206, 206) if x in (0, 15) or y in (0, 15) else (222, 222, 222) if (x * 7 + y * 3) % 11 == 0 else (240, 240, 240))
tex('block/siege_cuir', lambda x, y: (70, 70, 80) if y % 5 == 0 or x % 8 == 0 else (38, 38, 44))
tex('block/noir', lambda x, y: (24, 24, 28))
tex('block/rouge', lambda x, y: (190, 30, 42))
tex('block/vitre', lambda x, y: (70, 110, 150) if (x + y) % 6 else (110, 150, 190))
tex('block/jaune_roue', lambda x, y: (240, 196, 40) if (x // 3 + y // 3) % 2 else (200, 150, 20))
tex('block/bois', lambda x, y: (186, 154, 110) if y % 4 == 0 else (230, 204, 160) if (x * 5 + y) % 9 else (210, 180, 132))
def cut(x, y):
    d = max(abs(x - 7.5), abs(y - 7.5))
    return (176, 140, 92) if int(d) % 3 == 0 else (232, 204, 156)
tex('block/bois_coupe', cut)
P = {}  # cmd -> modèle

# ---- coques
def tub(tx, ti, ta, wall=21):
    e = [tc([-2, 12, -6], [18, 13.5, 21], tx, ti), tc([-2, 13.5, -6], [-0.5, wall, 20], tx, ti), tc([16.5, 13.5, -6], [18, wall, 20], tx, ti),
         tc([-0.5, 13.5, -6], [16.5, 22, -4.5], tx, ti), tc([-0.5, 13.5, 19.5], [16.5, 19, 21], tx, ti)]
    return e + [tc([-2.4, 20.6, -6.4], [-0.2, 21.8, 20.4], tx, ta), tc([16.2, 20.6, -6.4], [18.4, 21.8, 20.4], tx, ta), tc([-2.45, 21.55, -6.45], [18.45, 22.85, -4.25], tx, ta)]
H, M0 = 'coque', 'coque'
def hull(style, head):
    e = tub('#h', 0, 1)
    if style == 0 and head:
        e += [tc([0, 12, 21], [16, 17, 25], '#h', 0), tc([2, 12.5, 25], [14, 16, 28], '#h', 0), tc([5, 17, 21], [11, 19, 23], '#h', 1)]
    if style == 1:
        e += [tc([-2.7, 12.2, -5.5], [-2, 16.2, 20.5], '#h', 0), tc([18, 12.2, -5.5], [18.7, 16.2, 20.5], '#h', 0),
              tc([-2.75, 16.2, -5.5], [-2.3, 16.8, 20.5], '#h', 1), tc([18.3, 16.2, -5.5], [18.75, 16.8, 20.5], '#h', 1)]
        if head:
            e += [tc([-1, 12, 21], [17, 17.5, 24], '#h', 0), tc([1, 12.5, 24], [15, 16.5, 27.5], '#h', 0), tc([3, 13, 27.5], [13, 15.5, 30.5], '#h', 0),
                  tc([0.5, 19, 17], [15.5, 24.5, 18.5], '#v')]
    if style == 2:
        if head:
            e += [tc([4, 14, 21], [12, 24, 24], '#h', 0), tc([3, 20, 24], [13, 27, 30], '#h', 0), tc([4, 20, 30], [12, 24, 32], '#h', 0),
                  tc([3, 27, 25], [5, 31, 27.5], '#h', 1), tc([11, 27, 25], [13, 31, 27.5], '#h', 1),
                  tc([2.6, 23.5, 27.5], [3.2, 26, 29], '#w'), tc([12.8, 23.5, 27.5], [13.4, 26, 29], '#w'),
                  tc([2.6, 24, 28.2], [3.3, 25.2, 28.8], '#k'), tc([12.7, 24, 28.2], [13.4, 25.2, 28.8], '#k'),
                  tc([5, 20.6, 31.6], [11, 21.4, 32], '#r'), tc([5, 20, 30.5], [6.2, 21, 31.8], '#w'), tc([9.8, 20, 30.5], [11, 21, 31.8], '#w')]
        else:
            e += [tc([-2.2, 21, -6.2], [18.2, 22.4, -5], '#h', 1)]
    if style == 3:
        e += [tc([-2, 21, -6], [2.5, 23.8, 20], '#h', 0), tc([13.5, 21, -6], [18, 23.8, 20], '#h', 0), tc([1, 23.6, -6], [3.5, 25.2, 20], '#h', 0), tc([12.5, 23.6, -6], [15, 25.2, 20], '#h', 0)]
        if head:
            e += [tc([-2, 12, 21], [18, 24.5, 25], '#h', 0), tc([1.5, 21, 25], [6.5, 26.5, 26.2], '#w'), tc([9.5, 21, 25], [14.5, 26.5, 26.2], '#w'),
                  tc([3.5, 22.5, 26.2], [5.5, 24.5, 26.8], '#k'), tc([10.5, 22.5, 26.2], [12.5, 24.5, 26.8], '#k'), tc([6.2, 17.5, 25], [9.8, 20.5, 27.5], '#k'),
                  tc([2.5, 14.2, 25], [13.5, 17, 26.1], '#r'), tc([4, 16, 26.1], [6.5, 17.2, 26.5], '#w'), tc([9.5, 16, 26.1], [12, 17.2, 26.5], '#w')]
    if style == 4:
        for r in range(3):
            y0 = 13.5 + 3 * r
            e += [tc([-2.7 + 0.3 * (r % 2), y0, -6.2], [-0.3, y0 + 3, 20.4], '#b', 0), tc([16.3, y0, -6.2], [18.7 - 0.3 * (r % 2), y0 + 3, 20.4], '#b', 0)]
        if head:
            front = tc([-2, 12, 21], [18, 22, 23.5], '#b', 0)
            front['faces']['south'] = {'uv': [0, 0, 16, 16], 'texture': '#c', 'tintindex': 0}
            e.append(front)
    return e
for style in range(5):
    for head in (False, True):
        P[(150 if head else 100) + style] = {'textures': {'h': b('coque'), 'b': b('bois'), 'c': b('bois_coupe'), 'v': b('vitre'), 'w': b('blanc'), 'k': b('noir'), 'r': b('rouge'), 'particle': b('coque')},
                                            'elements': hull(style, head)}
# remplace #h par la bonne texture pour le tronc (bois teinté) et le reste (coque teintée)
for k in (104, 154):
    for e in P[k]['elements']:
        for f in e['faces'].values():
            if f['texture'] == '#h': f['texture'] = '#b'

# ---- sièges (4 places : 2 rangées de 2, x = 0,6..7,4 / 8,6..15,4 ; dossiers à z = 7,2 et -4)
HINGE = [(4, 8), (12, 8), (4, -3.2), (12, -3.2)]
post = lambda hx, hz, y0: tc([hx - 1.5, y0, hz - 1.5], [hx + 1.5, 29.4, hz + 1.5], '#m')
seats0 = named('seat_') + [post(hx, hz, 27.4) for hx, hz in HINGE]
for e in seats0: e.setdefault('faces', {})
seats1 = []
for zc0, zc1, zb0, zb1 in ((8.8, 15.2, 7.2, 8.8), (-2.4, 4, -4, -2.4)):
    seats1 += [tc([0.6, 13.5, zc0], [15.4, 17, zc1], '#s'), tc([0.6, 15, zb0], [15.4, 25, zb1], '#s'), tc([7.6, 17, zc0 + 0.2], [8.4, 19, zc1 - 0.2], '#m')]
seats1 += [post(hx, hz, 25) for hx, hz in HINGE]
seats2 = []
for xo in (0.6, 8.6):
    for zc0, zc1, zb0, zb1 in ((8.8, 15.2, 7.2, 8.8), (-2.4, 4, -4, -2.4)):
        seats2 += [tc([xo, 13.5, zc0], [xo + 6.8, 17, zc1], '#s'), tc([xo, 15, zb0], [xo + 6.8, 27, zb1], '#s'),
                   tc([xo, 16, zc0], [xo + 1, 24, zc0 + 4.2], '#s'), tc([xo + 5.8, 16, zc0], [xo + 6.8, 24, zc0 + 4.2], '#s'),
                   tc([xo + 1, 24, zb0 - 0.4], [xo + 5.8, 28.2, zb1 + 0.3], '#s')]
seats2 += [post(hx, hz, 28) for hx, hz in HINGE]
P[200] = {'textures': {'0': WTEX, 'm': b('moteur_corps'), 's': b('siege_cuir'), 'particle': WTEX}, 'elements': seats0}
P[201] = {'textures': {'0': WTEX, 'm': b('moteur_corps'), 's': b('siege_cuir'), 'particle': WTEX}, 'elements': seats1}
P[202] = {'textures': {'0': WTEX, 'm': b('moteur_corps'), 's': b('siege_cuir'), 'particle': WTEX}, 'elements': seats2}

# ---- roues
def wheels(tyre, hub):
    out = []
    for zc in (19.5, -3.5):
        for x0, x1 in ((0.2, 3.6), (12.4, 15.8)):
            for top in (False, True):
                y0, y1 = (9, 12.2) if top else (4.3, 7.5)
                a = tc([x0, y0, zc - 3.2], [x1, y1, zc + 3.2], tyre)
                out += [a, tr(tc([x0, y0, zc - 3.2], [x1, y1, zc + 3.2], tyre), 45, 'x', [8, (y0 + y1) / 2, zc]), tc([x0 + 0.8, (y0 + y1) / 2 - 0.9, zc - 0.9], [x1 - 0.8, (y0 + y1) / 2 + 0.9, zc + 0.9], hub)]
    return out
P[300] = {'textures': {'0': WTEX, 'particle': WTEX}, 'elements': named('wheel_', 'bolt_')}
P[301] = {'textures': {'k': b('noir'), 'm': b('moteur_corps'), 'particle': b('noir')}, 'elements': wheels('#k', '#m')}
P[302] = {'textures': {'y': b('jaune_roue'), 'm': b('moteur_corps'), 'particle': b('jaune_roue')}, 'elements': wheels('#y', '#m')}
P[600] = {'textures': {'0': WTEX, 'particle': WTEX}, 'elements': named('bogie_', 'coupler', 'bumper', 'lamp_', 'plate_')}

# ---- barre en T
P[401] = {'textures': {'m': b('barre_metal'), 'p': b('barre_pad'), 'particle': b('barre_metal')}, 'elements': [
    tc([7, 7.4, 7], [9, 9.4, 9], '#m'), tc([7.4, 7.4, 8], [8.6, 8.8, 13], '#m'), tc([4.5, 3.4, 12.4], [11.5, 8.8, 14.6], '#p')]}

# ---- motifs (sur les deux flancs : x = -2 et x = 18)
def both(f, t, ti=1):  # le même élément sur le flanc opposé (miroir autour de x = 8)
    return [tc(f, t, '#h', ti), tc([16 - t[0], f[1], f[2]], [16 - f[0], t[1], t[2]], '#h', ti)]
mot = {1: both([-2.25, 15.6, -5.2], [-2, 17.2, 19.2])}
mot[2] = []
for row in range(3):
    for col in range(7):
        z0 = -5 + col * 3.5 + (1.75 if row % 2 else 0)
        if z0 + 2.9 > 19.5: continue
        mot[2] += both([-2.2, 14.2 + row * 2.2, z0], [-2, 14.2 + row * 2.2 + 1.7, z0 + 2.9])
mot[3] = []
for i in range(8):
    mot[3] += both([-2.2, 14.2, -5 + 3 * i], [-2, 14.2 + 1.2 + 4.8 * (1 - abs(i - 3) / 4.6), -5 + 3 * i + 2.6])
mot[4] = []
for r in range(2):
    for c in range(9):
        if (r + c) % 2 == 0: mot[4] += both([-2.2, 15 + r * 2, -5.2 + c * 2.7], [-2, 17 + r * 2, -5.2 + (c + 1) * 2.7])
for k, els in mot.items(): P[500 + k] = {'textures': {'h': b('coque'), 'particle': b('coque')}, 'elements': els}

# ---- écriture des modèles
overrides = []
for cmd, m in sorted(P.items(), key=lambda kv: kv[0] if isinstance(kv[0], int) else 0):
    w(f'{A}/models/item/piece_{cmd}.json', m)
    overrides.append({'predicate': {'custom_model_data': cmd}, 'model': f'{M}:item/piece_{cmd}'})
w(f'{A}/models/item/wagon_piece.json', {'textures': {'particle': b('coque')}, 'elements': [], 'overrides': overrides})

# ---- objets wagons personnalisés (icône = wagon classique) et bloc Atelier
item('wagon_perso_tete', f'{M}:item/wagon_tete')
item('wagon_perso', f'{M}:item/wagon')
w(f'{A}/models/block/atelier_wagons.json', {'textures': {'t': b('bois'), 'm': b('moteur_corps'), 'r': b('rouge'), 'k': b('noir'), 'y': b('jaune_roue'), 'particle': b('bois')}, 'elements': [
    tc([0, 11, 0], [16, 13, 16], '#t'), tc([0, 0, 0], [3, 11, 3], '#m'), tc([13, 0, 0], [16, 11, 3], '#m'), tc([0, 0, 13], [3, 11, 16], '#m'), tc([13, 0, 13], [16, 11, 16], '#m'),
    tc([0, 5, 0], [16, 6.5, 16], '#m'),
    tc([3, 13, 4], [13, 15, 12], '#r'), tc([3, 15, 4], [5, 17, 12], '#r'), tc([11, 15, 4], [13, 17, 12], '#r'), tc([3, 13, 3], [13, 14, 4], '#y'),
    tc([4, 12.8, 3.2], [6, 14, 4.8], '#k'), tc([10, 12.8, 3.2], [12, 14, 4.8], '#k'), tc([4, 12.8, 11.2], [6, 14, 12.8], '#k'), tc([10, 12.8, 11.2], [12, 14, 12.8], '#k')]})

exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gen_meshes.py'), encoding='utf8').read())
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gen_acier.py'), encoding='utf8').read())
