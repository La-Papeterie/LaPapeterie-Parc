"""Vérifie sans lancer le jeu que chaque modèle, maillage, texture et son cité existe : python tools/verif_ressources.py"""
import glob, json, os, re, struct
A = 'src/main/resources/assets/lapapeterie_parc/'
manque = []
def besoin(p):
    if not os.path.exists(A + p): manque.append(p)
blocs = [os.path.basename(p)[:-5] for p in glob.glob(A + 'blockstates/*.json')]
for p in glob.glob(A + 'blockstates/*.json') + glob.glob(A + 'models/**/*.json', recursive=True):
    s = open(p, encoding='utf8').read(); json.loads(s)
    for t, n in re.findall(r'"lapapeterie_parc:(mesh|block|item)/(\w+)"', s):
        if t == 'mesh': besoin(f'meshes/{n}.mesh'); besoin(f'textures/block/{n}.png')
        elif 'layer0' in s or '"all"' in s or 'particle' in s and t == 'block' and not os.path.exists(A + f'models/block/{n}.json'): besoin(f'textures/{t}/{n}.png')
        else: besoin(f'models/{t}/{n}.json')
for n in [f'hull_{i}_{k}' for i in range(6) for k in ('car', 'head')] + [f'{k}_{i}' for k in ('seat', 'wheel') for i in range(3)] + ['chassis', 'bar_0', 'bar_1']:
    for f in (f'meshes/{n}.mesh', f'meshes/{n}_loin.mesh', f'textures/wagon/{n}.png', f'textures/wagon/{n}_m.png'): besoin(f)
java = ''.join(open(p, encoding='utf8').read() for p in glob.glob('src/main/java/**/*.java', recursive=True))
for n in re.findall(r'(?:block|item)\("(\w+)"', java):
    if not n.endswith('_'): besoin(f'models/item/{n}.json')
sons = json.load(open(A + 'sounds.json', encoding='utf8'))
for n in re.findall(r'sound\("([\w.]+)"\)', java):
    if n not in sons: manque.append('son ' + n)
idx = os.path.expandvars(r'%APPDATA%\.YS-Launcher\assets\indexes\5.json')
if os.path.exists(idx):
    o = json.load(open(idx))['objects']
    manque += [f'son du jeu {s["name"]}' for v in sons.values() for s in v['sounds'] if f'minecraft/sounds/{s["name"]}.ogg' not in o]
for p in glob.glob(A + 'meshes/*.mesh'):
    d = open(p, 'rb').read(); n = struct.unpack('>i', d[:4])[0]
    if len(d) != 4 + n * 128: manque.append('maillage tronqué ' + p)
print(len(blocs), 'blocs ;', 'tout est là' if not manque else 'MANQUE : ' + ', '.join(sorted(set(manque))))
