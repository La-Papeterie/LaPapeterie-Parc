# Génère blockstates, modèles, textures, loot tables, tags et langues du mod Parc.
# Lancer depuis la racine du repo : python tools/gen_assets.py
import json, os, random
from PIL import Image

M = 'lapapeterie_parc'
R = 'src/main/resources'
A = f'{R}/assets/{M}'
D = f'{R}/data'

def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f: json.dump(obj, f, indent=2, ensure_ascii=False)

def tex(name, fn, size=(16, 16)):
    img = Image.new('RGBA', size, (0, 0, 0, 0))
    px = img.load()
    for y in range(size[1]):
        for x in range(size[0]):
            c = fn(x, y)
            if c: px[x, y] = c + (255,) if len(c) == 3 else c
    p = f'{A}/textures/{name}.png'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)

rnd = random.Random(42)
def jit(c, a=12): return tuple(max(0, min(255, v + rnd.randint(-a, a))) for v in c)

RED, WHITE, YEL, BLUE, GREEN, PINK = (200, 40, 40), (235, 235, 230), (240, 200, 50), (50, 90, 200), (60, 160, 70), (240, 150, 200)
WOOD, DARK, STEEL = (150, 105, 60), (60, 45, 35), (150, 155, 165)

# --- textures blocs
tex('block/rayures', lambda x, y: jit(RED if (x // 4) % 2 == 0 else WHITE, 6))
tex('block/rayures_rose', lambda x, y: jit(PINK if (x // 4) % 2 == 0 else WHITE, 6))
tex('block/bois', lambda x, y: jit(DARK if y % 4 == 3 else WOOD, 8))
tex('block/toit', lambda x, y: jit(YEL if ((x + y) // 4) % 2 == 0 else RED, 6))
tex('block/popcorn', lambda x, y: jit(WHITE if rnd.random() < .7 else YEL, 10) if y > 5 else (200, 230, 240, 110))
tex('block/panneau', lambda x, y: (DARK if x in (0, 15) or y in (0, 15) else
                                   RED if 4 <= y <= 5 or 10 <= y <= 11 else jit(YEL, 6)))
tex('block/metal', lambda x, y: jit(STEEL, 10))
tex('block/lampion', lambda x, y: (RED if x < 6 and y < 9 else (255, 220, 120) if x < 6 else (DARK if y < 2 else None)))
for c, col in (('rouge', RED), ('jaune', YEL), ('bleu', BLUE)):
    def bal(x, y, col=col):
        if (x - 7.5) ** 2 / 25 + (y - 5) ** 2 / 25 <= 1: return WHITE if (x - 5) ** 2 + (y - 3) ** 2 < 2 else col
        if x == 8 and y > 9: return (220, 220, 220)
    tex(f'block/ballon_{c}', bal)
for c, col in (('rouge', RED), ('jaune', YEL), ('bleue', BLUE), ('verte', GREEN)):
    tex(f'block/dalle_{c}', lambda x, y, col=col: jit(tuple(v * 3 // 4 for v in col), 4) if x in (0, 15) or y in (0, 15) else jit(col, 8))
tex('item/lampion', lambda x, y: RED if 4 <= x <= 11 and 3 <= y <= 13 else DARK if 6 <= x <= 9 and y < 3 else None)


SUPPORTS = ['support_coaster', 'attache_rail']  # modèles et textures : tools/gen_coaster.py (depuis tools/blockbench)

# --- modèles et blockstates
def model(name, parent, **tx): w(f'{A}/models/block/{name}.json', {'parent': parent, 'textures': tx})
def item(name, parent=None, layer=None):
    w(f'{A}/models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': layer}} if layer else {'parent': parent or f'{M}:block/{name}'})
def bs(name, obj): w(f'{A}/blockstates/{name}.json', obj)
def b(n): return f'{M}:block/{n}'


# barrière de file d'attente (clôture)
f = 'barriere_file'
model(f + '_post', 'minecraft:block/fence_post', texture=b('metal'))
model(f + '_side', 'minecraft:block/fence_side', texture=b('metal'))
model(f + '_inventory', 'minecraft:block/fence_inventory', texture=b('metal'))
bs(f, {'multipart': [{'apply': {'model': b(f + '_post')}}] + [
    {'when': {d: 'true'}, 'apply': {'model': b(f + '_side'), 'uvlock': True, **({'y': y} if y else {})}}
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))]})
item(f, b(f + '_inventory'))

# déco orientée : boîtes [x1,y1,z1,x2,y2,z2,texture]
def deco(name, boxes):
    tx = {t: b(t) for *_, t in boxes}
    tx['particle'] = b(boxes[0][-1])
    w(f'{A}/models/block/{name}.json', {'parent': 'minecraft:block/block', 'textures': tx, 'elements': [
        {'from': bx[:3], 'to': bx[3:6], 'faces': {fc: {'texture': '#' + bx[6]} for fc in ('north', 'south', 'east', 'west', 'up', 'down')}}
        for bx in boxes]})
    bs(name, {'variants': {f'facing={d}': {'model': b(name), **({'y': y} if y else {})}
                           for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    item(name)
deco('guichet', [[0, 0, 0, 16, 9, 16, 'rayures'], [0, 9, 0, 2, 15, 2, 'bois'], [14, 9, 0, 16, 15, 2, 'bois'],
                 [0, 9, 14, 16, 15, 16, 'bois'], [0, 15, 0, 16, 16, 16, 'toit']])
deco('stand_popcorn', [[2, 0, 2, 14, 9, 14, 'rayures'], [3, 9, 3, 13, 15, 13, 'popcorn'], [2, 15, 2, 14, 16, 14, 'toit']])
deco('stand_barbe_a_papa', [[1, 0, 1, 15, 10, 15, 'rayures_rose'], [4, 10, 4, 12, 13, 12, 'rayures_rose'], [7, 13, 7, 9, 16, 9, 'bois']])
deco('panneau_parc', [[7, 0, 7, 9, 9, 9, 'bois'], [1, 9, 7, 15, 16, 9, 'panneau']])

# lampion (lanterne)
model('lampion', 'minecraft:block/template_lantern', lantern=b('lampion'))
model('lampion_suspendu', 'minecraft:block/template_hanging_lantern', lantern=b('lampion'))
bs('lampion', {'variants': {'hanging=false': {'model': b('lampion')}, 'hanging=true': {'model': b('lampion_suspendu')}}})
item('lampion', layer=f'{M}:item/lampion')

for c in ('rouge', 'jaune', 'bleu'):
    n = f'ballon_{c}'
    model(n, 'minecraft:block/cross', cross=b(n))
    bs(n, {'variants': {'': {'model': b(n)}}})
    item(n, layer=b(n))
for c in ('rouge', 'jaune', 'bleue', 'verte'):
    n = f'dalle_{c}'
    model(n, 'minecraft:block/cube_all', all=b(n))
    bs(n, {'variants': {'': {'model': b(n)}}})
    item(n)

# --- données
blocks = SUPPORTS + ['support_beton', 'canal_eau', 'canal_eau_pente', 'poteau_coaster', 'moteur_chaine', 'pupitre', 'atelier_wagons', f, 'guichet', 'stand_popcorn', 'stand_barbe_a_papa', 'panneau_parc', 'lampion',
          'ballon_rouge', 'ballon_jaune', 'ballon_bleu', 'dalle_rouge', 'dalle_jaune', 'dalle_bleue', 'dalle_verte']
for n in blocks:
    w(f'{D}/{M}/loot_tables/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': f'{M}:{n}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
def tag(path, vals): w(f'{D}/minecraft/tags/blocks/{path}.json', {'replace': False, 'values': [f'{M}:{v}' for v in vals]})
tag('fences', [f])
tag('mineable/pickaxe', SUPPORTS + ['support_beton', 'canal_eau', 'canal_eau_pente', 'poteau_coaster', 'moteur_chaine', 'pupitre', 'atelier_wagons', f, 'lampion', 'dalle_rouge', 'dalle_jaune', 'dalle_bleue', 'dalle_verte'])
tag('mineable/axe', ['guichet', 'stand_popcorn', 'stand_barbe_a_papa', 'panneau_parc'])

names = {'support_coaster': ('Support de rail', 'Track Support'), 'attache_rail': ('Attache de rail (looping)', 'Track Clamp (loops)'),
         'poteau_coaster': ('Poteau de coaster', 'Coaster Pillar'), 'support_beton': ('Support en béton', 'Concrete Support'),
         'canal_eau': ("Canal d'eau", 'Water Channel'), 'canal_eau_pente': ("Canal d'eau en pente", 'Sloped Water Channel'),
         'moteur_chaine': ('Moteur de chaîne', 'Chain Motor'), 'pupitre': ('Pupitre de départ', 'Dispatch Panel'), 'atelier_wagons': ('Atelier de wagons', 'Car Workshop'),
         f: ("Barrière de file d'attente", 'Queue Barrier'), 'guichet': ('Guichet', 'Ticket Booth'),
         'stand_popcorn': ('Stand de pop-corn', 'Popcorn Stand'), 'stand_barbe_a_papa': ('Stand de barbe à papa', 'Cotton Candy Stand'),
         'panneau_parc': ('Panneau du parc', 'Park Sign'), 'lampion': ('Lampion', 'Paper Lantern'),
         'ballon_rouge': ('Ballon rouge', 'Red Balloon'), 'ballon_jaune': ('Ballon jaune', 'Yellow Balloon'), 'ballon_bleu': ('Ballon bleu', 'Blue Balloon'),
         'dalle_rouge': ('Dalle rouge', 'Red Tile'), 'dalle_jaune': ('Dalle jaune', 'Yellow Tile'),
         'dalle_bleue': ('Dalle bleue', 'Blue Tile'), 'dalle_verte': ('Dalle verte', 'Green Tile')}
for i, lang in enumerate(('fr_fr', 'en_us')):
    L = {f'block.{M}.{k}': v[i] for k, v in names.items()}
    L.update({f'item.{M}.wagon_tete': ('Wagon de tête', 'Front Car')[i],
              f'item.{M}.wagon': ('Wagon', 'Car')[i],
              f'item.{M}.wagon.aide': ("Clic droit sur un rail de dépôt. Les wagons s'accrochent à l'arrière du train. Frapper un wagon retire le dernier",
                                       'Right-click a depot track. Cars are added at the back of the train. Hitting the train removes the last car')[i],
              f'item.{M}.wagon.depot': ('Pose les wagons sur un rail de dépôt', 'Place cars on a depot track')[i],
              f'item.{M}.wagon.plein': ('Le train est complet (8 wagons)', 'The train is full (8 cars)')[i],
              f'entity.{M}.train_coaster': ('Train de montagnes russes', 'Roller Coaster Train')[i],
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
              f'subtitles.{M}.train.clack': ('Joints de rail', 'Rail joints')[i],
              f'subtitles.{M}.train.chain': ('Chaîne de montée', 'Lift chain')[i],
              f'subtitles.{M}.train.brake': ('Freinage', 'Braking')[i],
              f'subtitles.{M}.train.bars': ('Barres de sécurité', 'Safety bars')[i],
              f'item.{M}.wagon_perso_tete': ('Wagon de tête personnalisé', 'Custom Front Car')[i],
              f'item.{M}.wagon_perso': ('Wagon personnalisé', 'Custom Car')[i],
              f'item.{M}.wagon_piece': ('Pièce de wagon', 'Car Part')[i],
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
              f'item.{M}.wagon_barre': ('Barre de sécurité', 'Safety bar')[i],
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

exec(open('tools/gen_coaster.py', encoding='utf8').read())
exec(open('tools/gen_sounds.py', encoding='utf8').read())
