# Génère blockstates, modèles d'objets, textures planes, sons, loot tables, tags et langues du mod Parc : python tools/gen_assets.py
# Les modèles 3D, leurs textures et les icônes viennent de Blender : bash tools/blender/tout.sh (à lancer avant si un modèle change).
import json, os
import numpy as np
from PIL import Image, ImageFilter

M = 'lapapeterie_parc'
R = 'src/main/resources'
A, D = f'{R}/assets/{M}', f'{R}/data'
rng = np.random.default_rng(7)

def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f: json.dump(obj, f, indent=2, ensure_ascii=False)

def png(name, a):
    p = f'{A}/textures/block/{name}.png'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    Image.fromarray(np.clip(a, 0, 255).astype('uint8')).save(p)

def bruit(n, k, m=None):
    """Bruit lisse qui se répète (n x m pixels), k = fréquence de base, entre -1 et 1."""
    m = m or n
    y, x = np.mgrid[0:n, 0:m]
    out = np.zeros((n, m))
    for o in range(5):
        for _ in range(5):
            a, b = rng.integers(-k * 2 ** o, k * 2 ** o + 1, 2)
            out += np.cos(2 * np.pi * (a * x / m + b * y / n) + rng.uniform(0, 6.28)) / 1.7 ** o
    return out / np.abs(out).max()

def gris(v): return np.stack([v, v, v], -1)

# --- textures planes
png('blanc', np.full((16, 16, 3), 255))
# acier peint, teinté en jeu : presque blanc, petits défauts, traces dans la longueur
v = 236 + 9 * bruit(64, 2) + 5 * rng.normal(size=(64, 64)) * 0.5 + 5 * np.repeat(rng.normal(size=(1, 64)), 64, 0)
png('rail_acier', gris(v))
# béton : nuages, grain, pores
v = 170 + 17 * bruit(128, 2) + 9 * bruit(128, 7) + rng.normal(size=(128, 128)) * 5
for _ in range(90):
    y, x = rng.integers(1, 127, 2); v[y, x] -= 38; v[y, x + 1] -= 16
png('beton', np.stack([v, v * 0.985, v * 0.95], -1))
# chaîne à rouleaux vue de dessus : plaques de chaque côté, axes et rouleaux ; 4 maillons sur la hauteur, fond transparent
H, W_ = 128, 32
c = np.zeros((H, W_, 4))
for y in range(H):
    p = (y % 32) / 32; k = y // 32
    for x in range(W_):
        u = abs(x - 15.5) / 16
        ext = 0.80 if k % 2 else 0.62
        col = None
        if abs(u - ext) < 0.10: col = 150 - 60 * abs(p - 0.5) + 40 * (1 - abs(u - ext) / 0.10)
        if abs(p - 0.5) < 0.27 and u < 0.56: col = 205 * (1 - (abs(p - 0.5) / 0.27) ** 2 * 0.75)
        if abs(p - 0.5) < 0.09 and 0.56 <= u < 0.97: col = 190 - 900 * abs(p - 0.5)
        if col is not None: c[y, x] = (col, col * 1.0, col * 1.03, 255)
c[..., :3] += rng.normal(size=(H, W_, 1)) * 5 * (c[..., 3:] > 0)
png('chaine', c)
# dalles : quatre carreaux de grès émaillé, joints creux, teinte un peu différente par carreau
for nom, col in (('rouge', (158, 52, 44)), ('jaune', (206, 160, 62)), ('bleue', (52, 88, 142)), ('verte', (62, 116, 76))):
    n = 128
    y, x = np.mgrid[0:n, 0:n]
    dx, dy = np.minimum(x % 64, 63 - x % 64), np.minimum(y % 64, 63 - y % 64)
    e = np.minimum(dx, dy)
    ton = np.array([[1.0, 0.93], [0.95, 1.05]])[(y // 64), (x // 64)]
    lum = ton * (1 + 0.07 * bruit(n, 3) + 0.05 * bruit(n, 11) + 0.02 * rng.normal(size=(n, n)))
    lum = lum * np.where(e < 6, 0.90 + 0.10 * (e - 2) / 4, 1) + np.where((e < 5) & ((x % 64 == dx) & (dx <= dy) | (y % 64 == dy) & (dy <= dx)), 0.10, 0)   # arête éclairée en haut à gauche
    a = lum[..., None] * np.array(col)
    joint = (104 + 10 * bruit(n, 9) + 5 * rng.normal(size=(n, n)))[..., None] * np.array([1, 0.97, 0.92])
    png(f'dalle_{nom}', np.where((e < 2)[..., None], joint, a))

# --- modèles et états de blocs
def b(n): return f'{M}:block/{n}'
def m(n, **k): return {'model': f'{M}:mesh/{n}', **k}
def bs(name, obj): w(f'{A}/blockstates/{name}.json', obj)
def plat(name): w(f'{A}/models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{M}:item/{name}'}})
CAPS = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
def tourne(y): return {'y': y} if y else {}

for n in ('support_beton', 'attache_rail', 'ballon_rouge', 'ballon_jaune', 'ballon_bleu'): bs(n, {'variants': {'': m(n)}}); plat(n)
for n in ('pupitre', 'atelier_wagons', 'guichet', 'stand_popcorn', 'stand_barbe_a_papa', 'panneau_parc'):
    bs(n, {'variants': {f'facing={d}': m(n, **tourne(y)) for d, y in CAPS}}); plat(n)
# pilier : le tube, et une bride à chaque bout qui ne continue pas
AXES = (('y', {}), ('x', {'x': 90, 'y': 90}), ('z', {'x': 90}))
bs('poteau_coaster', {'multipart': [q for a, r in AXES for q in ({'when': {'axis': a}, 'apply': m('poteau', **r)}, {'when': {'axis': a, 'bas': 'true'}, 'apply': m('poteau_bas', **r)}, {'when': {'axis': a, 'haut': 'true'}, 'apply': m('poteau_haut', **r)})]})
bs('support_coaster', {'multipart': [{'apply': m('support_coaster')}, {'when': {'bas': 'true'}, 'apply': m('poteau_bas')}]})
plat('poteau_coaster'); plat('support_coaster')
bs('moteur_chaine', {'variants': {f'facing={d},high={h}': m('moteur_chaine_haut' if h == 'true' else 'moteur_chaine', **r)
                                  for d, r in [(d, tourne(y)) for d, y in CAPS] + [('up', {'x': 270}), ('down', {'x': 90})] for h in ('false', 'true')}})
plat('moteur_chaine')
bs('barriere_file', {'multipart': [{'apply': m('barriere_poteau')}] + [{'when': {d: 'true'}, 'apply': m('barriere_cote', **tourne(y))} for d, y in CAPS]})
plat('barriere_file')
bs('lampion', {'variants': {'hanging=false': m('lampion'), 'hanging=true': m('lampion_suspendu')}}); plat('lampion')
# canal : cuvette, plus une surface d'eau quand il est rempli (à 45° dans la pente)
eau = lambda f, t, **k: {'textures': {'w': 'minecraft:block/water_flow', 'particle': b('beton')}, 'elements': [{'from': f, 'to': t, 'shade': False, **k,
       'faces': {'up': {'uv': [0, 16, 16, 0], 'texture': '#w', 'tintindex': 0}, 'down': {'uv': [0, 0, 16, 16], 'texture': '#w', 'tintindex': 0}}}]}
w(f'{A}/models/block/canal_surface.json', eau([2.3, 9.8, 0], [13.7, 9.8, 16]))
L45 = 8 * 2 ** 0.5
w(f'{A}/models/block/canal_surface_pente.json', eau([2.3, 17.8, 8 - L45], [13.7, 17.8, 8 + L45], rotation={'angle': -45, 'axis': 'x', 'origin': [8, 17.8, 8]}))
for n, s in (('canal_eau', 'canal_surface'), ('canal_eau_pente', 'canal_surface_pente')):
    bs(n, {'multipart': [q for d, y in CAPS for q in ({'when': {'facing': d}, 'apply': m(n, **tourne(y))}, {'when': {'facing': d, 'water': 'true'}, 'apply': {'model': b(s), **tourne(y)}})]}); plat(n)
for c in ('rouge', 'jaune', 'bleue', 'verte'):
    n = f'dalle_{c}'
    w(f'{A}/models/block/{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': b(n)}})
    bs(n, {'variants': {'': [{'model': b(n), 'y': y} if y else {'model': b(n)} for y in (0, 90, 180, 270)]}})
    w(f'{A}/models/item/{n}.json', {'parent': b(n)})
for n in ('rail_parcours', 'rail_station', 'rail_depot', 'rail_frein', 'rail_eau', 'rail_glisse', 'rail_station_eau', 'rail_depot_eau', 'outil_inclinaison', 'chaine_montee'): plat(n)
# wagons : le vrai modèle, dessiné par WagonRender.item
vue = lambda r, t, s: {'rotation': r, 'translation': t, 'scale': [s] * 3}
for n in ('wagon', 'wagon_tete', 'wagon_perso', 'wagon_perso_tete'):
    w(f'{A}/models/item/{n}.json', {'parent': 'builtin/entity', 'gui_light': 'side', 'textures': {'particle': b('rail_acier')}, 'display': {
        'gui': vue([25, 45, 0], [0, -4, 0], 0.40), 'ground': vue([0, 0, 0], [0, 0, 0], 0.3), 'fixed': vue([0, 90, 0], [0, -4, 0], 0.45),
        'thirdperson_righthand': vue([60, 45, 0], [0, 0, 1], 0.28), 'thirdperson_lefthand': vue([60, 45, 0], [0, 0, 1], 0.28),
        'firstperson_righthand': vue([0, 40, 0], [0, 0, 0], 0.26), 'firstperson_lefthand': vue([0, 220, 0], [0, 0, 0], 0.26)}})

# --- sons : enregistrements réels du jeu, réutilisés par référence (aucun fichier copié), à volume modéré
def son(*f, vol=1.0, pitch=1.0, stream=False): return [{'name': n, 'volume': vol, 'pitch': pitch, **({'stream': True} if stream else {})} for n in f]
SONS = {'train.roll': son('minecart/base', vol=0.55, pitch=0.8), 'train.wind': son('item/elytra/elytra_loop', vol=0.5),
        'train.joint': son(*[f'block/copper/step{i}' for i in range(1, 7)], vol=0.35, pitch=0.6), 'train.chain': son(*[f'block/chain/step{i}' for i in range(1, 7)], vol=0.7, pitch=0.7),
        'train.brake': son('random/fizz', vol=0.25, pitch=0.7), 'train.bars': son(*[f'block/iron_trapdoor/close{i}' for i in range(1, 5)], vol=0.5, pitch=0.8),
        'train.water': son('liquid/water', vol=0.6), 'train.splash': son('liquid/splash2', 'liquid/heavy_splash', vol=0.45)}
w(f'{A}/sounds.json', {k: {'subtitle': f'subtitles.{M}.{k}', 'sounds': v} for k, v in SONS.items()})

# --- données
blocks = ['support_coaster', 'attache_rail', 'support_beton', 'canal_eau', 'canal_eau_pente', 'poteau_coaster', 'moteur_chaine', 'pupitre', 'atelier_wagons', 'barriere_file', 'guichet', 'stand_popcorn',
          'stand_barbe_a_papa', 'panneau_parc', 'lampion', 'ballon_rouge', 'ballon_jaune', 'ballon_bleu', 'dalle_rouge', 'dalle_jaune', 'dalle_bleue', 'dalle_verte']
for n in blocks:
    w(f'{D}/{M}/loot_tables/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': f'{M}:{n}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
def tag(path, vals): w(f'{D}/minecraft/tags/blocks/{path}.json', {'replace': False, 'values': [f'{M}:{v}' for v in vals]})
BOIS = ['guichet', 'stand_popcorn', 'stand_barbe_a_papa', 'panneau_parc']
tag('fences', ['barriere_file'])
tag('mineable/pickaxe', [n for n in blocks if n not in BOIS and not n.startswith('ballon')])
tag('mineable/axe', BOIS)

names = {'support_coaster': ('Support de rail', 'Track Support'), 'attache_rail': ('Attache de rail (looping)', 'Track Clamp (loops)'),
         'poteau_coaster': ('Poteau de coaster', 'Coaster Pillar'), 'support_beton': ('Support en béton', 'Concrete Support'),
         'canal_eau': ("Canal d'eau", 'Water Channel'), 'canal_eau_pente': ("Canal d'eau en pente", 'Sloped Water Channel'),
         'moteur_chaine': ('Moteur de chaîne', 'Chain Motor'), 'pupitre': ('Pupitre de départ', 'Dispatch Panel'), 'atelier_wagons': ('Atelier de wagons', 'Car Workshop'),
         'barriere_file': ("Barrière de file d'attente", 'Queue Barrier'), 'guichet': ('Guichet', 'Ticket Booth'),
         'stand_popcorn': ('Stand de pop-corn', 'Popcorn Stand'), 'stand_barbe_a_papa': ('Stand de barbe à papa', 'Cotton Candy Stand'),
         'panneau_parc': ('Panneau du parc', 'Park Sign'), 'lampion': ('Lampion', 'Paper Lantern'),
         'ballon_rouge': ('Ballon rouge', 'Red Balloon'), 'ballon_jaune': ('Ballon jaune', 'Yellow Balloon'), 'ballon_bleu': ('Ballon bleu', 'Blue Balloon'),
         'dalle_rouge': ('Dalle rouge', 'Red Tile'), 'dalle_jaune': ('Dalle jaune', 'Yellow Tile'),
         'dalle_bleue': ('Dalle bleue', 'Blue Tile'), 'dalle_verte': ('Dalle verte', 'Green Tile')}
for i, lang in enumerate(('fr_fr', 'en_us')):
    L = {f'block.{M}.{k}': v[i] for k, v in names.items()}
    L.update({f'item.{M}.wagon_tete': ('Wagon de tête', 'Front Car')[i],
              f'item.{M}.wagon': ('Wagon', 'Car')[i],
              f'item.{M}.wagon.aide': ("Clic droit sur un rail de dépôt, sur son support ou sur un train à l'arrêt. Les wagons s'accrochent à l'arrière du train. Frapper un wagon retire le dernier",
                                       'Right-click a depot track, its support or a stopped train. Cars are added at the back of the train. Hitting the train removes the last car')[i],
              f'item.{M}.wagon.depot': ('Pose les wagons sur un rail de dépôt', 'Place cars on a depot track')[i],
              f'item.{M}.wagon.plein': ('Le train est complet (8 wagons)', 'The train is full (8 cars)')[i],
              f'entity.{M}.train_coaster': ('Train de montagnes russes', 'Roller Coaster Train')[i],
              f'entity.{M}.train_coaster.barrieres': ('Barrières de sécurité fermées', 'Safety bars are closed')[i],
              f'item.{M}.rail_parcours': ('Rail de parcours', 'Ride Track')[i],
              f'item.{M}.rail_station': ('Rail de station', 'Station Track')[i],
              f'item.{M}.rail_depot': ('Rail de dépôt', 'Depot Track')[i],
              f'item.{M}.rail_frein': ('Rail de frein', 'Brake Track')[i],
              f'item.{M}.rail_eau': ("Monorail d'eau (remorque les bateaux)", 'Water Monorail (tows boats)')[i],
              f'item.{M}.rail_station_eau': ("Rail de quai d'eau", 'Water Station Track')[i],
              f'item.{M}.rail_depot_eau': ("Rail de dépôt d'eau (bateaux)", 'Water Depot Track (boats)')[i],
              f'item.{M}.rail_glisse': ("Rail de glissière d'eau", 'Water Flume Track')[i],
              f'item.{M}.outil_inclinaison': ("Outil d'inclinaison", 'Tilt Tool')[i],
              f'item.{M}.chaine_montee': ('Chaîne de montée', 'Lift Chain')[i],
              f'item.{M}.chaine_montee.posee': ('Chaîne posée sur ce rail', 'Chain added to this track')[i],
              f'item.{M}.chaine_montee.retiree': ('Chaîne retirée', 'Chain removed')[i],
              f'subtitles.{M}.train.roll': ('Le train roule', 'Train rolling')[i],
              f'subtitles.{M}.train.joint': ('Joints de rail', 'Rail joints')[i],
              f'subtitles.{M}.train.wind': ('Vent', 'Wind')[i],
              f'subtitles.{M}.train.water': ('Eau qui file', 'Rushing water')[i],
              f'subtitles.{M}.train.splash': ('Éclaboussure', 'Splash')[i],
              f'subtitles.{M}.train.chain': ('Chaîne de montée', 'Lift chain')[i],
              f'subtitles.{M}.train.brake': ('Freinage', 'Braking')[i],
              f'subtitles.{M}.train.bars': ('Barres de sécurité', 'Safety bars')[i],
              f'item.{M}.wagon_perso_tete': ('Wagon de tête personnalisé', 'Custom Front Car')[i],
              f'item.{M}.wagon_perso': ('Wagon personnalisé', 'Custom Car')[i],
              f'atelier.{M}.titre': ('Atelier de wagons', 'Car Workshop')[i],
              f'atelier.{M}.coque': ('Coque', 'Body')[i],
              f'atelier.{M}.sieges': ('Sièges', 'Seats')[i],
              f'atelier.{M}.barres': ('Barrières', 'Restraints')[i],
              f'atelier.{M}.roues': ('Roues', 'Wheels')[i],
              f'atelier.{M}.motif': ('Motif', 'Pattern')[i],
              f'atelier.{M}.c0': ('Couleur de la coque', 'Body colour')[i],
              f'atelier.{M}.c1': ('Couleur des motifs', 'Pattern colour')[i],
              f'atelier.{M}.c2': ('Couleur du titre', 'Title colour')[i],
              f'atelier.{M}.texte': ('Titre sur les flancs', 'Title on the sides')[i],
              f'atelier.{M}.tete': ('Fabriquer : wagon de tête', 'Build: front car')[i],
              f'atelier.{M}.wagon': ('Fabriquer : wagon', 'Build: car')[i],
              f'atelier.{M}.fait': ('Wagon fabriqué', 'Car built')[i],
              f'atelier.{M}.hull.0': ('Classique', 'Classic')[i], f'atelier.{M}.hull.1': ('Fusée', 'Rocket')[i], f'atelier.{M}.hull.2': ('Dragon', 'Dragon')[i],
              f'atelier.{M}.hull.3': ('Chenille', 'Caterpillar')[i], f'atelier.{M}.hull.4': ('Tronc', 'Log')[i], f'atelier.{M}.hull.5': ('Bateau', 'Boat')[i], f'atelier.{M}.wheel.3': ('Aucune (bateau)', 'None (boat)')[i],
              f'atelier.{M}.seat.0': ('Baquets', 'Bucket seats')[i], f'atelier.{M}.seat.1': ('Banquette', 'Bench')[i], f'atelier.{M}.seat.2': ('Coques hautes', 'Shell seats')[i],
              f'atelier.{M}.wheel.0': ('Acier', 'Steel')[i], f'atelier.{M}.wheel.1': ('Caoutchouc', 'Rubber')[i], f'atelier.{M}.wheel.2': ('Jaunes', 'Yellow')[i],
              f'atelier.{M}.bar.0': ('Arceau lisse', 'Smooth lap bar')[i], f'atelier.{M}.bar.1': ('Barre en T', 'T bar')[i], f'atelier.{M}.bar.2': ('Aucune', 'None')[i],
              f'atelier.{M}.motif.0': ('Aucun', 'None')[i], f'atelier.{M}.motif.1': ('Rayures', 'Stripes')[i], f'atelier.{M}.motif.2': ('Écailles', 'Scales')[i],
              f'atelier.{M}.motif.3': ('Flammes', 'Flames')[i], f'atelier.{M}.motif.4': ('Damier', 'Checker')[i],
              f'hud.{M}.distance': ('Distance : %s / %s blocs', 'Distance: %s / %s blocks')[i],
              f'block.{M}.pupitre.bouton_depart': ('Départ', 'Dispatch')[i],
              f'block.{M}.pupitre.bouton_mode': ('Mode automatique / manuel', 'Automatic / manual mode')[i],
              f'block.{M}.pupitre.bouton_rappel': ('Rappeler au dépôt', 'Recall to depot')[i],
              f'block.{M}.pupitre.rappel': ('Train rappelé au dépôt', 'Train recalled to the depot')[i],
              f'block.{M}.pupitre.bouton_urgence': ("Arrêt d'urgence / reprendre", 'Emergency stop / resume')[i],
              f'block.{M}.pupitre.sans_train': ('Aucun train à proximité', 'No train nearby')[i],
              f'block.{M}.pupitre.etat': ('Trains : %s  -  %s  -  %s', 'Trains: %s  -  %s  -  %s')[i],
              f'block.{M}.pupitre.auto': ('automatique', 'automatic')[i],
              f'block.{M}.pupitre.manuel': ('manuel', 'manual')[i],
              f'block.{M}.pupitre.libre': ('en service', 'running')[i],
              f'block.{M}.pupitre.bloque': ('ARRÊT', 'STOPPED')[i],
              f'block.{M}.pupitre.depart': ('Départ !', 'Dispatched!')[i],
              f'block.{M}.pupitre.aucun': ('Aucun train en gare', 'No train in the station')[i]})
    for k, v in {'pente': ('Pente', 'Pitch'), 'devers': ('Dévers', 'Bank'), 'cap': ('Cap', 'Yaw'), 'coupe': ('Rail coupé', 'Track cut'),
                 'chaine_mode': ('Chaîne : %s (cliquer pour changer)', 'Chain: %s (click to change)'),
                 'chaine_montee': ('montée (tracte)', 'lift (pulls)'),
                 'chaine_booster': ('booster (accélère)', 'booster (speeds up)'),
                 'looping': ('Looping oui / non', 'Loop on / off'),
                 'loop_oui': ('Looping : r=%s', 'Loop: r=%s'),
                 'loop_non': ('Pas de looping', 'No loop'),
                 'auto': ('auto', 'auto'),
                 'loop_court': ('Trop court pour un looping : au moins %s blocs entre les deux supports', 'Too short for a loop: at least %s blocks between the supports'),
                 'arret': ('Arrêt en gare : %s s', 'Station stop: %s s'),
                 'courbe_auto': ('Courbe auto (depuis le support précédent)', 'Auto curve (from the previous support)'),
                 'virage': ('Virage trop serré (%s° pour %s° max) : pose un support intermédiaire plus en avant dans l\'axe du rail', 'Turn too sharp (%s° over the %s° limit): add a support further ahead along the track'),
                 'depart': ('Départ choisi : clique sur le support suivant', 'Start chosen: click the next support'),
                 'relie': ('Rail posé', 'Track placed'), 'trop_loin': ('Trop loin (44 blocs max)', 'Too far (44 blocks max)'),
                 'aide_rail': ('Clic droit sur un support puis sur le suivant : pose ce rail (ou change le type du rail déjà posé). Accroupi + clic droit : couper. Colorant sur un support : couleur du rail. Relier un support déjà relié crée un aiguillage (main vide pour changer de voie)',
                               'Right-click a support then the next: lay this track (or change the type of an existing one). Sneak + right-click: cut. Dye on a support: track colour. Linking an already linked support makes a switch (empty hand to change track)'),
                 'aiguillage': ('Aiguillage créé : clic droit à main vide sur le support pour changer de voie', 'Switch created: right-click the support with an empty hand to change track'),
                 'aiguillage_principale': ('Aiguillage : voie principale', 'Switch: main track'),
                 'aiguillage_deviation': ('Aiguillage : voie déviée', 'Switch: branch track'),
                 'plein': ('Ce support a déjà deux rails de ce côté', 'This support already has two tracks on that side'),
                 'aide_inclinaison': ('Clic droit sur un support : fenêtre de réglage (cap, pente, dévers, courbe auto)', 'Right-click a support: settings window (yaw, pitch, bank, auto curve)')}.items():
        L[f'outil.{M}.{k}'] = v[i]
    L[f'itemGroup.{M}'] = ("La Papeterie - Parc d'attraction", 'La Papeterie - Theme Park')[i]
    w(f'{A}/lang/{lang}.json', L)
