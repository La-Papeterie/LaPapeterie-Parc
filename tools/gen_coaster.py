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
for nm in ('moteur_chaine', 'pupitre'):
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
