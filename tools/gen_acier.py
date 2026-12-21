# Poteau et support de rail en acier bleu (mât en treillis, comme les montagnes russes réelles), icônes des rails d'eau.
# Exécuté en fin de gen_wagon_parts.py : réutilise cube, roth, tex, w, bs, item, b, A, M, OUT de gen_coaster.py.
import math

def steel(x, y):  # tube bleu : reflet à gauche, ombre à droite
    k = 0.70 + 0.42 * math.sin(math.pi * (x + 0.5) / 16) * (0.96 + 0.04 * ((y * 7) % 3))
    return (min(255, int(46 * k)), min(255, int(98 * k)), min(255, int(190 * k)))
tex('block/acier_bleu', steel)
tex('block/acier_anneau', lambda x, y: (150, 172, 204) if y not in (0, 15) else (96, 112, 140))
tex('block/acier_sombre', lambda x, y: (42, 50, 68) if x in (0, 15) or y in (0, 15) else (58, 68, 90))
tex('block/acier_pad', lambda x, y: (24, 24, 28) if (x + y) % 5 else (36, 36, 42))

def octy(r, y0, y1, tx, c=8):  # cylindre vertical (octogone : deux carrés dont un tourné de 45°)
    return [cube([c - r, y0, c - r], [c + r, y1, c + r], tx), roth(cube([c - r, y0, c - r], [c + r, y1, c + r], tx), 45, 'y', [c, (y0 + y1) / 2, c])]

def brace(face, c, tx, sign, t=1.1, L=15.6):
    """Diagonale à 45° d'un panneau : face 'z' (plan z = c, tourne autour de z) ou 'x' (plan x = c)."""
    if face == 'z':
        return roth(cube([8 - t / 2, 8 - L / 2, c - t / 2], [8 + t / 2, 8 + L / 2, c + t / 2], tx), 45 * sign, 'z', [8, 8, c])
    return roth(cube([c - t / 2, 8 - L / 2, 8 - t / 2], [c + t / 2, 8 + L / 2, 8 + t / 2], tx), 45 * sign, 'x', [c, 8, 8])

T = {'a': b('acier_bleu'), 'r': b('acier_anneau'), 'd': b('acier_sombre'), 'p': b('acier_pad'), 'particle': b('acier_bleu')}
# --- poteau : quatre jambes, anneaux de bride en haut et en bas (deux anneaux se rejoignent entre blocs), croisillons sur chaque face
els = [cube([x, 0, z], [x + 2, 16, z + 2], '#a') for x in (1.5, 12.5) for z in (1.5, 12.5)]
for y in (0, 14.8):
    els += [cube([3.5, y, 1.6], [12.5, y + 1.2, 3.4], '#r'), cube([3.5, y, 12.6], [12.5, y + 1.2, 14.4], '#r'),
            cube([1.6, y, 3.5], [3.4, y + 1.2, 12.5], '#r'), cube([12.6, y, 3.5], [14.4, y + 1.2, 12.5], '#r')]
for c in (2.5, 13.5):
    els += [brace('z', c, '#a', 1), brace('z', c, '#a', -1), brace('x', c, '#a', 1), brace('x', c, '#a', -1)]
w(f'{A}/models/block/poteau_coaster.json', {'textures': T, 'elements': els})
bs('poteau_coaster', {'variants': {'axis=y': {'model': b('poteau_coaster')}, 'axis=x': {'model': b('poteau_coaster'), 'x': 90, 'y': 90},
                                   'axis=z': {'model': b('poteau_coaster'), 'x': 90}}})
item('poteau_coaster')

# --- support : même treillis que le poteau (12 px), puis collerette boulonnée et selle en caoutchouc où repose la poutre du rail
els = [cube([x, 0, z], [x + 2, 12.4, z + 2], '#a') for x in (1.5, 12.5) for z in (1.5, 12.5)]
for y in (0, 11.2):
    els += [cube([3.5, y, 1.6], [12.5, y + 1.2, 3.4], '#r'), cube([3.5, y, 12.6], [12.5, y + 1.2, 14.4], '#r'),
            cube([1.6, y, 3.5], [3.4, y + 1.2, 12.5], '#r'), cube([12.6, y, 3.5], [14.4, y + 1.2, 12.5], '#r')]
for c in (2.5, 13.5):
    for sg in (1, -1):
        for fc in ('z', 'x'):
            e = brace(fc, c, '#a', sg)
            e['from'][1] -= 1.3; e['to'][1] -= 1.3; e['rotation']['origin'][1] = 6.7   # panneau de 11 px : la croix est centrée à y = 6,7
            els.append(e)
els += octy(5.9, 12.4, 13.8, '#d') + octy(3.5, 13.8, 15, '#d') + octy(2.3, 15, 16.4, '#p')
els += [cube([x, 13.8, z], [x + 1, 14.3, z + 1], '#r') for x in (3.6, 11.4) for z in (3.6, 11.4)]
w(f'{A}/models/block/support_coaster.json', {'textures': T, 'elements': els})
bs('support_coaster', {'variants': {'': {'model': b('support_coaster')}}})
item('support_coaster')

# --- icônes des rails d'eau
def eau_icon(x, y):  # monorail : une poutre bleue et de l'écume
    d = x + y - 15
    if abs(d) <= 0.5: return (70, 150, 235) if 1 <= x <= 14 else None
    if abs(d) <= 1.5: return OUT if 1 <= x <= 14 else None
    if abs(d) <= 4 and (x * 3 + y) % 7 == 0 and 2 <= x <= 13: return (225, 240, 255)
def glisse_icon(x, y):  # glissière : deux bords gris et de l'eau entre les deux
    d = x + y - 15
    if abs(abs(d) - 4) <= 0.5 and 1 <= x <= 14: return (176, 182, 194)
    if abs(abs(d) - 4) <= 1.5 and 1 <= x <= 14: return OUT
    if abs(d) < 3.5 and 2 <= x <= 13: return (110, 190, 245) if (x + 2 * y) % 5 else (210, 235, 255)
tex('item/rail_eau', eau_icon); item('rail_eau', layer=f'{M}:item/rail_eau')
tex('item/rail_glisse', glisse_icon); item('rail_glisse', layer=f'{M}:item/rail_glisse')

# --- béton clair des canaux et des supports de glissière
tex('block/canal_beton', lambda x, y: (176, 181, 190) if x in (0, 15) or y in (0, 15) else jit((214, 217, 224), 6))
CT = {'c': b('canal_beton'), 'p': b('acier_pad'), 'w': 'minecraft:block/water_flow', 'particle': b('canal_beton')}

# support en béton : socle large, fût, tête évasée et selle (même rail une case au-dessus)
els = octy(6.6, 0, 3, '#c') + octy(3.9, 3, 12, '#c') + octy(6.3, 12, 14.2, '#c') + octy(4.2, 14.2, 15.2, '#c') + octy(2.8, 15.2, 16.4, '#p')
w(f'{A}/models/block/support_beton.json', {'textures': CT, 'elements': els})
bs('support_beton', {'variants': {'': {'model': b('support_beton')}}})
item('support_beton')

# canal : cuvette en béton orientée vers le nord (le courant va vers -z), plate ou en pente à 45° (le sud est en haut)
def canal(slope, water):
    ex = []
    if not slope:
        ex += [cube([0, 0, 0], [16, 3, 16], '#c'), cube([0, 3, 0], [3, 12, 16], '#c'), cube([13, 3, 0], [16, 12, 16], '#c'),
               cube([-0.5, 12, 0], [3.5, 13.2, 16], '#c'), cube([12.5, 12, 0], [16.5, 13.2, 16], '#c')]
        if water:
            wt = cube([3, 9.4, 0], [13, 9.8, 16], '#w'); wt['faces'] = {'up': {'uv': [0, 16, 16, 0], 'texture': '#w', 'tintindex': 0}, 'down': {'uv': [0, 0, 16, 16], 'texture': '#w', 'tintindex': 0}}
            ex.append(wt)
    else:
        L = 16 * math.sqrt(2); nY, nZ = math.cos(math.radians(45)), -math.sin(math.radians(45))   # normale du dessus : vers le haut et le nord
        top = (11.0, 8.0)                                                                           # milieu de la surface du fond (y, z)
        def plate(x0, x1, off, h, tx):  # plaque de h px d'épaisseur dont le centre est à `off` px au-dessus de la surface du fond
            cy, cz = top[0] + nY * off, top[1] + nZ * off
            return roth(cube([x0, cy - h / 2, cz - L / 2], [x1, cy + h / 2, cz + L / 2], tx), -45, 'x', [8, cy, cz])
        ex += [plate(0, 16, -1.5, 3, '#c'), plate(0, 3, 4.5, 9, '#c'), plate(13, 16, 4.5, 9, '#c'), plate(-0.5, 3.5, 9.3, 1.2, '#c'), plate(12.5, 16.5, 9.3, 1.2, '#c')]
        if water:
            wt = plate(3, 13, 6.0, 0.4, '#w')
            wt['faces'] = {'up': {'uv': [0, 16, 16, 0], 'texture': '#w', 'tintindex': 0}, 'down': {'uv': [0, 0, 16, 16], 'texture': '#w', 'tintindex': 0}}
            ex.append(wt)
    return ex
for slope, nm in ((False, 'canal_eau'), (True, 'canal_eau_pente')):
    for water in (False, True):
        w(f'{A}/models/block/{nm}{"_plein" if water else ""}.json', {'textures': CT, 'elements': canal(slope, water)})
    bs(nm, {'variants': {f'facing={d},water={wt}': {'model': b(nm + ('_plein' if wt == 'true' else '')), **({'y': y} if y else {})}
                         for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)) for wt in ('false', 'true')}})
    item(nm)

# --- icônes des rails d'eau (quai : eau + bande bleue ; dépôt : eau + bande grise)
def quai_icon(col):
    def f(x, y):
        d = x + y - 15
        if abs(d) <= 0.5: return (70, 150, 235) if 1 <= x <= 14 else None
        if abs(d) <= 1.5: return OUT if 1 <= x <= 14 else None
        if abs(d) <= 3 and (x - y) % 4 == 0 and 2 <= x <= 13: return col
    return f
tex('item/rail_station_eau', quai_icon((47, 111, 216))); item('rail_station_eau', layer=f'{M}:item/rail_station_eau')
tex('item/rail_depot_eau', quai_icon((110, 110, 115))); item('rail_depot_eau', layer=f'{M}:item/rail_depot_eau')
