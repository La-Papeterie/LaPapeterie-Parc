# Modèles et textures du coaster (exécuté à la fin de gen_assets.py, qui fournit w, tex, item, bs, b, A, M).
# Les modèles viennent de Blockbench : tools/blockbench/<nom>.bbmodel (source) et <nom>.json (export Java).
# La texture est extraite du .bbmodel ; pour retoucher un modèle, ouvre le .bbmodel, réexporte le .json au même endroit.
import base64, glob, json, math, os

BB = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'blockbench')
WAGONS = ('wagon_tete', 'wagon')
# présentation des wagons (modèle 3D ~ 22 x 23 x 33 px, rail à y = 8) en main, au sol, dans l'inventaire
WAGON_DISPLAY = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -3, 0], 'scale': [0.4, 0.4, 0.4]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.25, 0.25, 0.25]},
    'fixed': {'rotation': [0, 90, 0], 'translation': [0, -3, 0], 'scale': [0.4, 0.4, 0.4]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 0, 0], 'scale': [0.3, 0.3, 0.3]},
    'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 0, 0], 'scale': [0.3, 0.3, 0.3]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, -1, 0], 'scale': [0.3, 0.3, 0.3]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, -1, 0], 'scale': [0.3, 0.3, 0.3]}}

for src in sorted(glob.glob(os.path.join(BB, '*.bbmodel'))):
    name = os.path.splitext(os.path.basename(src))[0]
    project = json.load(open(src, encoding='utf8'))
    data = project['textures'][0]['source'].split(',', 1)[1]
    os.makedirs(f'{A}/textures/block', exist_ok=True)
    open(f'{A}/textures/block/{name}.png', 'wb').write(base64.b64decode(data))
    model = json.load(open(os.path.join(BB, name + '.json'), encoding='utf8'))
    model['textures'] = {'0': b(name), 'particle': b(name)}
    model.pop('credit', None)
    if name in WAGONS:  # supports des charnières des barres de sécurité, posés sur les appuie-têtes
        dark = {'uv': [7.6875, 9.5, 8.9375, 9.625], 'texture': '#0'}
        for hx, hz in ((4, 8), (12, 8), (4, -3.2), (12, -3.2)):
            model['elements'].append({'name': f'barre_support_{hx}_{hz}', 'from': [hx - 1.5, 27.4, hz - 1.5], 'to': [hx + 1.5, 29.4, hz + 1.5],
                                      'faces': {f: dict(dark) for f in ('north', 'east', 'south', 'west', 'up', 'down')}})
    if name in WAGONS:
        model['display'] = WAGON_DISPLAY
        w(f'{A}/models/item/{name}.json', model)
    else:
        w(f'{A}/models/block/{name}.json', model)

bs('support_coaster', {'variants': {'': {'model': b('support_coaster')}}})
item('support_coaster')
bs('poteau_coaster', {'variants': {'axis=y': {'model': b('poteau_coaster')}, 'axis=x': {'model': b('poteau_coaster'), 'x': 90, 'y': 90},
                                   'axis=z': {'model': b('poteau_coaster'), 'x': 90}}})
item('poteau_coaster')
bs('moteur_chaine', {'variants': {f'facing={d},high={h}': {'model': b('moteur_chaine_haut' if h == 'true' else 'moteur_chaine'), **r}
                                  for d, r in (('north', {}), ('east', {'y': 90}), ('south', {'y': 180}), ('west', {'y': 270}), ('up', {'x': 270}), ('down', {'x': 90}))
                                  for h in ('false', 'true')}})
item('moteur_chaine')
for nm in ('pupitre', 'atelier_wagons'):
    bs(nm, {'variants': {f'facing={d}': {'model': b(nm), **({'y': y} if y else {})}
                         for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    item(nm)

# rails : texture blanche, teintée par le rendu (couleur unie du colorant)
tex('block/blanc', lambda x, y: (255, 255, 255))
# chaîne de montée : maillons gris, simples
tex('block/chaine', lambda x, y: (70, 72, 78) if y in (0, 15) or x % 8 in (0, 7) else (150, 154, 160) if y in (1, 2) else (120, 124, 130))

# icônes (16 x 16, contour sombre, aplats)
OUT = (30, 30, 34)
def rail_icon(tie):
    def f(x, y):
        d = x + y - 15  # deux rails en diagonale (d = -3 et d = 3), traverses entre les deux
        if abs(d + 3) <= 0.5 or abs(d - 3) <= 0.5: return (200, 32, 42) if 1 <= x <= 14 else None
        if abs(d + 3) <= 1.5 or abs(d - 3) <= 1.5: return OUT if 1 <= x <= 14 else None
        if abs(d) <= 2 and (x - y) % 4 == 0 and 2 <= x <= 13: return tie
        return None
    return f
for nm, tie in (('rail_parcours', (160, 24, 32)), ('rail_station', (47, 111, 216)), ('rail_depot', (110, 110, 115)), ('rail_frein', (232, 194, 40))):
    tex(f'item/{nm}', rail_icon(tie))
    item(nm, layer=f'{M}:item/{nm}')
def incline(x, y):  # équerre jaune et rail incliné rouge
    if (y == 13 and 2 <= x <= 13) or (x == 2 and 3 <= y <= 13): return (242, 194, 48)
    if (y == 14 and 1 <= x <= 14) or (x == 1 and 2 <= y <= 14): return OUT
    if abs((13 - y) - (x - 2) * 0.8) < 0.7 and 3 <= x <= 13: return (200, 32, 42)
    if abs((13 - y) - (x - 2) * 0.8) < 1.5 and 3 <= x <= 13: return OUT
tex('item/outil_inclinaison', incline)
item('outil_inclinaison', layer=f'{M}:item/outil_inclinaison')
def chain(x, y):  # maillons en diagonale
    d, e = x - y, (x + y) % 6
    if abs(d) <= 2:
        if abs(d) == 2 or e == 0: return OUT
        return (190, 194, 200) if e in (1, 2) else (130, 134, 140)
tex('item/chaine_montee', chain)
item('chaine_montee', layer=f'{M}:item/chaine_montee')

# --- attache de rail : petit collier flottant pour les loopings (le rail passe en son centre, sans poteau)
tex('block/attache_metal', lambda x, y: (60, 110, 40) if x in (0, 15) or y in (0, 15) else (88, 150, 58) if (x + y) % 5 else (70, 124, 46))
tex('block/attache_bande', lambda x, y: (242, 194, 48) if y % 4 else (200, 160, 36))
def face(tx): return {d: {'uv': [0, 0, 16, 16], 'texture': tx} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
def cube(f, t, tx): return {'from': f, 'to': t, 'faces': face(tx)}
w(f'{A}/models/block/attache_rail.json', {'textures': {'m': b('attache_metal'), 'b': b('attache_bande'), 'particle': b('attache_metal')}, 'elements': [
    cube([5, 5, 5], [11, 11, 11], '#m'),
    cube([4.5, 6.5, 6.5], [11.5, 9.5, 9.5], '#b'), cube([6.5, 4.5, 6.5], [9.5, 11.5, 9.5], '#b'), cube([6.5, 6.5, 4.5], [9.5, 9.5, 11.5], '#b'),
    cube([6, 11, 6], [10, 12, 10], '#m'), cube([6, 4, 6], [10, 5, 10], '#m'),
    cube([11, 6, 6], [12, 10, 10], '#m'), cube([4, 6, 6], [5, 10, 10], '#m')]})
bs('attache_rail', {'variants': {'': {'model': b('attache_rail')}}})
item('attache_rail')

# --- barre de sécurité « par-dessus l'épaule » (une place) : articulée au-dessus du dossier, elle descend sur le torse.
# La charnière est au centre du modèle (8, 8, 8) ; le rendu la fait pivoter autour de l'axe x.
tex('block/barre_metal', lambda x, y: (200, 204, 212) if (x + y) % 6 else (170, 174, 184))
tex('block/barre_pad', lambda x, y: (30, 31, 36) if 1 <= x <= 14 and 1 <= y <= 14 else (18, 18, 22))
def arm(x0, x1, t=1.3):
    """Bras lisse : quart de cercle approché par des segments tournés de 22,5° (le maximum que Minecraft accepte est 45°, d'où deux familles
    de cubes : base horizontale jusqu'à 45°, base verticale au-delà). Part de la charnière (8, 8, 8) vers l'avant puis descend à la verticale."""
    out, y, z = [], 8.0, 8.0
    for ang, L in ((0, 1.2), (22.5, 2.3), (45, 2.3), (67.5, 2.3), (90, 3.6)):
        d = math.radians(ang); dz, dy = math.cos(d), -math.sin(d)
        cy, cz = y + dy * L / 2, z + dz * L / 2
        if ang <= 45:
            e = cube([x0, cy - t / 2, cz - L / 2 - 0.35], [x1, cy + t / 2, cz + L / 2 + 0.35], '#m'); rotang = ang
        else:
            e = cube([x0, cy - L / 2 - 0.35, cz - t / 2], [x1, cy + L / 2 + 0.35, cz + t / 2], '#m'); rotang = -(90 - ang)
        if rotang: e['rotation'] = {'angle': rotang, 'axis': 'x', 'origin': [8, cy, cz]}
        out.append(e); y += dy * L; z += dz * L
    return out, y, z
l_arm, ey, ez = arm(5.4, 6.6)
r_arm, _, _ = arm(9.4, 10.6)
w(f'{A}/models/item/wagon_barre.json', {'textures': {'m': b('barre_metal'), 'p': b('barre_pad'), 'particle': b('barre_metal')}, 'elements': [
    cube([5.0, 7.2, 7.2], [11.0, 8.8, 8.8], '#m'), cube([4.8, 7, 7], [5.4, 9, 9], '#m'), cube([10.6, 7, 7], [11.2, 9, 9], '#m'),
    *l_arm, *r_arm, cube([5.0, ey - 2.6, ez - 1.2], [11.0, ey + 0.4, ez + 1.4], '#p')]})

# --- moteur de chaîne : se pose À CÔTÉ du bloc du rail (au niveau de la chaîne), face au rail ; modèle orienté vers le nord (-z).
# Un petit montant sort de la face avant et porte la roue dentée, dessinée en direct (elle tourne avec la chaîne) : item `chaine_roue`.
# L'entrée Create est l'arbre à l'arrière (+z) ; un arbre ou un rotor Create collé au moteur l'entraîne.
tex('block/moteur_corps', lambda x, y: (52, 56, 64) if x in (0, 15) or y in (0, 15) else (96, 102, 112) if y in (2, 3) else (74, 79, 90))
tex('block/moteur_roue', lambda x, y: (206, 210, 218) if (x + y) % 7 else (150, 155, 165))
tex('block/moteur_bande', lambda x, y: (242, 194, 48) if (x // 2 + y // 2) % 2 else (36, 36, 40))
def roth(e, angle, axis, origin): e['rotation'] = {'angle': angle, 'axis': axis, 'origin': origin}; return e
def octz(r, z0, z1, tx):  # cylindre d'axe z (octogone : deux carrés dont un tourné de 45°)
    return [cube([8 - r, 8 - r, z0], [8 + r, 8 + r, z1], tx), roth(cube([8 - r, 8 - r, z0], [8 + r, 8 + r, z1], tx), 45, 'z', [8, 8, (z0 + z1) / 2])]
els = octz(4.6, 0.5, 5.5, '#c') + [cube([3, 3, 5.5], [13, 13, 6.6], '#c')]       # réducteur et bride
els += octz(3.7, 6.6, 14, '#c') + octz(3.95, 9.5, 11.5, '#b')                   # moteur et bande jaune/noire
els += octz(2.6, 14, 15.5, '#c')                                                # capot arrière
els += octz(1.1, 15.5, 18.5, '#w') + [cube([5.6, 7.3, 15.5], [10.4, 8.7, 16.3], '#w')]  # arbre d'entrée Create + collerette
els += [cube([7, 5.4, -3.4], [9, 7.4, 0.5], '#c'), cube([6.4, 5.4, -0.6], [9.6, 8.6, 0.6], '#c')]  # montant qui porte la roue (chaîne 1,6 px sous le centre)
high = [e for e in els if e['to'][2] > 0.5 or e['from'][2] > 0.5 or e['to'][2] > 0 and e['from'][2] >= 0]
els_high = [e for e in els if not (e['from'][2] < 1 and e['to'][2] < 1)]   # tout sauf le montant bas
# variante « haute » : le moteur est à côté du pilier, un bras monte de 14,4 px puis avance de 11,2 px jusqu'à la roue (centre à y = 22,4, z = -3,2)
els_high += [cube([6.5, 11, 6.5], [9.5, 24.6, 9.5], '#c'), cube([7, 21.4, -3.4], [9, 23.4, 9.5], '#c'), cube([6.4, 20.8, -0.6], [9.6, 24, 0.6], '#c')]
els_high += octz(1.0, 6.6, 14, '#c')[:0]
w(f'{A}/models/block/moteur_chaine.json', {'textures': {'c': b('moteur_corps'), 'w': b('moteur_roue'), 'b': b('moteur_bande'), 'particle': b('moteur_corps')}, 'elements': els})

# roue dentée (item rendu par TrackRenderer) : axe x, centre (8, 8, 8), rayon ~ 4,9 px (0,3 bloc) avec dents
wl = [cube([6.5, 3.5, 3.5], [9.5, 12.5, 12.5], '#w'), roth(cube([6.5, 3.5, 3.5], [9.5, 12.5, 12.5], '#w'), 45, 'x', [8, 8, 8]),
      cube([5.8, 6.6, 6.6], [10.2, 9.4, 9.4], '#c')]
for k in range(8):
    th = math.radians(45 * k); cy, cz = 8 + 5.1 * math.sin(th), 8 + 5.1 * math.cos(th)
    t = cube([6.5, cy - 0.85, cz - 0.85], [9.5, cy + 0.85, cz + 0.85], '#w')
    wl.append(roth(t, 45, 'x', [8, cy, cz]) if k % 2 else t)
w(f'{A}/models/block/moteur_chaine_haut.json', {'textures': {'c': b('moteur_corps'), 'w': b('moteur_roue'), 'b': b('moteur_bande'), 'particle': b('moteur_corps')}, 'elements': els_high})
w(f'{A}/models/item/chaine_roue.json', {'textures': {'c': b('moteur_corps'), 'w': b('moteur_roue'), 'particle': b('moteur_roue')}, 'elements': wl})

exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gen_wagon_parts.py'), encoding='utf8').read())
